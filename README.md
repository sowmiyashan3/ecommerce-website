# T-mart

An online store: a React frontend and seven Spring Boot microservices, running on AWS
(EKS, Lambda, Aurora, CloudFront) at `https://<your-domain>` (GitHub variable `DOMAIN_NAME`),
or the CloudFront address when no domain is set. Everything on AWS is built with Terraform
and deployed by GitHub Actions.

## Architecture

![T-mart architecture on AWS](docs/architecture.png)

<details>
<summary>Same thing as text</summary>

```
Browser ─▶ <your-domain> (Route 53 DNS)
        ─▶ CloudFront (HTTPS, ACM certificate)
             ├─ /*        ─▶ S3 bucket: the React build
             └─ /api/*    ─▶ Application Load Balancer (path routing)
                               ├─ /api/<service>/* ─▶ pods on EKS (auth, user, product, cart, order, chat),
                               │                      deployed by Argo CD from this repo
                               └─ /api/payments/*  ─▶ Lambda (payment-service)

Services ─▶ Aurora MySQL Serverless v2 (one database per service) and DynamoDB (OrderStatus)
order-service ─▶ SNS "order placed" ─▶ SQS ─▶ email Lambda (SES) and product-service (stock)
chat-service  ─▶ Amazon Bedrock (Claude)
Monitoring: New Relic, Datadog or Prometheus + Grafana (one at a time); pod logs in CloudWatch
```

</details>

**Standby region (optional).** With the GitHub variable `DR_REGION` set (here `us-west-2`,
Oregon), a warm copy of the backend runs in a second region:

```
CloudFront /api/* ─▶ api-origin.<your-domain> (Route 53 failover record)
                       ├─ PRIMARY:   main region load balancer (while its health check is OK)
                       └─ SECONDARY: standby region load balancer
Aurora Global Database: writer in the main region, copy in the standby region.
Services in both regions use its global writer endpoint, which follows the writer.
Health check = Route 53 calls the main load balancer's /api/products/health every 10 seconds.
Lambda in the standby region (every minute): main region down ─▶ move the writer there
  (switchover if the main region still answers, else failover).
DynamoDB OrderStatus is a global table; secrets are copied; images are pushed to both regions.
The regions' VPCs (10.1.0.0/16 and 10.2.0.0/16) are peered.
```

| Service | Does | Path | Port |
|---|---|---|---|
| auth-service | register, login, refresh, logout | `/api/auth` | 8081 |
| user-service | profile and addresses | `/api/users` | 8082 |
| product-service | catalogue, categories, images, stock | `/api/products` | 8083 |
| cart-service | shopping cart | `/api/cart` | 8084 |
| order-service | orders, publishes "order placed" | `/api/orders` | 8085 |
| payment-service | payments (runs as a Lambda on AWS) | `/api/payments` | 8086 |
| chat-service | shopping assistant on Bedrock | `/api/chat` | 8087 |

Each service serves its own `/api/<name>` prefix and a health check at `/api/<name>/health`,
so the load balancer routes by path without rewriting.

## Repository layout

| Path | Contents |
|---|---|
| `frontend/app/` | React (Create React App + Tailwind) |
| `backend/` | Maven multi-module project: `common` (JWT security, error handling, service client) + one folder per service; `Dockerfile`, `docker-compose.yml`, `.env.example` |
| `k8s/ecommerce-backend/` | Helm chart that runs the services on EKS (Argo CD renders it) |
| `k8s/ecommerce-secrets/` | small chart for the Secret with the JWT key, internal API key and DB login |
| `k8s/newrelic-apm/` | New Relic Java agent setup (used when New Relic is the monitoring tool) |
| `infra/` | Terraform: `bootstrap/` (state bucket, GitHub role) and `backend/` (all AWS layers). See [infra/backend/README.md](infra/backend/README.md) |
| `docs/architecture.png` | the architecture diagram above |
| `.github/workflows/` | CI/CD, below |

