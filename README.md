# Ecommerce Website

An online store built as Spring Boot microservices (one per business area) and a React frontend.

```
frontend/app        React (Create React App + Tailwind)
backend/
  common            shared code: JWT security, error handling, service-to-service client
  auth-service      register, login, refresh, logout            /api/auth      :8081
  user-service      profile and addresses                       /api/users     :8082
  product-service   catalogue, categories, product images       /api/products  :8083
  cart-service      shopping cart                               /api/cart      :8084
  order-service     orders (prices from product-service)        /api/orders    :8085
  payment-service   payments (amount from order-service)        /api/payments  :8086
  chat-service      shopping assistant on Amazon Bedrock        /api/chat      :8087
```

Each service already serves its own `/api/<name>` prefix, so on AWS an Application Load
Balancer can route `/api/auth/*` to auth-service, `/api/products/*` to product-service
and so on, with no path rewriting. Health checks: `/api/<name>/health`.

## Run it locally

Requirements: Docker, Java 17, Node 22.

```bash
# 1. Backend + MySQL
cd backend
cp .env.example .env          # then set JWT_SECRET, INTERNAL_API_KEY and DB_PASSWORD
docker compose up --build

# 2. Frontend (in another terminal)
cd frontend/app
npm install
npm start                     # http://localhost:3000, proxies /api/* to the services
```

The product service fills an empty catalogue with 12 sample products and placeholder
images on first start (turn off with `SEED_SAMPLE_DATA=false`). To make yourself an
admin who can add products, put your email in `ADMIN_EMAILS` before you register.

Run the tests:

```bash
cd backend && mvn verify                       # all services, in-memory database
cd frontend/app && npm test -- --watchAll=false
```

## How login works

1. `POST /api/auth/login` returns a short-lived **access token** (15 min) in the body and
   sets a **refresh token** in an HttpOnly cookie that JavaScript cannot read.
2. The frontend keeps the access token in memory and sends `Authorization: Bearer <token>`.
3. Every service checks the token itself with the shared `JWT_SECRET` (code in `backend/common`).
4. When the access token expires, or the page reloads, the frontend calls `POST /api/auth/refresh`
   and the browser sends the cookie. Refresh tokens are single-use and stored only as hashes.
5. `POST /api/auth/logout` revokes the refresh token.

## How services talk to each other

* **Synchronous HTTP** when the caller needs an answer now: `ServiceClient` in `backend/common`
  calls another service's URL and forwards the user's token, so the other service applies the
  same permission checks. Examples: cart → product (price, name, image), order → product
  (prices), order → user (address), user → auth (name/email), payment → order (amount, owner).
* **Internal endpoints** for calls that no user may make: payment → `order /internal/{id}/status`,
  protected by the shared `INTERNAL_API_KEY` header instead of a user token.
* **Events on SQS** when nobody needs to wait: `OrderCreated` and `PaymentCompleted`
  (enabled with `AWS_ENABLED=true`; locally they are only logged).

Service URLs come from environment variables (`PRODUCT_SERVICE_URL`, `USER_SERVICE_URL`, ...).
On ECS, point them at an **internal** ALB, or use ECS Service Connect / Cloud Map names.

## Deploying on ECS behind an ALB (checklist)

* One target group per service; listener rules on path `/api/<name>/*`; health check `/api/<name>/health`.
* Do **not** expose paths containing `/internal/` on the public ALB (add a rule that returns 403).
* Put `JWT_SECRET`, `INTERNAL_API_KEY` and `DB_PASSWORD` in AWS Secrets Manager and reference them
  from the task definitions. Give tasks an IAM role for SQS/DynamoDB/Bedrock instead of access keys.
* Set `CORS_ALLOWED_ORIGINS` to the frontend's URL and `COOKIE_SECURE=true`.
* Build images with `docker build --build-arg SERVICE=<name>-service backend/`.
