# infra/backend

Each folder is one Terraform **layer** with its own state (`backend/<layer>/terraform.tfstate`
in the `ecommerce-tfstate-<account>` bucket). Layers find each other by name or tag.
Every layer has `versions.tf` (providers, state key, tags), `variables.tf` and `outputs.tf`.

Create order: `network` → `data` → `platform` → `events` → `eks` → `gitops` → `services` → `monitoring` → `dns` → `frontend`.
Destroy in reverse, but keep `dns` (a new zone gets new name servers).

Standby region (`DR_REGION`): `network` → `data` → `platform` → `events` → `eks` → `gitops` → `services`
run there too (state `backend/<region>/<layer>/terraform.tfstate`), then `failover` and `frontend` in the main region.
`dns`, `frontend`, `monitoring` and `failover` only run in the main region. IAM role and bucket names get `-<region>` added there (they are global).

## network/
| File | Purpose |
|---|---|
| `vpc.tf` | VPC `ecommerce-backend-vpc` (10.1.0.0/16), internet gateway |
| `subnets.tf` | public, app and data subnets in 2 AZs (tag `Tier`) |
| `routing.tf` | one NAT gateway and the 3 route tables |
| `endpoints.tf` | free S3 and DynamoDB gateway endpoints |
| `peering.tf` | standby region only: peering to the main VPC + routes both ways (standby VPC is 10.2.0.0/16) |

## data/
| File | Purpose |
|---|---|
| `aurora.tf` | Aurora MySQL 8.4 Serverless v2 cluster `ecommerce-aurora` (0-2 ACU, pauses when idle), its subnet group and security group (3306 from the app subnets) |
| `global.tf` | with `DR_REGION`: global database `ecommerce-global`; in the standby region the copy joins it, plus MySQL rules between the regions |
| `db_secret.tf` | secret `ecommerce/db-credentials` (username + generated password), copied to the standby region |
| `dynamodb.tf` | table `OrderStatus` (order status history), a global table with `DR_REGION` |
| `rds.tf` | old RDS MySQL server, unused |

## platform/
| File | Purpose |
|---|---|
| `ecr.tf` | image repo `ecommerce-backend`, tags `<service>-<git sha>` |
| `alb.tf` | public load balancer `ecommerce-alb` (HTTP :80) |
| `security_groups.tf` | load balancer (CloudFront only, + Route 53 health checkers with a standby) and payment Lambda groups |
| `secrets.tf` | `ecommerce/jwt-secret`, `ecommerce/internal-api-key`, copied to the standby region |
| `artifacts.tf` | bucket for the payment Lambda zip |
| `locals.tf` | service ports, region name suffix |

## events/
| File | Purpose |
|---|---|
| `sns.tf` | topic `ecommerce-order-placed` |
| `sqs.tf` | email and stock-update queues, each with a dead-letter queue |
| `email.tf`, `lambda/order_email.py` | Lambda that sends the order email through SES |

## eks/
| File | Purpose |
|---|---|
| `cluster.tf` | EKS cluster `ecommerce` in Auto Mode |
| `iam.tf` | cluster and node roles |
| `access.tf` | kubectl access for the GitHub role and `EKS_ADMIN_ARN` |
| `security_groups.tf` | load balancer → pods on 8081-8087 |

## gitops/
| File | Purpose |
|---|---|
| `argocd.tf` | Argo CD (Helm chart `argo-cd`) in namespace `argocd`; UI through `kubectl port-forward` |

## services/
| File | Purpose |
|---|---|
| `services.tf` | the six services: port, path, database |
| `kubernetes.tf` | Secret `ecommerce-secrets` (chart `k8s/ecommerce-secrets`) and the Argo CD Application `backend`: chart `k8s/ecommerce-backend` from the `deploy` branch (+ its `image-tag.yaml`) with Terraform's values |
| `target_groups.tf` | target group + `/api/<svc>/*` rule per service |
| `pod_identity.tf` | AWS access for order, product and chat pods |
| `payment.tf` | payment-service as Lambda `ecommerce-payment` |
| `site.tf` | site URL from SSM → CORS and secure cookies |

## monitoring/
| File | Purpose |
|---|---|
| `locals.tf` | picks one tool from `MONITORING_TOOL` |
| `newrelic.tf`, `datadog.tf`, `prometheus.tf` | the three tool options |
| `cloudwatch.tf` | pod logs to CloudWatch (7 days) |

## dns/
| File | Purpose |
|---|---|
| `zone.tf` | Route 53 hosted zone for `DOMAIN_NAME`; its name servers are set at GoDaddy |

## frontend/
| File | Purpose |
|---|---|
| `s3.tf` | private bucket for the React build |
| `cloudfront.tf` | HTTPS site: `/api/*` → load balancer (or `api-origin.<your-domain>` with `DR_REGION`), rest → S3 |
| `domain.tf` | when `DOMAIN_NAME` is set: ACM certificate + Route 53 records |
| `spa-rewrite.js` | redirects www / cloudfront.net to the domain; `index.html` for app routes |
| `ssm.tf` | site URL, bucket, distribution ID in SSM `/ecommerce/frontend/*` |

## failover/
| File | Purpose |
|---|---|
| `health.tf` | Route 53 HTTP health check on the main load balancer (`/api/products/health`) + alarm on it |
| `dns.tf` | `api-origin.<your-domain>`: main load balancer, standby one when unhealthy |
| `lambda.tf`, `lambda/db_failover.py` | Lambda in the standby region, every minute: moves the database writer there when the main region is down |