## How it works

**Login.** `POST /api/auth/login` returns a 15-minute access token and sets a refresh token
in an HttpOnly cookie. The frontend keeps the access token in memory and sends it as
`Authorization: Bearer`. Every service checks it with the shared `JWT_SECRET`. When it
expires, the frontend calls `POST /api/auth/refresh`. Refresh tokens are single-use and
stored only as hashes.

**Service to service.** Synchronous calls go through `ServiceClient` (in `backend/common`)
and forward the user's token, e.g. cart → product for prices, order → user for the address.
Calls no user may make (payment → order status) use `/internal/` endpoints protected by the
`INTERNAL_API_KEY` header. On EKS, services reach each other at `http://<service>:<port>`.

**Events.** When an order is placed, order-service publishes to SNS. One queue feeds the
email Lambda (order confirmation through SES), another feeds product-service, which lowers
stock. Order status history goes to DynamoDB. Locally (`AWS_ENABLED=false`) events are only logged.

**Shopping assistant.** chat-service uses the Bedrock Converse API with tools that search the
catalogue, so answers come with real products. The model is set by `BEDROCK_MODEL_ID`.

**Sample data.** On first start, product-service fills an empty catalogue with 50 sample
products (turn off with `SEED_SAMPLE_DATA=false`). Emails in `ADMIN_EMAILS` become admins
who can add products.

## Run locally

Requirements: Docker, Java 17, Node 22.

```bash
cd backend
cp .env.example .env          # set JWT_SECRET, INTERNAL_API_KEY and DB_PASSWORD
docker compose up --build     # MySQL + all services

cd frontend/app
npm install
npm start                     # http://localhost:3000, proxies /api/* to the services
```

Tests: `mvn verify` in `backend/` (in-memory database) and `npm test -- --watchAll=false`
in `frontend/app/`.

## On AWS

The infrastructure is split into Terraform layers in `infra/backend/` (network, data,
platform, events, eks, gitops, services, monitoring, dns, frontend, failover), each with its own state in S3.
The same layers run in the standby region with their state under `backend/<region>/<layer>/`.
GitHub Actions logs in to AWS through OIDC, so no AWS keys are stored in GitHub.

**GitOps with Argo CD.** Argo CD runs in the cluster and keeps the backend the same as git:
the chart `k8s/ecommerce-backend` on the `deploy` branch plus the settings Terraform writes
into the Argo CD Application. Each deploy sets `deploy` to the tested commit plus
`k8s/ecommerce-backend/image-tag.yaml`; Argo CD then rolls the pods over. Rolling back =
re-running an older Backend deploy.

| Workflow | Runs |
|---|---|
| `backend-infra.yml` | by hand: plan, apply or destroy one layer, in the main (`primary`) or standby (`dr`) region |
| `backend-deploy.yml` | on push to `backend/**`, `infra/backend/services/**`, `k8s/ecommerce-backend/**`: tests, builds images to ECR, uploads the payment Lambda, points the `deploy` branch at this build (+ `image-tag.yaml`), applies `services` (in the standby region too, when it exists) |
| `frontend-deploy.yml` | on push to `frontend/app/**`: builds React, uploads to S3, clears the CloudFront cache |
| `lint.yml` | ESLint on the frontend for pull requests and other branches |

GitHub secrets: `AWS_ROLE_ARN`, `TF_STATE_BUCKET`, `EKS_ADMIN_ARN`, `SES_SENDER_EMAIL`,
`ADMIN_ALERT_EMAIL`, `NEW_RELIC_LICENSE_KEY`, `DATADOG_API_KEY`.
GitHub variables: `AWS_REGION`, `BEDROCK_MODEL_ID`, `MONITORING_TOOL`, `DATADOG_SITE`, `DOMAIN_NAME`, `DR_REGION` (standby region, empty = none).
