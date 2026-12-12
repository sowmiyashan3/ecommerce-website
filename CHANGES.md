# What changed and why

Each fix is mapped to the issue number from the audit.

## Do these yourself first (not something code can fix)

1. **Rotate the leaked secrets.** `backend/auth-service/server.key` and the MySQL password
   (`order-service/application.properties`) were in a public repo. Deleting them doesn't
   remove them from git history, so:
   * change the MySQL password everywhere it's used;
   * treat that private key as compromised: if it was ever used for TLS or signing, issue a new one;
   * optionally purge them from history with `git filter-repo` (or BFG) and force-push.
2. **Set the new environment variables** listed in `backend/.env.example`. At minimum
   `JWT_SECRET` (same value in every service, 32+ characters), `INTERNAL_API_KEY`,
   `DB_PASSWORD` and `CORS_ALLOWED_ORIGINS`. On ECS, keep these in Secrets Manager.
3. **Set `BEDROCK_MODEL_ID`** for chat-service. The old hard-coded default (Claude 3 Sonnet)
   has been retired on Bedrock, so the chat would only answer with an error message.
4. In GitHub, add a repository **variable** `REACT_APP_API_URL` (e.g. `https://internal.thangamart.co.in`).

## How to apply this zip to your repo

The zip is the whole project. Many files were deleted or moved, so copy it over a clean tree:

```bash
cd ecommerce-website                # your clone
git checkout -b fixes
git rm -r -q .                      # remove tracked files (keeps .git)
unzip -o /path/to/ecommerce-website-fixed.zip -d /tmp/fixed
cp -a /tmp/fixed/ecommerce-website/. .
git add -A
git commit -m "Fix JWT login, images, security and project structure"
git push -u origin fixes            # then open a PR
```

## JWT login (why it didn't work)

| # | Problem | Fix |
|---|---------|-----|
| 1 | `extractRoles` cast the roles claim to a `Set`, but it comes back as a `List`, so every protected request failed with 403. | New `JwtService` in `backend/common` reads roles as a collection. Covered by `JwtServiceTest` and `AuthFlowTest`. |
| 2 | `application.properties` only had the app name; real config was in gitignored files, so a fresh clone couldn't start. | Every service has an `application.yml` that reads environment variables, with safe local defaults. `backend/.env.example` lists them all. Missing `JWT_SECRET` now fails at startup with a clear message. |
| 3 | Each service checked tokens differently: cart's filter was commented out, product/order/payment/chat allowed everything, user read `userId` as an Integer, and two jjwt versions were in use. | One security setup in `backend/common` (auto-configured in every service): same token checks, same 401/403 JSON errors, one jjwt version. Services only list their public paths. |
| 4 | Frontend called `/api/auth/login` but services mapped `/login` at the root, and the API URL was hard-coded. | Each service now serves its own prefix (`server.servlet.context-path: /api/auth`, `/api/products`, ...), which matches ALB path routing directly. The frontend reads `REACT_APP_API_URL`, and `npm start` proxies `/api/*` to local services (`src/setupProxy.js`). |
| 5 | Refresh tokens worked as access tokens. | Access tokens carry `type=access` and an issuer, which are both checked. Refresh tokens are now random opaque values stored as SHA-256 hashes, single-use (rotated on every refresh), and reuse of an old one logs that user out everywhere. |
| 6 | JWT secret printed to the console. | All `System.out` debug prints removed; nothing logs secrets. |

**Better login:** access tokens live 15 minutes and are kept only in memory in the browser.
The refresh token is an HttpOnly, Secure, SameSite cookie scoped to `/api/auth`, so a malicious
script can't steal a long-lived login. Reloading the page silently logs you back in. Logout really
ends the session. Admins are set with `ADMIN_EMAILS`.

## Images

| # | Problem | Fix |
|---|---------|-----|
| 7 | Frontend rendered `product.image` as text; the API sends `primaryImage`/`imageUrls`. | New `ProductImage` component (real `<img>`, lazy loading, placeholder fallback) used on Home, product list, product page (with thumbnail gallery), cart, checkout and orders. |
| 8 | No way to add images; `createProduct` ignored them; no data. | `POST /api/products` accepts `imageUrls`, and the new `POST /api/products/{id}/images` adds more (admin only). An empty catalogue is seeded with 12 sample products in 4 categories, each with a placeholder image in `frontend/app/public/images/products/`. Swap them for real photos (S3 + CloudFront works well). |
| 9 | Field mismatches (`title` vs `name`, `item.image` vs `productImage`, ...). | Frontend uses the API's field names everywhere. The product page also awaited a Promise incorrectly (it never showed the product); fixed. |

