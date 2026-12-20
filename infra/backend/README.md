# Backend on AWS: what each folder and file does

Each folder in `infra/backend/` is one **layer**: a Terraform project with its own state file
(`backend/<layer>/terraform.tfstate` in the `ecommerce-tfstate-<account>` bucket). Layers find
each other by name or tag, never by pasted IDs.

Every layer also has these three files, so they aren't repeated below:

| File | What it does |
|---|---|
| `versions.tf` | Terraform and provider versions, the S3 state backend (its key), and default tags (`Project`, `ManagedBy`, `Stack`) |
| `variables.tf` | the layer's settings with defaults (`region`, `project` = `ecommerce`, and the layer's own ones) |
| `outputs.tf` | values the layer prints after `apply` (names, URLs, ARNs) |

Order the layers depend on each other (create top to bottom, destroy bottom to top):
`network` → `data` → `platform` → `events` → `eks` → `services` → `monitoring` → `frontend`
(destroy: `frontend` → `monitoring` → `services` → `eks` → `events` → `platform` → `data` → `network`).

---

## `network/`: the VPC

| File | What it does |
|---|---|
| `vpc.tf` | VPC `ecommerce-backend-vpc` (10.1.0.0/16) in 2 availability zones; internet gateway; empties the default security group |
| `subnets.tf` | 6 subnets, tagged `Tier`: `public` (load balancer, NAT), `app` (pods, Lambdas, outbound through NAT), `data` (database, no internet) |
| `routing.tf` | one NAT gateway; 3 route tables: public → internet gateway, app → NAT, data → nothing outside the VPC |
| `endpoints.tf` | free S3 and DynamoDB gateway endpoints, so that traffic skips the (paid) NAT |

## `data/`: databases

| File | What it does |
|---|---|
| `rds.tf` | MySQL 8.4 `ecommerce-mysql` (db.t4g.micro, single AZ) in the data subnets; password generated and kept by RDS in Secrets Manager; parameter group `ecommerce-mysql84` (max_connections 150); security group: port 3306 from the app subnets only. Each service creates its own database in it |
| `dynamodb.tf` | table `OrderStatus`: status history of each order (on-demand billing) |
| `lookup.tf` | finds the VPC and data subnets by tag |

## `platform/`: shared pieces the services use

| File | What it does |
|---|---|
| `ecr.tf` | one image repository `ecommerce-backend` for all services, tags `<service>-<git sha>`, keeps the last 5 per service |
| `alb.tf` | public load balancer `ecommerce-alb`, HTTP listener on port 80 (answers 404 unless a path rule matches) |
| `security_groups.tf` | `ecommerce-alb` (only CloudFront may reach it) and `ecommerce-ecs-tasks` (still used by the payment Lambda) |
| `secrets.tf` | Secrets Manager `ecommerce/jwt-secret` and `ecommerce/internal-api-key`, generated during the run and never saved in state |
| `artifacts.tf` | private bucket `ecommerce-lambda-artifacts-<account>` for the payment Lambda's zip |
| `ecs.tf`, `iam.tf`, `locals.tf` | ECS cluster, Cloud Map namespace and task execution role from before the move to EKS: unused now, cost nothing |
| `lookup.tf` | finds the VPC and subnets by tag |

## `events/`: "order placed" messages and emails

| File | What it does |
|---|---|
| `sns.tf` | topic `ecommerce-order-placed` (order-service publishes to it) and its subscribers: the two queues, plus the admin email if set |
| `sqs.tf` | queues: one for confirmation emails, one for stock updates (product-service reads it), each with a dead-letter queue for messages that keep failing |
| `email.tf` | SES sender identity, and the Lambda that reads the email queue and sends the order confirmation email |
| `lambda/order_email.py` | that Lambda's code |
| `README.md` | how the event flow works |

## `eks/`: the Kubernetes cluster

| File | What it does |
|---|---|
| `cluster.tf` | EKS cluster `ecommerce` in Auto Mode (AWS runs nodes, DNS, networking, load balancer controller), private app subnets, standard support only |
| `iam.tf` | roles `ecommerce-eks-cluster` and `ecommerce-eks-node` (AWS-managed policies only) |
| `access.tf` | who may use kubectl/helm: the GitHub Actions role and your IAM user (`EKS_ADMIN_ARN`) |
| `security_groups.tf` | lets the load balancer reach the pods on ports 8081-8087 |
| `lookup.tf` | finds the VPC, subnets and the load balancer's security group |

## `services/`: the backend running on EKS