## Security

| # | Problem | Fix |
|---|---------|-----|
| 10 | Private key and DB password committed. | Removed. `.gitignore` now blocks `.env`, keys and zips. (Rotate them; see the top of this file.) |
| 11 | Anyone could read or change anyone's cart, addresses, orders, chats. | Every endpoint with a `userId` calls `CurrentUser.requireSelf(userId)`. Orders and payments check the order belongs to the caller. Chat takes the user from the token. Covered by `CartAccessTest` and `AuthFlowTest`. |
| 12 | Order and payment trusted prices/amounts from the browser. | order-service gets prices from product-service; payment-service gets the amount from order-service. Paying twice is blocked. Card details are never stored or logged. |
| 13 | CORS allowed `*`. | CORS is driven by `CORS_ALLOWED_ORIGINS` (defaults to `http://localhost:3000`). |

## Structure and setup

| # | Problem | Fix |
|---|---------|-----|
| 14 | 63 MB `awscliv2.zip` committed. | Removed. |
| 15 | Two auth implementations, commented-out code, debug prints. | Old session/Redis auth removed (Redis no longer needed), plus the dead filters, commented-out classes and `RestTemplate` configs. Shared code lives once in `backend/common`. Eureka was removed too: there is no Eureka server, and the ALB does service discovery. |
| 16 | Every service on port 8080; no compose or README. | Ports 8081-8087, one `backend/Dockerfile` (`--build-arg SERVICE=...`, runs as non-root), `backend/docker-compose.yml` with MySQL, and a root `README.md`. |
| 17 | Tests in the wrong package; mixed Spring Boot versions. | One parent `backend/pom.xml` (Spring Boot 3.5.16, jjwt 0.12.7, AWS SDK BOM) with all services as modules. Tests are in the right packages and run on an in-memory database: **15 backend tests pass** (`mvn verify`). |
| 18 | No SPA fallback on Azure; Node 18 in CI. | `public/staticwebapp.config.json` adds the route fallback. CI uses Node 22, runs frontend tests, and a new job builds and tests the backend. |

## Service-to-service communication (your question)

* `ServiceClient` (in `backend/common`) is used for synchronous calls. It reads the other service's
  URL from config and forwards the user's token: cart → product, order → product + user,
  user → auth, payment → order.
* `/internal/` endpoints use the `INTERNAL_API_KEY` header for calls that only services may make,
  e.g. payment-service telling order-service an order is PAID. Block `/internal/` on the public ALB.
* SQS events (`OrderCreated`, `PaymentCompleted`) handle things that don't need an answer right
  away. They're enabled with `AWS_ENABLED=true`; locally they are only logged.

## Other bugs fixed along the way

* Spring Security's built-in `/logout` handler redirected instead of reaching the auth controller.
* `POST /api/products` was redirected to `/api/products/` by Tomcat.
* The Orders page reloaded forever (an unstable callback made the effect loop).
* Logged-in pages sent you to /login on refresh; they now wait for the session check (`ProtectedRoute`).
* Checkout now creates the order **and** takes the payment (the Lambda it relied on isn't in the repo),
  and the 8.25% "tax" that was shown but never charged has been removed.
* Categories come from the API and the category filter works.
* Prices show in rupees (configurable with `REACT_APP_CURRENCY`).

## How this was checked

* `mvn verify`: 15 tests, all passing.
* All six core services ran against a real MySQL 8.4. The full flow was walked through with curl:
  register → refresh cookie → cart → address → order with a fake 0.01 price (ignored, charged
  ₹4,998) → payment → order PAID → second payment rejected (409) → another user's cart (403) →
  internal endpoint without key (403) → normal user creating a product (403) / admin (201) →
  logout → refresh rejected (401).
* The React app was clicked through in headless Chrome: home page shows 12 product images and
  none are broken; register; reload keeps you logged in; product page; add to cart; checkout;
  the order shows as Paid.
* `CI=true npm run build` and `npm test` pass.

Not tested: chat-service against real Bedrock, and SQS/DynamoDB against real AWS (no AWS credentials here).

## Not changed (possible next steps)

* The price and rating checkboxes on the product list are still decorative.
* The payment gateway is simulated (cards ending in 0000 are declined, for testing).
* `ddl-auto: update` creates tables automatically; for production, consider Flyway migrations.
* No rate limiting on login yet (can be done at the ALB with AWS WAF).