| File | What it does |
|---|---|
| `services.tf` | the list of the six services (port, path, database, rule priority) and the in-cluster URLs they call each other with |
| `kubernetes.tf` | installs the Helm chart `k8s/ecommerce-backend` (image tag, settings, target groups, secrets); waits for all pods and rolls back if they don't get ready |
| `target_groups.tf` | per service: a load balancer target group (health check `/api/<svc>/health`) and a path rule `/api/<svc>/*` |
| `pod_identity.tf` | AWS permissions for pods: order → SNS + DynamoDB, product → SQS, chat → Bedrock (roles `ecommerce-<svc>-pod`) |
| `payment.tf` | payment-service as a Lambda (`ecommerce-payment`, SnapStart, alias `live`) behind the load balancer |
| `site.tf` | once the frontend exists, uses its CloudFront URL for CORS and secure cookies |
| `lookup.tf` | finds everything from earlier layers, the image tag in SSM (`/ecommerce/backend/image-tag`) and the secrets |

## `monitoring/`: observability (one tool at a time)

| File | What it does |
|---|---|
| `locals.tf` | picks the tool from `MONITORING_TOOL` (`newrelic` / `datadog` / `prometheus` / `none`; unset = New Relic if its key exists, else Datadog) and stops with a clear error if the chosen tool's key is missing |
| `newrelic.tf` | New Relic `nri-bundle` (node/pod metrics, Kubernetes events, logs, Java agent operator) and the `k8s/newrelic-apm` chart |
| `datadog.tf` | Datadog Agent + Cluster Agent (metrics, all container logs, Java tracer added to the ecommerce pods) |
| `prometheus.tf` | `kube-prometheus-stack`: Prometheus (2 days of data), Grafana, node-exporter, kube-state-metrics, and a PodMonitor that scrapes `/actuator/prometheus` on port 8090 of each service; reached with `kubectl port-forward` |
| `cloudwatch.tf` | EKS add-on `amazon-cloudwatch-observability`, logs only: every pod's output to `/aws/containerinsights/ecommerce/application` (kept 7 days); role `ecommerce-cloudwatch-agent` |
| `lookup.tf` | finds the EKS cluster |
| `outputs.tf` | which tool runs, the next step, and the Grafana password |

## `frontend/`: the website

| File | What it does |
|---|---|
| `s3.tf` | private bucket `ecommerce-frontend-<account>` for the React build; only this CloudFront distribution may read it |
| `cloudfront.tf` | the HTTPS site: `/api/*` → load balancer (no caching), everything else → S3 |
| `spa-rewrite.js` | CloudFront Function: paths without a dot (`/cart`, `/orders/5`) get `index.html`, so React's routes work on refresh |
| `ssm.tf` | saves the site URL, bucket and distribution ID in SSM (`/ecommerce/frontend/*`) for the services layer and the deploy workflow |
| `lookup.tf` | finds the load balancer and AWS's ready-made CloudFront policies |

---

## Outside `infra/backend/`

| Path | What it does |
|---|---|
| `k8s/ecommerce-backend/` | Helm chart for the six services. `values.yaml`: defaults (replicas, CPU/memory, metrics port 8090). `templates/deployment.yaml`: one Deployment per service (probes on `/api/<svc>/health`, settings, secrets). `service.yaml`: in-cluster name + port. `serviceaccount.yaml`: pod identity. `targetgroupbinding.yaml`: puts the pods in the load balancer's target group. `secret.yaml`: JWT secret, internal API key, DB login. `_helpers.tpl`: shared labels |
| `k8s/newrelic-apm/` | small chart: one `Instrumentation` telling New Relic's operator to add the Java agent to every pod in namespace `ecommerce` |
| `infra/bootstrap/` | made once from your laptop: the Terraform state bucket and the GitHub Actions role (`ecommerce-github-actions`, OIDC, main branch only) |
| `.github/workflows/backend-infra.yml` | manual: plan / apply / destroy one layer. Reads the secrets and variables (`AWS_ROLE_ARN`, `TF_STATE_BUCKET`, `EKS_ADMIN_ARN`, `SES_SENDER_EMAIL`, `ADMIN_ALERT_EMAIL`, `NEW_RELIC_LICENSE_KEY`, `DATADOG_API_KEY`, `DATADOG_SITE`, `MONITORING_TOOL`, `BEDROCK_MODEL_ID`) |
| `.github/workflows/backend-deploy.yml` | on push to `backend/**`, `infra/backend/services/**` or `k8s/ecommerce-backend/**`: test, build images, upload the payment Lambda zip, save the image tag in SSM, apply `services` |
| `.github/workflows/frontend-deploy.yml` | on push to `frontend/app/**`: build React, upload to S3, clear the CloudFront cache |
| `.github/workflows/lint.yml`, `.github/actions/eslint/` | ESLint on the frontend for pull requests and non-main branches |
