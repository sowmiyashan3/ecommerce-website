# Deploying the backend to AWS

Built in layers, one folder per layer under `infra/backend/`. Each layer has its
own Terraform state file, so you can apply and destroy them one at a time.

| # | Layer (folder) | What's in it | Status |
|---|----------------|--------------|--------|
| 1 | `network` | VPC, 2 AZs, public / app / data subnets, internet gateway, one NAT gateway | done |
| 2 | `data` | RDS MySQL (password in Secrets Manager), DynamoDB `OrderStatus` | done |
| 3 | `platform` | ECR repo, ECS Fargate cluster, load balancer, JWT + internal API key secrets, Cloud Map | done |
| 4 | `services` | auth + product on ECS with `/api/<svc>/*` load balancer rules, and the build + deploy workflow | done |
| 4b | `services` | add user / cart / order | done |
| 5 | `events` | order events: SNS topic, SQS queues, confirmation-email Lambda; order + product switched to AWS | done |
| 5b | `services` + code | payment-service as a Lambda with SnapStart behind the load balancer | done |
| 6 | `services` + code | chat-service on ECS, calling Claude (Sonnet 4.6) on Amazon Bedrock via the Converse API | done |
| 7 | `frontend` | React on private S3 + CloudFront (HTTPS), `/api/*` routed to the load balancer, load balancer closed to everyone but CloudFront | done |
| 8 | `eks` + `services` | the six services move from ECS Fargate to Kubernetes (EKS Auto Mode), installed with a Helm chart | done |
| 9 | `monitoring` | New Relic and/or Datadog in the cluster: node + pod metrics, every pod's logs, and Java APM traces added to the pods automatically | done |
| 9b | `monitoring` | every pod's logs also in CloudWatch Logs (EKS add-on, logs only, kept 7 days) | done |
| 9c | `monitoring` | one switch, `MONITORING_TOOL`, picks New Relic or Datadog (never both) | **this step** |

Everything we run lives in **private** subnets. The only things with public IPs
are the load balancer and the NAT gateway, which is how companies do it. After step 7
the only public door is CloudFront: the load balancer answers CloudFront and nobody else.

---

## Step 1: the network (`infra/backend/network`)

### The picture

```
                         Internet
                            │
                    Internet Gateway
                            │
   ┌──────────── VPC 10.1.0.0/16 ──────────────────────────┐
   │        AZ a                        AZ b               │
   │  public  10.1.0.0/24        public  10.1.1.0/24       │  load balancer, NAT
   │     │ NAT (shared by both AZs)                     │
   │  app     10.1.10.0/24       app     10.1.11.0/24      │  ECS tasks, Lambdas
   │  data    10.1.20.0/24       data    10.1.21.0/24      │  RDS MySQL
   └───────────────────────────────────────────────────────┘
```

### Words you'll see

- **VPC**: your own private network inside AWS. `10.1.0.0/16` means 65,536 addresses
  starting with `10.1.`. It's `10.1` (not `10.0`) so it never clashes with the frontend
  VPC you already have.
- **Availability zone (AZ)**: one data centre (or group of them) in the region, e.g.
  `us-east-1a`. Everything is copied into **two** AZs so one can fail and the site stays up.
  RDS and the load balancer actually *require* two.
- **Subnet**: a slice of the VPC that lives in exactly one AZ. We make three kinds:

| Tier | Can the internet reach it? | Can it reach the internet? | Who lives there |
|------|----------------------------|----------------------------|-----------------|
| `public` | yes (only things with a public IP) | yes | load balancer, NAT gateway |
| `app` (private) | **no** | yes, *outbound only*, through NAT | ECS tasks, Lambdas |
| `data` (isolated) | **no** | **no** | the database |

- **Route table**: a subnet's signposts. What makes a subnet public or private is just one
  line, the `0.0.0.0/0` ("everything else") route: to the internet gateway = public, to a
  NAT gateway = private, missing = isolated. See `routing.tf`.
- **Internet gateway**: the VPC's door to the internet. Free.
- **NAT gateway**: lets private tasks make *outgoing* calls (pull Docker images, call
  Bedrock, send email via SES) while nobody outside can start a connection *in*. Like a
  receptionist who makes calls for you but never puts outside callers through.
  It sits in a public subnet with a fixed public IP (an *Elastic IP*).
- **Gateway endpoints** (S3, DynamoDB): free private shortcuts. ECS pulls image layers
  from S3, and order-service will use DynamoDB; this traffic skips the NAT (no per-GB fee)
  and never touches the internet.
- **Default security group**: every new VPC gets one that allows everything inside it.
  We empty it (`vpc.tf`), so anything created without a proper security group gets no access.

### Files

| File | What it does |
|------|--------------|
| `versions.tf` | AWS provider, state stored at `backend/network/terraform.tfstate` in your existing state bucket |
| `variables.tf` | region, VPC range, `nat_gateway_per_az` |
| `vpc.tf` | the VPC, emptied default security group, internet gateway |
| `subnets.tf` | 6 subnets (3 tiers x 2 AZs), each tagged `Tier = public/app/data` |
| `routing.tf` | route tables, Elastic IP, NAT gateway |
| `endpoints.tf` | S3 and DynamoDB gateway endpoints |
| `outputs.tf` | ids printed after apply |

Later layers find the VPC and subnets **by their tags** (`Name = ecommerce-backend-vpc`,
`Tier = app`, ...), so you never copy ids around.

`.github/workflows/backend-infra.yml` is a new **manual** workflow: you pick a layer and
plan / apply / destroy. It never runs on push, so the backend can't get created (and start
costing money) by accident.

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| 1 NAT gateway | $0.045/hour + $0.045/GB through it | ~$1.08 |
| 1 Elastic IP (public IPv4) | $0.005/hour | ~$0.12 |
| VPC, subnets, route tables, IGW, gateway endpoints | free | $0 |

So about **$1.20 a day** for this layer, idle or not.

**One NAT, not two (your choice).** Both AZs share one NAT gateway in AZ a. The trade-off:
if AZ a has an outage, tasks in AZ b can't reach the internet until it's back. Production
setups run one NAT per AZ for that reason; for a 2-3 day run one is plenty. To switch,
set `nat_gateway_per_az = true` in `variables.tf` (adds 1 NAT, 1 EIP and a second app route table, ~$2.40/day total).

### Run it

From `~/Documents/Projects/ecommerce-website`:

```bash
unzip -o ~/Downloads/step-1.zip
```

**1. Plan on your laptop first** (changes nothing, just shows you what will be created):

```bash
cd infra/backend/network
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan
```

You should see **`Plan: 22 to add, 0 to change, 0 to destroy.`** Read through it: 1 VPC,
6 subnets, 3 route tables (public, app, data), 1 EIP, 1 NAT gateway, 2 endpoints, and so on.

`terraform init` also creates `.terraform.lock.hcl` (pins the provider version). Commit it.

**2. Commit and push:**

```bash
cd ~/Documents/Projects/ecommerce-website
git add infra/backend .github/workflows/backend-infra.yml
git commit -m "Backend network: VPC, private subnets, NAT"
git push
```

**3. Apply through GitHub** (the company way: changes go through CI, not a laptop):
Actions tab > **Backend infrastructure (Terraform)** > **Run workflow** > layer `network`,
action `apply`. Takes 2-3 minutes (the NAT gateway is the slow part). The run's summary
page shows the outputs.

Prefer your laptop? `terraform apply` in `infra/backend/network` does the same thing,
since both use the same state file. Just don't run both at once (the lock stops you anyway).

### Check it worked

```bash
aws ec2 describe-subnets --filters Name=tag:Project,Values=ecommerce Name=tag:Stack,Values=backend-network \
  --query 'Subnets[].[Tags[?Key==`Name`]|[0].Value,CidrBlock,AvailabilityZone]' --output table

aws ec2 describe-nat-gateways --filter Name=tag:Project,Values=ecommerce \
  --query 'NatGateways[].[Tags[?Key==`Name`]|[0].Value,State]' --output table
```

Six subnets, one NAT in state `available`. In the console: **VPC > Your VPCs >
ecommerce-backend-vpc > Resource map** draws the whole thing for you. Worth a look.

### GitHub role permissions

Nothing to change for this step: the `ecommerce-github-actions` role has PowerUserAccess,
which covers VPC, EC2 and NAT. Later layers create IAM roles for ECS tasks and Lambdas;
those are fine as long as their names start with `ecommerce-` (the limit from bootstrap).
If a later layer needs more, that step will say so and include the change to
`infra/bootstrap`.

---

## Step 2: the data layer (`infra/backend/data`)

### The picture

```
   app subnets (ECS tasks, later)                 data subnets (no internet)
   10.1.10.0/24, 10.1.11.0/24  ──── 3306 ────▶  [ecommerce-mysql security group]
                                                        │
                                                RDS MySQL 8.4  "ecommerce-mysql"
                                                  ├─ thangamart_auth
                                                  ├─ thangamart_product      created by each
                                                  ├─ thangamart_cart ...     service on first start

   order-service ──(S3/DynamoDB endpoint from step 1)──▶ DynamoDB table "OrderStatus"

   Secrets Manager: rds!db-...  {"username": "thangamart", "password": "<generated>"}
```

### What it creates and why

| Thing | Why |
|-------|-----|
| **DB subnet group** `ecommerce-mysql` | Tells RDS which subnets it may use: the two isolated `data` subnets. RDS requires two AZs even for one instance, so it can move or add a standby later. |
| **Security group** `ecommerce-mysql` | The database's firewall. Allows MySQL (port 3306) **only from the two app subnets**. Nothing else in the VPC, and nothing on the internet, can even try a password. |
| **RDS MySQL 8.4** `ecommerce-mysql` | One database *server*. Each service creates its own *database* inside it on first start (`thangamart_auth`, `thangamart_product`, ...), exactly like docker-compose does today. Encrypted, no public IP, 1 day of automatic backups. |
| **Secret** in Secrets Manager | RDS generates the admin password itself (`manage_master_user_password`). It never appears in code, Terraform state, plan output or GitHub logs. In step 4, ECS reads it straight from the secret into `DB_USERNAME` / `DB_PASSWORD` when a task starts. |
| **DynamoDB table** `OrderStatus` | order-service writes one row per status change (key `orderId` + `eventTime`), giving each order a history. The current status stays in MySQL. On-demand billing: you pay per request, nothing when idle. |

You can't connect to this database from your laptop, and that's the point: it has no public
address and its subnets have no internet route. The services in step 4 are the first things
that will talk to it.

**Simplifications vs. a real company** (each is one line to change):
`multi_az = false` (no standby copy in the other AZ), `deletion_protection = false` and
`skip_final_snapshot = true` (so teardown is clean), and all services share the admin user
instead of one MySQL user each.

### Files

| File | What it does |
|------|--------------|
| `lookup.tf` | Finds the step 1 VPC and subnets by their tags |
| `rds.tf` | Subnet group, security group, the MySQL instance |
| `dynamodb.tf` | The `OrderStatus` table |
| `variables.tf` | Instance size (`db.t4g.micro`) and admin user name |
| `outputs.tf` | Endpoint, secret ARN, table name |

`.github/workflows/backend-infra.yml` gets one change: `data` in the layer list.

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| RDS db.t4g.micro | ~$0.016/hour | ~$0.39 |
| 20 GB gp3 storage | ~$0.115/GB-month | ~$0.08 |
| Secrets Manager secret | $0.40/month | ~$0.01 |
| DynamoDB on-demand | per request | ~$0 |

About **$0.50 a day**. Together with step 1, the running total is about **$1.70 a day**.

### Run it

From `~/Documents/Projects/ecommerce-website`:

```bash
unzip -o ~/Downloads/step-2.zip
cd infra/backend/data
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan
```

Expect **`Plan: 6 to add, 0 to change, 0 to destroy.`** (subnet group, security group,
2 firewall rules, the database, the table). If it fails with *"no matching EC2 VPC found"*,
step 1 isn't applied yet.

Commit (including the new `.terraform.lock.hcl`) and push:

```bash
cd ~/Documents/Projects/ecommerce-website
git add infra/backend .github/workflows/backend-infra.yml
git commit -m "Backend data: RDS MySQL and DynamoDB OrderStatus"
git push
```

Then Actions > **Backend infrastructure (Terraform)** > layer `data`, action `apply`.
RDS takes **5-10 minutes** to create; that's normal.

### Check it worked

```bash
# Status should be "available", PubliclyAccessible False
aws rds describe-db-instances --db-instance-identifier ecommerce-mysql \
  --query 'DBInstances[0].[DBInstanceStatus,EngineVersion,Endpoint.Address,PubliclyAccessible]' --output table

# The generated password lives here (prints it, so only on your own screen)
aws secretsmanager get-secret-value \
  --secret-id "$(aws rds describe-db-instances --db-instance-identifier ecommerce-mysql --query 'DBInstances[0].MasterUserSecret.SecretArn' --output text)" \
  --query SecretString --output text

aws dynamodb describe-table --table-name OrderStatus --query 'Table.[TableStatus,KeySchema]'
```

In the console, **RDS > Databases > ecommerce-mysql > Connectivity & security** shows the
subnets, the security group and "Publicly accessible: No".

**Password rotation:** Secrets Manager rotates this password automatically every 7 days.
Your run is 2-3 days, so it won't happen. If it ever does, services pick up the new
password the next time their tasks restart.

### GitHub role permissions

Nothing to change: PowerUserAccess covers RDS, DynamoDB and Secrets Manager, and it may
create the RDS service-linked role AWS needs the first time you use RDS in an account.

---

## Step 3: the shared platform (`infra/backend/platform`)

Everything the services will share. After this step there's still no backend *running*;
step 4 puts the services on it.

### The picture

```
  Internet
     │ :80
  ┌──▼───────────────────────┐  public subnets
  │ ALB  ecommerce-alb       │  /api/auth/* -> auth-service    (rules come in step 4)
  │ [sg: ecommerce-alb]      │  /api/products/* -> ...
  └──┬───────────────────────┘  anything else -> 404 JSON
     │ :8081-8087
  ┌──▼───────────────────────┐  app subnets (private)
  │ ECS cluster "ecommerce"  │  tasks pull images from ECR, read secrets,
  │ [sg: ecommerce-ecs-tasks]│  call each other via product-service.ecommerce.local
  └──┬───────────────────────┘
     │ :3306
  RDS (step 2)

  ECR:  ecommerce-backend  (tags: auth-service-<sha>, product-service-<sha>, ...)
  Secrets Manager:  ecommerce/jwt-secret, ecommerce/internal-api-key  (+ the RDS one)
```

### What it creates and why

| Thing | Why |
|-------|-----|
| **1 ECR repository** `ecommerce-backend` | A private Docker registry shared by all services. Each image is tagged `<service>-<git sha>`, e.g. `auth-service-3f2a91c`. Tags are *immutable*: once pushed, a tag can never be overwritten, so you always know exactly what's running. Scanned for known vulnerabilities on push; the newest 5 images per service are kept. (Companies usually give each service its own repo; one is simpler for a test and costs the same.) |
| **ECS cluster** `ecommerce` | A named group for the services. With **Fargate** there are no servers: each task gets its own small VM, billed per second. Fargate Spot (~70% cheaper, can be interrupted) is enabled too, for step 4 to choose. |
| **Load balancer** `ecommerce-alb` | The single front door and the "API gateway": it reads the URL path and forwards to the right service. Sits in the public subnets; until step 4 it answers every path with a 404. HTTP only for now; CloudFront adds HTTPS in the last step. |
| **2 security groups** | `ecommerce-alb` (port 80 in from the internet, out only to the tasks) and `ecommerce-ecs-tasks` (service ports in only from the ALB and from other tasks). Rules point at *each other*, not at IPs, because task IPs change on every restart. |
| **Cloud Map namespace** `ecommerce.local` | Private DNS for service-to-service calls, e.g. order-service calls `http://product-service.ecommerce.local:8083/api/products`. Only resolvable inside the VPC. |
| **2 secrets** | `JWT_SECRET` and `INTERNAL_API_KEY`, the values every service needs. Terraform generates random values and writes them straight into Secrets Manager with *write-only* arguments, so they're never in the state file, the plan or GitHub logs. |
| **ECS execution role** `ecommerce-ecs-execution` | What ECS uses to *start* a task: pull the image, write logs, and read exactly three secrets (the two above + the RDS password). What the code inside may do (DynamoDB, Bedrock...) is a separate role per service in step 4. |

**Terraform 1.11 or newer** is needed for the write-only secrets. Check with
`terraform version` (the GitHub workflow already uses 1.17).

**Rotating the secrets:** change `secrets_version` to 2 and apply. New values are generated;
running tasks keep the old ones until they restart, and everyone has to log in again.

### Files

| File | What it does |
|------|--------------|
| `locals.tf` | The list of services with their ports and paths (from each `application.yml`) |
| `lookup.tf` | Finds the VPC, public subnets and the RDS database from steps 1-2 |
| `ecr.tf` | The repository + "keep 5 per service" clean-up rules |
| `ecs.tf` | Cluster, Fargate / Fargate Spot, Cloud Map namespace |
| `security_groups.tf` | The ALB and tasks firewalls |
| `alb.tf` | Load balancer + port 80 listener (default: 404) |
| `secrets.tf` | JWT and internal API key |
| `iam.tf` | Task execution role |

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| Load balancer | ~$0.0225/hour + a little per request | ~$0.55 |
| ALB public IPs (one per AZ) | $0.005/hour each | ~$0.24 |
| 2 secrets | $0.40/month each | ~$0.03 |
| Cloud Map namespace (a Route 53 private zone) | $0.50/month | ~$0.02 |
| ECR | repo free; storage $0.10/GB-month (~6 images x ~200 MB) | ~$0.01 |
| ECS cluster | free (you pay per task, from step 4) | $0 |

About **$0.85 a day**, so the running total is about **$2.55 a day**.

### Run it

Step 2 must be applied first (this layer looks up the database's secret).

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-3.zip
cd infra/backend/platform
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan
```

Expect **`Plan: 21 to add, 0 to change, 0 to destroy.`** (ECR repo + clean-up rules,
cluster + capacity providers + namespace, 7 security group pieces, ALB + listener,
4 secret pieces, 3 IAM pieces).

Commit (with the new `.terraform.lock.hcl`) and push:

```bash
cd ~/Documents/Projects/ecommerce-website
git add infra/backend .github/workflows/backend-infra.yml
git commit -m "Backend platform: ECR, ECS cluster, ALB, secrets, Cloud Map"
git push
```

Then Actions > **Backend infrastructure (Terraform)** > layer `platform`, action `apply`.
About 3-4 minutes (the load balancer is the slow part).

### Check it worked

```bash
cd ~/Documents/Projects/ecommerce-website/infra/backend/platform
curl -i "$(terraform output -raw api_url)/api/products"
```

You should get `HTTP/1.1 404` with `{"error":"No such API route"}`. That's the load
balancer answering; there's just nothing behind it yet.

```bash
aws ecr describe-repositories --query 'repositories[].repositoryName' --output table
aws secretsmanager list-secrets --query 'SecretList[].Name' --output table
```

One repo (`ecommerce-backend`), and three secrets (`ecommerce/jwt-secret`, `ecommerce/internal-api-key`, `rds!db-...`).

### GitHub role permissions

Nothing to change. PowerUserAccess covers ECR, ECS, load balancers, Secrets Manager and
Cloud Map, and the bootstrap's limited IAM policy lets it create `ecommerce-ecs-execution`
(name starts with `ecommerce-`).

---

## Step 4: auth + product on ECS (`infra/backend/services`)

The first running backend. Two services, and the pipeline that builds and deploys them.

### The picture

```
 git push ─▶ GitHub Actions "Backend deploy"
              1. test     mvn verify
              2. build    docker build (one per service, in parallel)
                          push ─▶ ECR ecommerce-backend:auth-service-3f2a91c
                                                       :product-service-3f2a91c
              3. deploy   SSM /ecommerce/backend/image-tag = 3f2a91c
                          terraform apply infra/backend/services
                             └─ ECS rolls to the new images, waits until healthy

 Browser/curl ─▶ ALB :80 ─┬─ /api/auth/*      ─▶ target group ─▶ auth-service task    ─┐
                          └─ /api/products/*  ─▶ target group ─▶ product-service task ─┤ app subnets
                                                                                       ▼
                                                                       RDS thangamart_auth / _product
```

### What it creates, per service

| Thing | Why |
|-------|-----|
| **Log group** `/ecs/ecommerce/<svc>` | Everything the app prints (Spring Boot logs). Kept 3 days. |
| **Task role** `ecommerce-<svc>-task` | What the *code* may do in AWS. For now only ECS Exec (a debugging shell). order, chat etc. get DynamoDB / SNS / Bedrock later. |
| **Task definition** | The recipe: image `ecommerce-backend:<svc>-<sha>`, 0.5 vCPU, 1 GB, port, env variables (DB URL, CORS, other services' `*.ecommerce.local` addresses), and 4 secrets (JWT, internal key, DB user + password) that ECS reads from Secrets Manager at start-up. |
| **Target group** | The load balancer's list of healthy tasks for this service. Checks `GET /api/<svc>/health` every 15 s. |
| **Listener rule** | `/api/auth` and `/api/auth/*` ─▶ auth's target group (and the same for products). This is the "API gateway" part. |
| **Cloud Map service** | Makes `auth-service.ecommerce.local` resolve to the task's private IP, for service-to-service calls. |
| **ECS service** | Keeps `desired_count` (1) tasks running in the private app subnets, no public IP. Replaces crashed tasks. Deploys are *rolling* (new task up and healthy before the old one stops), and if a new version never gets healthy the **circuit breaker** rolls back to the last good one. |

That's 8 resources x 2 services = **16**.

**How Terraform knows which image to run:** the deploy workflow writes the commit id to the
SSM parameter `/ecommerce/backend/image-tag`, and Terraform reads it (`lookup.tf`). So a manual
`terraform plan` always shows what's *actually* deployed, never an old value.

**Settings for now** (all in `variables.tf`): `COOKIE_SECURE=false` (the API is plain HTTP until
CloudFront), `CORS_ALLOWED_ORIGINS=http://localhost:3000` (becomes the CloudFront address later),
`AWS_ENABLED=false` (turned on with the events layer), `ADMIN_EMAILS` empty.

### Files

| File | What it does |
|------|--------------|
| `services.tf` | The list of services (port, path, database, size). Step 4b adds lines here. |
| `ecs_service.tf` | Everything in the table above, created once per service |
| `lookup.tf` | Finds the VPC, database, cluster, ECR repo, ALB, secrets, namespace and the image tag |
| `variables.tf` | Task count, Fargate Spot, CORS, cookie, admin emails |
| `.github/workflows/backend-deploy.yml` | **New.** Test ─▶ build + push images ─▶ terraform apply. Runs on every push that changes `backend/` or `infra/backend/services/`. |
| `.github/workflows/backend-infra.yml` | `services` added to the layer list (for plan / destroy) |

`backend-ci.yml` is now redundant (the deploy workflow runs the same tests first). You can
delete it: `git rm .github/workflows/backend-ci.yml`.

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| 2 Fargate tasks, 0.5 vCPU + 1 GB each | ~$0.025/hour each | ~$1.20 |
| CloudWatch Logs | $0.50/GB ingested | ~$0.01 |
| SSM parameter | free (standard) | $0 |

About **$1.20 a day**, so the running total is about **$3.75 a day**. Each later service
adds ~$0.60/day. `use_fargate_spot = true` cuts the task cost by ~70%.

GitHub Actions minutes are free for public repos.

### Run it

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-4.zip
cd infra/backend/services
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform validate
```

(Don't run `terraform plan` locally yet: it needs the image tag that the first deploy
creates, so it would fail with *"ParameterNotFound"*. After the first deploy it works.)

Commit (with the new `.terraform.lock.hcl`) and push. **This push deploys**, because it
changes `infra/backend/services/`:

```bash
cd ~/Documents/Projects/ecommerce-website
git add infra/backend .github/workflows
git commit -m "Backend services: auth and product on ECS, deploy workflow"
git push
```

Watch Actions > **Backend deploy**. First run takes ~10-12 minutes: tests (~3), Docker builds
(~4, in parallel), then the deploy waits until both services pass their health checks (~3-5).
Later runs are faster thanks to the build cache.

### Check it worked

```bash
cd ~/Documents/Projects/ecommerce-website/infra/backend/services
API=$(terraform output -raw api_url)

curl -s "$API/api/auth/health"; echo
curl -s "$API/api/products/health"; echo
curl -s "$API/api/products/categories"; echo
curl -s "$API/api/products/all" | head -c 400; echo
```

Health should answer, and categories/products should return the 50 seeded products
(product-service created `thangamart_product` and filled it on first start).

Try a login round trip:

```bash
curl -s -X POST "$API/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"email":"test@example.com","password":"Test@12345","firstName":"Test","lastName":"User"}'; echo

curl -s -i -X POST "$API/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"test@example.com","password":"Test@12345"}'
```

Login should return an access token and a `Set-Cookie` header for the refresh token. That
proves the whole chain: load balancer, private task, secrets, and MySQL.

**When something goes wrong**, the logs tell you why:

```bash
aws logs tail /ecs/ecommerce/auth-service --since 15m
aws logs tail /ecs/ecommerce/product-service --follow     # live, Ctrl+C to stop
aws ecs describe-services --cluster ecommerce --services auth-service \
  --query 'services[0].events[:5].message'               # ECS's own story
```

Common first-deploy problems: *"ResourceInitializationError: unable to pull secrets"* = the
execution role or NAT (check step 3); *"Access denied for user"* = DB credentials; the task
keeps restarting with *"health checks failed"* = look at the app log for a stack trace.

**Shell inside a running task** (optional, needs the
[Session Manager plugin](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html)):

```bash
TASK=$(aws ecs list-tasks --cluster ecommerce --service-name product-service --query 'taskArns[0]' --output text)
aws ecs execute-command --cluster ecommerce --task "$TASK" --container product-service --interactive --command "sh"
```

### GitHub role permissions

Nothing to change. PowerUserAccess covers ECR pushes, ECS, CloudWatch Logs, Cloud Map and SSM
parameters; the task roles are named `ecommerce-*-task`, which the bootstrap's IAM policy
allows (including `iam:PassRole`, which ECS needs to give the roles to tasks).

---

## Step 4b: user, cart and order services

Same layer, same workflow, three more services. Nothing new to learn here: that's the payoff
of describing services as a list. The whole change is:

| File | Change |
|------|--------|
| `infra/backend/services/services.tf` | 3 new entries: `user-service` (8082, `/api/users`), `cart-service` (8084, `/api/cart`), `order-service` (8085, `/api/orders`) |
| `.github/workflows/backend-deploy.yml` | the same 3 names added to the build list |

Terraform creates the same 8 things for each (log group, task role, policy, task definition,
target group, load balancer rule, Cloud Map name, ECS service): **24 to add**.

How they talk to each other (all through `*.ecommerce.local`, never through the load balancer):

```
  order-service ──▶ product-service.ecommerce.local:8083   (prices, stock check)
       └────────▶ user-service.ecommerce.local:8082        (addresses)
  cart-service  ──▶ product-service.ecommerce.local:8083
  user-service  ──▶ auth-service.ecommerce.local:8081
```

order-service still has `AWS_ENABLED=false` for now: "order placed" events are only logged and
the `OrderStatus` history isn't written yet. The events step switches it on (SNS topic +
DynamoDB permissions in its task role) together.

**Cost:** 3 more tasks, ~$1.80/day, so the running total is about **$5.55 a day**.

### Run it

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-4b.zip
cd infra/backend/services && terraform plan     # expect: Plan: 24 to add, 0 to change
cd ../../..
git add infra/backend .github/workflows
git commit -m "Backend services: user, cart and order on ECS"
git push
```

The push runs **Backend deploy** again: all 5 images are built for the new commit (the 2 old
services get a new tag too, so they roll to the new image with no visible change). ~10 minutes.

### Check it worked

```bash
cd ~/Documents/Projects/ecommerce-website/infra/backend/services
terraform output health_checks
API=$(terraform output -raw api_url)
for s in auth users products cart orders; do echo -n "$s: "; curl -s -o /dev/null -w '%{http_code}\n' "$API/api/$s/health"; done
```

All five should print `200`.

Then the real end-to-end test, as a logged-in user (uses `jq`; `sudo apt install jq` if needed):

```bash
LOGIN=$(curl -s -X POST "$API/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"test@example.com","password":"Test@12345"}')
TOKEN=$(echo "$LOGIN" | jq -r .accessToken)
USER_ID=$(echo "$LOGIN" | jq -r .user.id)
echo "user $USER_ID, token ${TOKEN:0:20}..."

curl -s "$API/api/users/$USER_ID/profile" -H "Authorization: Bearer $TOKEN"; echo
curl -s "$API/api/cart/$USER_ID"          -H "Authorization: Bearer $TOKEN"; echo
curl -s "$API/api/orders/user/$USER_ID"   -H "Authorization: Bearer $TOKEN"; echo
```

A `401` means the token didn't come through; a `500` means look at that service's log:
`aws logs tail /ecs/ecommerce/order-service --since 15m`.

---

## Step 5: order events (`infra/backend/events`)

The `infra/events` folder you already had, moved in with the other layers and switched on.

### The picture

```
 order-service ──sns:Publish──▶ SNS ecommerce-order-placed
      │                              │ (copies each message to every subscriber)
      │                 ┌────────────┴────────────────┐
      │                 ▼                             ▼
      │    SQS ecommerce-order-emails      SQS ecommerce-stock-updates
      │                 │                             │
      │                 ▼                             ▼
      │    Lambda ecommerce-order-email    product-service (ECS) lowers stock
      │      └─ SES ─▶ customer's inbox
      │
      └──dynamodb:PutItem──▶ OrderStatus  (PLACED, PAID, ... history per order)
```

Each queue has a dead-letter queue (`-dlq`): a message that fails 5 times moves there
instead of blocking everything behind it.

### What changes

| Where | Change |
|-------|--------|
| `infra/backend/events/` | **Moved from `infra/events/`**, state file `backend/events/terraform.tfstate`. It was never applied, so nothing in AWS moves. `backend_access.tf` is gone (see below). |
| `infra/backend/services/aws_access.tf` | **New.** order-service gets `AWS_ENABLED=true`, the topic ARN, the table name, and permission for exactly `sns:Publish` on that topic + `dynamodb:PutItem` on that table. product-service gets `AWS_ENABLED=true`, the queue URL, and permission to read that queue. Other services stay `false`. |
| `.github/workflows/backend-infra.yml` | `events` in the layer list; reads your sender email from the `SES_SENDER_EMAIL` secret. |

**Why `backend_access.tf` went:** it created a standalone IAM *managed policy*, which the GitHub
role isn't allowed to do (`iam:CreatePolicy` isn't in its limited IAM rights). The same
permissions now live as *inline* policies on the task roles, which it may manage. Smaller
blast radius too: each service gets only its own part.

**SES (the email sender):** `sender_email` must be an address you can open. AWS emails it a
verification link on apply; nothing is sent until you click it. New accounts are in the SES
*sandbox*: emails only go TO verified addresses too, so register your test user with that
same address (or verify a second one in SES > Identities).

### What it costs

SNS, SQS and Lambda stay inside their free tiers at this scale; SES is $0.10 per 1,000
emails. product-service polls its queue constantly (~130,000 requests/month, free tier is 1M).
About **$0 a day**. Running total stays about **$5.55 a day**.

### Run it: two pushes, in this order

The services layer looks up the topic and queue, so they must exist before it deploys.

**1. GitHub secret.** Repo **Settings > Secrets and variables > Actions > New repository
secret**: `SES_SENDER_EMAIL` = the address emails come from (one you can open).
Optional: `ADMIN_ALERT_EMAIL` = gets a raw copy of every order event.

**2. Push the events layer and apply it:**

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-5.zip
git rm -r -q infra/events                       # the old copy; it now lives in infra/backend/events
cd infra/backend/events
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan -var="sender_email=you@example.com"   # expect: Plan: 15 to add (16 with the admin alert)
cd ../../..
git add infra/events infra/backend/events infra/backend/README.md .github/workflows/backend-infra.yml
git commit -m "Backend events: SNS, SQS, order email Lambda"
git push
```

That push changes no services, so nothing deploys. Now Actions > **Backend infrastructure** >
layer `events`, action `apply`. Then **click the link in the AWS verification email**.

**3. Push the services change.** This one deploys (order and product restart with AWS on):

```bash
git add infra/backend/services
git commit -m "Order and product services use SNS, SQS and DynamoDB"
git push
```

### Check it worked

Place a real order as the test user (whose email is verified), then:

```bash
# 1. order-service published it (look for "Published order")
aws logs tail /ecs/ecommerce/order-service --since 10m | grep -i -E "publish|sns"

# 2. The confirmation email arrived. If not, the Lambda log says why:
aws logs tail /aws/lambda/ecommerce-order-email --since 10m

# 3. Stock went down: product-service logged it
aws logs tail /ecs/ecommerce/product-service --since 10m | grep -i stock

# 4. Status history in DynamoDB
aws dynamodb scan --table-name OrderStatus --max-items 5 \
  --query 'Items[].[orderId.S,eventTime.S,status.S]' --output table

# 5. Nothing stuck in the dead-letter queues (both should say 0)
for q in ecommerce-order-emails-dlq ecommerce-stock-updates-dlq; do
  echo -n "$q: "; aws sqs get-queue-attributes --attribute-names ApproximateNumberOfMessages \
    --queue-url "$(aws sqs get-queue-url --queue-name $q --query QueueUrl --output text)" \
    --query Attributes.ApproximateNumberOfMessages --output text
done
```

No frontend yet? Place the order with curl (log in first as in step 4b so `$TOKEN` is set):

```bash
curl -s -X POST "$API/api/orders/create" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"items":[{"productId":1,"quantity":1}],
       "shippingAddress":{"fullName":"Test User","addressLine1":"1 Main St","city":"Chicago","zipCode":"60601","country":"US"}}'; echo
```

Or test only the event plumbing with the `aws sns publish` example in
[events/README.md](events/README.md).

### GitHub role permissions

Nothing to change, now that the managed policy is gone: SNS, SQS, SES, Lambda and
DynamoDB are all PowerUserAccess, and the Lambda's role is `ecommerce-order-email-lambda`.

---

## Step 5b: payment-service as a Lambda with SnapStart

### The picture

```
 Browser ─▶ ALB ─┬─ /api/orders/*    ─▶ order-service (ECS task, runs 24/7)
                 └─ /api/payments/*  ─▶ target group (type: lambda)
                                          └─▶ Lambda ecommerce-payment, alias "live"
                                                 ├─ app subnets, same firewall as the tasks
                                                 ├─ MySQL thangamart_payment
                                                 └─ order-service.ecommerce.local (mark order PAID)
```

**Why a Lambda?** Payments are called once per order. An ECS task would run (and bill) all day
to wait for that. A Lambda costs nothing while idle and scales by itself.

**Why SnapStart?** A "cold" Lambda has to start Spring Boot first: ~10 seconds, too slow for a
checkout. With SnapStart, Lambda starts Spring *once* when a new version is published, takes
a snapshot of the memory, and every cold start resumes from that snapshot (~1 second).
Snapshots belong to *published versions*, so the load balancer calls the alias `live`,
which Terraform moves to the newest version on every deploy. SnapStart costs nothing extra
for Java.

### Code changes (`backend/payment-service`)

The same Spring Boot app runs in both places. Locally and in docker compose nothing changes.

| File | What |
|------|------|
| `lambda/StreamLambdaHandler.java` | **New.** Lambda entry point. Hands each load balancer event to Spring as a normal HTTP request ([aws-serverless-java-container](https://github.com/aws/serverless-java-container)), and strips `/api/payments` like `context-path` does under Tomcat. |
| `config/AwsSecretsEnvironmentPostProcessor.java` + `META-INF/spring.factories` | **New.** ECS injects secrets as env variables; Lambda can't. When `JWT_SECRET_ARN` etc. are set (only on the Lambda), this reads them from Secrets Manager at start-up and provides `JWT_SECRET`, `INTERNAL_API_KEY`, `DB_USERNAME`, `DB_PASSWORD`. |
| `pom.xml` | + `aws-serverless-java-container-springboot3`, + AWS SDK `secretsmanager`, + an assembly step that builds `target/payment-lambda.zip` (classes at the root, jars in `lib/`, no Tomcat). `app.jar` is still built as before. |
| `src/assembly/lambda-zip.xml` | **New.** That zip's layout. |

Tested here: the package builds, the existing tests pass, and the Lambda handler answers an
ALB-style event (`/api/payments/health` → 200, `/api/payments/order/1` without a token → 401).

### Infrastructure changes

| File | What |
|------|------|
| `infra/backend/platform/artifacts.tf` | **New.** S3 bucket `ecommerce-lambda-artifacts-<account>`. The zip is ~70 MB and Lambda only takes 50 MB directly, so it goes through S3. Old zips expire after 14 days. |
| `infra/backend/services/payment.tf` | **New.** Log group, role `ecommerce-payment-lambda` (VPC access + read the 3 secrets), the function (Java 21, 2 GB, 30 s, SnapStart), alias `live`, a *lambda* target group, permission for the ALB to invoke it, and the `/api/payments/*` rule. 10 resources. |
| `.github/workflows/backend-deploy.yml` | **Reorganised** (fixes the *429 Too Many Requests* from Maven Central): ONE `mvn verify` runs the tests and builds every jar + the payment zip, with Maven's cache kept between runs and retries on 429/503. Then, in parallel: one small Docker image per ECS service from its finished jar, and the payment zip uploaded as `payment-service/<sha>.zip`. Then the deploy, which also publishes a new Lambda version. Before, each of the 5 image builds downloaded every library from Maven Central at the same time, which is what got rate-limited. |
| `backend/Dockerfile.runtime` | **New.** Runtime-only image: just Java + the prebuilt `app.jar`. The original `Dockerfile` (Maven inside Docker) stays for docker compose. |

### What it costs

Lambda: $0.20 per million requests + $0.0000167 per GB-second. A test checkout costs a
fraction of a cent; idle costs **$0**. The bucket holds a few 70 MB zips: ~$0.

### Run it: two pushes

The bucket must exist before the deploy workflow uploads to it.

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-5b.zip

# 1. the bucket
cd infra/backend/platform && terraform plan      # expect: Plan: 2 to add
cd ../../..
git add infra/backend/platform infra/backend/README.md
git commit -m "Platform: S3 bucket for Lambda packages"
git push
```

Actions > **Backend infrastructure** > layer `platform`, action `apply`.

```bash
# 2. the code + Lambda (this push deploys)
git rm -q .github/workflows/backend-ci.yml 2>/dev/null   # the deploy workflow runs the same tests
git add backend/payment-service backend/Dockerfile.runtime infra/backend/services .github/workflows
git commit -m "payment-service as a Lambda with SnapStart"
git push
```

Backend deploy: ~12 minutes. Publishing the first version takes a couple of minutes longer
than an ECS deploy, because Lambda starts Spring and takes the snapshot right then.

### Check it worked

```bash
cd ~/Documents/Projects/ecommerce-website/infra/backend/services
API=$(terraform output -raw api_url)
curl -s "$API/api/payments/health"; echo          # {"message":"Payment service is running"}

aws lambda get-alias --function-name ecommerce-payment --name live --query FunctionVersion
aws lambda get-function-configuration --function-name ecommerce-payment:live \
  --query '[SnapStart.OptimizationStatus,State]'   # ["On","Active"]
```

Pay for the order from step 5 (log in first so `$TOKEN` is set; a card number ending in
`0000` simulates a decline):

```bash
curl -s -X POST "$API/api/payments/process" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"orderId":1,"paymentMethod":"CREDIT_CARD","cardNumber":"4111 1111 1111 1111"}'; echo
curl -s "$API/api/orders/1" -H "Authorization: Bearer $TOKEN"; echo     # status should now be PAID
```

The Lambda's log shows
`RESTORE_START` / `RESTORE_REPORT` lines: that's SnapStart resuming from the snapshot:

```bash
aws logs tail /aws/lambda/ecommerce-payment --since 15m
```

### Two problems we hit (fixed in this zip)

- **product-service: "Too many connections" (MySQL error 1040).** A `db.t4g.micro` allows only
  ~60 connections. Spring opens a pool of 10 per task by default, and a rolling deploy briefly
  runs old + new tasks of every service. Now each ECS task uses at most 4
  (`SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE`) and each Lambda instance 2. And because the
  *old* tasks keep their pools of 10 until a deploy replaces them (which the full database
  prevented), `infra/backend/data/rds.tf` now also raises MySQL's `max_connections` to 150 with
  a parameter group. Switching parameter group needs one database reboot (~2 min).
- **Lambda: "InsufficientRolePermissions".** IAM takes a few seconds to spread a new role's
  permissions, and Lambda checked too early. Terraform now waits 20 s (`time_sleep`) between
  attaching the permissions and creating the function. This adds the `hashicorp/time`
  provider, so run `terraform init` in `infra/backend/services` once and commit the updated
  `.terraform.lock.hcl`.
- **Load balancer: "Lambda function ... is not in Active state".** With SnapStart a new version
  stays *Pending* for a few minutes while the snapshot is made. Terraform now runs
  `aws lambda wait published-version-active` before pointing the `live` alias (and the load
  balancer) at it.

### GitHub role permissions

Nothing to change: Lambda and S3 are PowerUserAccess, the role is `ecommerce-payment-lambda`,
and attaching AWS's managed `AWSLambdaVPCAccessExecutionRole` to an `ecommerce-*` role is allowed.

---

## Step 6: the chatbot (chat-service + Amazon Bedrock)

### The picture

```
 Browser ─▶ ALB /api/chat/* ─▶ chat-service (ECS, private subnet)
                                 ├─ product-service.ecommerce.local  (search the real catalogue)
                                 ├─ order-service.ecommerce.local    (the user's own orders)
                                 └─ NAT ─▶ Amazon Bedrock (Converse API): Claude Sonnet 4.6
                                            with tools searchProducts / getOrderStatus
```

Same pattern as step 4b: one more entry in `services.tf`, one more name in the workflow's
build list. What's new is AWS permission to call Bedrock, and the chat code now talks to
Bedrock through the **Converse API**, which is the same for every model. So the chatbot can
run on Claude Sonnet 4.6 (the default), another Claude, or Amazon Nova, and switching is one setting.

### What changes

| File | Change |
|------|--------|
| `backend/chat-service/.../BedrockService.java` | Uses Bedrock's Converse API instead of Claude's own request format; tool use works the same for Claude and Nova |
| `backend/chat-service/.../Documents.java` | Small helper: JSON ⇄ AWS SDK `Document` (tool inputs and schemas) |
| `backend/chat-service/.../ChatTools.java` | `maxPrice` also accepted as text (some models send numbers that way) |
| `backend/chat-service/src/test/.../BedrockServiceTest.java` | Tests rewritten for Converse (7 tests, fake Bedrock) |
| `infra/backend/services/services.tf` | `chat-service` (8087, `/api/chat`, database `thangamart_chat`) |
| `infra/backend/services/aws_access.tf` | The model choice (`local.bedrock_model_id`, default `us.anthropic.claude-sonnet-4-6`); chat-service gets `BEDROCK_MODEL_ID`, `BEDROCK_EFFORT` and permission for `bedrock:InvokeModel` on exactly that model |
| `infra/backend/services/variables.tf` | `bedrock_model_id` (empty = the default above), `bedrock_effort` (empty = not sent; Claude only, ignored for Nova) |
| `.github/workflows/backend-deploy.yml`, `backend-infra.yml` | `chat-service` in the build list; GitHub variable `BEDROCK_MODEL_ID` passed to Terraform |

**Why the permission names two things:** a model ID like `us.anthropic.claude-sonnet-4-6` is a
*cross-region inference profile*. Bedrock may run each request in any of several US regions,
whichever has capacity. So the role may use the profile (in us-east-1) **and** the model itself
in any region (`arn:aws:bedrock:*::foundation-model/anthropic.claude-sonnet-4-6*`).

### Before you push: check the model answers (once)

Do one call yourself from your laptop with the model you'll use (the service's role
deliberately can't do account sign-ups):

```bash
MODEL=us.anthropic.claude-sonnet-4-6    # or e.g. us.anthropic.claude-haiku-4-5-20251001-v1:0, us.amazon.nova-pro-v1:0
aws bedrock-runtime converse --region us-east-1 --model-id "$MODEL" \
  --messages '[{"role":"user","content":[{"text":"Say hello in five words."}]}]' \
  --query 'output.message.content[0].text' --output text
```

- A short hello = ready.
- Claude says *"Model use case details have not been submitted"* = open **Amazon Bedrock >
  Model catalog**, pick the Claude model (region N. Virginia), submit the form, wait a few
  minutes, try again.
- *"... is not available for this account"* = your account can't use that model yet (for
  Claude, new accounts are often limited until the use-case form is approved or AWS Support
  raises access). Pick one that answers (on this account: Sonnet 4.6, Haiku 4.5, Nova Lite/Pro did; the 5.x models didn't).
- Note: `aws bedrock list-inference-profiles` lists every profile in the region, not only the
  ones your account may use, so a model being listed doesn't mean it will answer.

### Switching the chatbot's model (no code change)

The model is chosen in one place. Set a GitHub **repository variable** (Settings > Secrets and
variables > Actions > Variables) named `BEDROCK_MODEL_ID` to the ID that answered above, e.g.
`us.anthropic.claude-sonnet-4-6`. Both workflows pass it to Terraform; if it isn't set, the default
in `infra/backend/services/aws_access.tf` (Claude Sonnet 4.6) is used. For a local plan with another model:
`terraform plan -var bedrock_model_id=<id>`. To switch later, change the variable and re-run the
deploy (Actions > Backend deploy > Re-run, or `services` apply in Backend infra). The permission
follows the model automatically. The model must support tool use (Nova and every current Claude do).

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| 1 more Fargate task | ~$0.025/hour | ~$0.60 |
| Bedrock | per token; see [Bedrock pricing](https://aws.amazon.com/bedrock/pricing/) | Sonnet 4.6: about a cent per message (Haiku 4.5 or Nova Lite: less); ~$0 when nobody chats |

Running total about **$6.15 a day** (plus whatever chatting you do).

### Run it

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-6.zip
cd infra/backend/services && terraform plan     # expect: 9 to add (chat-service's 8 + its Bedrock policy)
cd ../../..
git add backend/chat-service infra/backend .github/workflows
git commit -m "Chat service on ECS with Amazon Bedrock"
git push
```

### Check it worked

```bash
cd ~/Documents/Projects/ecommerce-website/infra/backend/services
API=$(terraform output -raw api_url)
curl -s "$API/api/chat/health"; echo

# as a guest (the website sends a random guestId + sessionId; any text works here)
curl -s -X POST "$API/api/chat/message" -H 'Content-Type: application/json' \
  -d '{"message":"Do you have yoga mats? What do they cost?","sessionId":"test-1","guestId":"guest-test"}'; echo

# logged in (TOKEN from step 4b): it can look up YOUR orders
curl -s -X POST "$API/api/chat/message" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"message":"What is the status of my last order?","sessionId":"test-2"}'; echo
```

The answers should name real products and prices from your catalogue. If the reply is an
apology, the log says why (`AccessDeniedException` = the model step above, `ValidationException`
= the model ID):

```bash
aws logs tail /ecs/ecommerce/chat-service --since 15m | grep -i -E "bedrock|error"
```

### GitHub role permissions

Nothing to change: the role only creates the IAM policy; it never calls Bedrock itself.

---

## Step 7: the website on S3 + CloudFront (`infra/backend/frontend`)

### The picture

```
                             ┌─ /api/*        ─▶ ALB (port 80, CloudFront-only firewall) ─▶ ECS / Lambda
 Browser ──HTTPS──▶ CloudFront
   https://dxxxx.cloudfront.net └─ everything else ─▶ S3 bucket (private; only CloudFront may read)
```

One address for the app and the API. The React app already calls `/api/...` on the
address it was loaded from (`REACT_APP_API_URL` empty), so nothing in the app changes:

- **No CORS problems:** browser, app and API share one origin.
- **HTTPS for free:** every distribution gets `https://<random>.cloudfront.net` with a
  certificate. No domain needed. (With a domain you'd add an ACM certificate and an alias.)
- **The login cookie becomes HTTPS-only** (`COOKIE_SECURE=true`); it stays first-party, so
  `SameSite=Strict` keeps working.
- **The load balancer is closed to the internet.** Its firewall now allows only AWS's
  CloudFront address list (`com.amazonaws.global.cloudfront.origin-facing`).
- **React Router pages** (`/product/12`, `/cart`): a tiny CloudFront Function sends
  `index.html` for any path without a file extension (what nginx's `try_files` did on the EC2).

### What changes

| File | Change |
|------|--------|
| `infra/backend/frontend/` (new layer) | private S3 bucket + bucket policy (this distribution only), Origin Access Control, CloudFront Function `spa-rewrite.js`, the distribution (S3 + ALB origins, `/api/*` uncached with cookies passed through, 60 s API timeout for the chatbot), and 3 SSM parameters `/ecommerce/frontend/{url,bucket,distribution-id}` |
| `infra/backend/platform/security_groups.tf` | ALB port 80 from the CloudFront prefix list instead of `0.0.0.0/0`; `alb_open_to_internet = true` reopens it for testing |
| `infra/backend/services/site.tf` (new) | reads `/ecommerce/frontend/url`: when it exists, CORS = that address, `COOKIE_SECURE=true`, and the outputs (`api_url`, health checks) use it. Before the frontend layer exists it changes nothing |
| `.github/workflows/frontend-deploy.yml` | rewritten: lint, test, build, `s3 sync` (hashed `static/` files cached a year, the rest `no-cache`), CloudFront invalidation, check |
| `.github/workflows/backend-infra.yml` | new layer choice `frontend` |
| `.github/workflows/infra.yml`, `infra/frontend/`, `frontend/nginx.conf` | **delete** (the old EC2 stack, already destroyed) |

### What it costs

| Thing | Price | Per day |
|-------|-------|---------|
| CloudFront | free tier: 1 TB out + 10 M requests a month | $0 |
| CloudFront Function | free tier: 2 M calls a month | $0 |
| S3 bucket (a few MB) | $0.023/GB-month | $0 |

Still about **$6.15 a day** in total; the NAT gateway, load balancer and Fargate tasks are
the bill. CloudFront doesn't add to it at this size.

### Run it

**1. Unzip, remove the old EC2 pieces, plan the new layer:**

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-7.zip
git rm -r -q infra/frontend .github/workflows/infra.yml frontend/nginx.conf
cd infra/backend/frontend
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan       # expect: 10 to add
cd ../platform && terraform plan    # expect: only the ALB port-80 rule changes (0.0.0.0/0 -> CloudFront list)
cd ../../..
```

**2. Commit and push:**

```bash
git add -A infra .github frontend
git commit -m "Frontend on S3 + CloudFront, ALB closed to CloudFront only"
git push
```

The push runs **Backend deploy** on its own (services changed). That's harmless: the
frontend layer doesn't exist yet, so nothing changes for the services.

**3. Apply, in this order** (Actions > Backend infrastructure > Run workflow, action `apply`):

1. layer `frontend` (~5 minutes: CloudFront copies itself to its edge locations). The
   summary shows `site_url`.
2. layer `platform` (closes the ALB to everyone but CloudFront; seconds).
3. layer `services` (picks up the CloudFront address: CORS + HTTPS-only cookie; the six
   services roll over, ~5 minutes).

Then Actions > **Frontend (build and deploy)** > Run workflow (it only runs on its own when
`frontend/app` changes).

### Check it worked

```bash
SITE=$(cd infra/backend/frontend && terraform output -raw site_url); echo $SITE
curl -sI "$SITE/" | head -1                         # HTTP/2 200 (from S3)
curl -sI "$SITE/product/12" | head -1               # HTTP/2 200 (index.html; React shows the page)
curl -s  "$SITE/api/products/health"; echo          # through CloudFront to the ALB
curl -s -m 5 "http://$(aws elbv2 describe-load-balancers --names ecommerce-alb \
  --query 'LoadBalancers[0].DNSName' --output text)/api/products/health" || echo "ALB closed to the internet: good"
```

Then open the site in the browser: browse products, register, log in, add to cart, check out,
ask the chatbot. In DevTools > Application > Cookies the refresh cookie should show **Secure**.
From now on, use `$SITE` wherever earlier steps used the ALB address (`terraform output api_url`
in `services` already prints it).

**If something's off:**
- *Blank page / old app:* re-run Frontend deploy (it clears the CloudFront cache).
- *`/api/...` gives 504:* the ALB firewall must allow CloudFront; check the `platform` apply ran.
- *Login works but you're logged out on refresh:* the `services` apply hasn't run yet (cookie
  was set for the old setup); run it, then log in again.

### GitHub role permissions

Nothing to change: PowerUserAccess covers CloudFront, S3 and SSM.

---

## Step 8: from ECS to Kubernetes (`infra/backend/eks` + Helm)

### The picture

```
 Browser ─▶ CloudFront ─▶ ALB (unchanged: same listener, same path rules, same target groups)
                            │  target groups now filled by EKS instead of ECS
                            ▼
   ┌──────── EKS cluster "ecommerce" (Auto Mode), app subnets (private) ────────┐
   │ namespace ecommerce                                                         │
   │   Deployment auth-service ─ pod(s)     Service auth-service:8081            │
   │   Deployment user-service ─ pod(s)     Service user-service:8082   ...      │
   │   TargetGroupBinding per service: "put this Service's pods in that TG"      │
   │   Secret backend-secrets (JWT, internal key, DB login)                      │
   │   ServiceAccounts: order/product/chat get an IAM role (Pod Identity)        │
   └─────────────────────────────────────────────────────────────────────────────┘
        │ RDS, DynamoDB, SNS/SQS, Bedrock: all unchanged
   payment Lambda: unchanged, now calls the services through CloudFront
```

**What stays:** VPC, RDS, DynamoDB, SNS/SQS, ECR (same images, same `<service>-<sha>` tags),
the ALB and its rules, CloudFront, the payment Lambda, the deploy workflow's flow (build →
push → SSM tag → `terraform apply` in `services`).

**What changes:** ECS services, task definitions, task roles and Cloud Map names are
replaced by Kubernetes objects. The ECS cluster, Cloud Map namespace and execution role in
`platform` stay but sit unused (they cost nothing).

### Words you'll meet

| Kubernetes | What it is | ECS equivalent |
|---|---|---|
| **Pod** | one running copy of a service's container | task |
| **Deployment** | keeps N pods running, rolls them over to a new image | ECS service |
| **Service** | stable name + port inside the cluster (`http://order-service:8085`) | Cloud Map name |
| **ServiceAccount** | identity of a pod; Pod Identity maps it to an IAM role | task role |
| **Secret** | values handed to pods as env vars | `secrets` in the task definition |
| **TargetGroupBinding** | "register this Service's pods in that ALB target group" | `load_balancer` block |
| **Helm chart** | a folder of templated YAML (`k8s/ecommerce-backend`), installed as one "release" | — |
| **Auto Mode** | AWS runs nodes, DNS, networking, the LB controller; it starts EC2 nodes when pods need room | Fargate |

### Why these choices (lean)

- **Auto Mode**, not managed node groups: no node groups to size or patch, no add-ons or
  Helm charts for the load balancer controller to install. Nodes come and go with the pods.
- **The ALB stays in Terraform.** Kubernetes only fills in the targets (TargetGroupBinding),
  so CloudFront, the path rules and the payment Lambda rule don't change at all.
- **Helm, installed by Terraform** (`helm_release` in `services/kubernetes.tf`): the YAML is
  real Kubernetes you can read in `k8s/`, and deploys still happen with one `terraform apply`.
- **Secrets:** Terraform reads them from Secrets Manager and puts them in one Kubernetes
  Secret. A company would usually use the External Secrets Operator instead; for a few days,
  this is simpler.
- **Pod Identity** for AWS access (order → SNS/DynamoDB, product → SQS, chat → Bedrock):
  same inline policies as before, on roles `ecommerce-<svc>-pod`.
- **No CloudWatch logs** for pods: use `kubectl logs` (below). Fewer moving parts.

### What changes

| File | Change |
|------|--------|
| `infra/backend/eks/` (new layer) | cluster `ecommerce` (Kubernetes 1.37, Auto Mode, private subnets, standard support only), roles `ecommerce-eks-cluster` + `ecommerce-eks-node` (AWS-managed policies only), admin access for the GitHub role and your IAM user, firewall rule ALB → pods on 8081-8087 |
| `k8s/ecommerce-backend/` (new Helm chart) | per service: Deployment (startup/readiness/liveness probes on `/api/<svc>/health`, 250m CPU / 768Mi requested, 1Gi limit), Service, ServiceAccount, TargetGroupBinding; one Secret |
| `infra/backend/services/kubernetes.tf` (new) | the Helm release, with all values (image tag, env, target group ARNs, secrets) |
| `infra/backend/services/target_groups.tf` (new) | target groups + rules, moved out of `ecs_service.tf`, now tagged `eks:eks-cluster-name` (Auto Mode only touches tagged ones) |
| `infra/backend/services/pod_identity.tf` (was `aws_access.tf`) | pod roles + Pod Identity associations |
| `infra/backend/services/ecs_service.tf`, `aws_access.tf` | **delete** |
| `services.tf`, `payment.tf`, `lookup.tf`, `variables.tf`, `versions.tf` | Kubernetes service URLs; Lambda calls through CloudFront; `replicas` replaces `desired_count`/`use_fargate_spot`; Helm provider |
| `.github/workflows/backend-infra.yml` | layer `eks`; GitHub variable `EKS_ADMIN_ARN` → your kubectl access |
| `.github/workflows/backend-deploy.yml` | also runs on `k8s/**`; summary shows `kubectl get pods` |

### What it costs

| Thing | Price | Per day |
|---|---|---|
| EKS cluster (control plane) | $0.10/hour | $2.40 |
| Auto Mode nodes (EC2, ~1-2 small instances for 6 pods) + Auto Mode fee (~12% on top) | depends on what it picks | ~$3-5 |
| 6 Fargate tasks | gone | −$3.60 |

So roughly **+$3 a day** over ECS, about **$9 a day** in total. The NAT gateway, ALB, RDS
and CloudFront are unchanged.

### Before you start (once)

```bash
sudo snap install kubectl --classic              # kubectl on Ubuntu
aws sts get-caller-identity --query Arn --output text   # your IAM user ARN
```

In GitHub: Settings > Secrets and variables > Actions > **Variables** > New variable
`EKS_ADMIN_ARN` = that ARN (a variable or a secret both work).

### Run it (two pushes)

The deploy workflow runs on every push to `infra/backend/services`, and it needs the
cluster to exist. So the cluster goes first.

**1. The cluster:**

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-8.zip
cd infra/backend/eks
terraform init -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)"
terraform plan -var admin_user_arn="$(aws sts get-caller-identity --query Arn --output text)"   # expect: 16 to add
cd ../../..
git add infra/backend/eks .github/workflows/backend-infra.yml
git commit -m "EKS cluster (Auto Mode)"
git push
```

Then Actions > Backend infrastructure > layer **`eks`**, `apply` (~10-15 minutes). Check it:

```bash
aws eks update-kubeconfig --region us-east-1 --name ecommerce
kubectl get nodes        # "No resources found": right, Auto Mode starts nodes only when pods need them
kubectl get ns
```

**2. The services move over:**

```bash
git rm -q infra/backend/services/ecs_service.tf infra/backend/services/aws_access.tf
cd infra/backend/services && terraform init -upgrade -backend-config="bucket=ecommerce-tfstate-$(aws sts get-caller-identity --query Account --output text)" >/dev/null
terraform plan     # ECS services, task definitions, task roles, Cloud Map names and log groups destroyed;
                   # pod roles, Pod Identity associations and the Helm release added; target groups tagged
cd ../../..
git add -A infra/backend/services k8s .github/workflows/backend-deploy.yml infra/backend/README.md
git commit -m "Backend services on EKS with Helm"
git push
```

Backend deploy builds the images and applies `services`. Expect a few minutes of errors on the
site while the ECS tasks stop and the first node + pods start (~5-8 minutes in total).

### Check it worked

```bash
kubectl get nodes                                  # 1-2 nodes, started by Auto Mode
kubectl get pods -n ecommerce                      # 6 pods, all 1/1 Running
kubectl get svc,targetgroupbinding -n ecommerce
aws elbv2 describe-target-health --target-group-arn \
  "$(aws elbv2 describe-target-groups --names ecommerce-auth --query 'TargetGroups[0].TargetGroupArn' --output text)" \
  --query 'TargetHealthDescriptions[].TargetHealth.State'   # ["healthy"]
SITE=$(cd infra/backend/frontend && terraform output -raw site_url)
curl -s "$SITE/api/products/health"; echo
```

Then use the site: log in, cart, checkout, chatbot.

### Everyday kubectl

```bash
kubectl logs -n ecommerce deploy/order-service --tail=50 -f     # an app's log (Ctrl+C to stop)
kubectl describe pod -n ecommerce -l app.kubernetes.io/name=chat-service   # why a pod won't start (Events at the bottom)
kubectl exec -n ecommerce -it deploy/cart-service -- sh          # a shell inside the pod
kubectl rollout restart -n ecommerce deploy/product-service      # restart one service
kubectl scale -n ecommerce deploy/product-service --replicas=2   # temporary; the next deploy resets it (use var.replicas)
helm list -n ecommerce                                           # the release and its revision (needs helm: sudo snap install helm --classic)
```

**If a deploy fails:** Helm waits up to 15 minutes for all pods to be ready and otherwise rolls
back to the previous release (like the ECS circuit breaker). `kubectl get pods -n ecommerce`
shows which one; `kubectl logs` / `describe` show why. A pod stuck in `Pending` for more than a
few minutes usually means Auto Mode couldn't start a node: `kubectl get events -n ecommerce`.

### GitHub role permissions

Nothing to add. PowerUserAccess covers EKS, and the role may create `ecommerce-*` roles and
attach AWS-managed policies to them (that's all the cluster and node roles use). EKS creates
its service-linked role by itself on first use.

---

## Step 9: monitoring with New Relic and Datadog (`infra/backend/monitoring`)

### The picture

```
  New Relic (free tier)                        Datadog (14-day trial)
        ▲  metrics, logs, traces                     ▲  metrics, logs, traces
        │                                            │
 ┌──────┴──────── EKS cluster "ecommerce" ───────────┴───────────────────────┐
 │ namespace newrelic                    namespace datadog                    │
 │   infrastructure agent (per node)       Agent (per node): metrics, logs,   │
 │   kube-state-metrics, kube-events         receives traces                  │
 │   Fluent Bit (per node): pod logs       Cluster Agent: cluster data +      │
 │   k8s-agents-operator ─┐                  APM webhook ─┐                   │
 │                        │ when a pod starts, ONE of them adds its Java agent │
 │ namespace ecommerce    ▼                               ▼                   │
 │   auth / user / product / cart / order / chat pods  (no code change)       │
 └────────────────────────────────────────────────────────────────────────────┘
```

Only **one** tool runs at a time, picked by the GitHub variable `MONITORING_TOOL`
(`newrelic` / `datadog` / `none`). That tool brings everything: metrics, logs and Java APM.
Both keys can stay in GitHub; switching is one variable + one apply (step 9c below).

### Words you'll meet

| Word | What it is |
|---|---|
| **APM** (application performance monitoring) | traces of each request through your code: which endpoint is slow, which SQL query, which call to another service, error rates |
| **Agent** | a program that collects data and sends it to the tool. Here: one per node (DaemonSet) for metrics + logs, and a **Java agent** inside each app pod for APM |
| **DaemonSet** | "run one pod on every node" (Kubernetes) |
| **Auto-instrumentation** | a webhook changes each new pod on the way in: adds an init container that copies the Java agent into the pod and sets `JAVA_TOOL_OPTIONS=-javaagent:...`. Your image and code stay the same |
| **Instrumentation** (New Relic) | a small Kubernetes object that says which pods get the agent (`k8s/newrelic-apm`) |
| **Single Step Instrumentation** (Datadog) | Datadog's name for the same thing, set in the chart's `datadog.apm.instrumentation` values |

### What changes

| File | Change |
|------|--------|
| `infra/backend/monitoring/` (new layer) | `newrelic.tf`: chart `nri-bundle` 9.0.5 (infrastructure, kube-state-metrics, events, logging, + operator when New Relic does APM), low data mode. `datadog.tf`: chart `datadog` 3.286.1 (Agent + Cluster Agent, all container logs, APM injection for namespace `ecommerce` when Datadog does APM; service name = the pod's `app.kubernetes.io/name`, `env:demo`). `locals.tf` picks the APM tool and stops with a clear error if its key is missing |
| `k8s/newrelic-apm/` (new, tiny chart) | the New Relic `Instrumentation`: Java agent for every pod in `ecommerce` |
| `.github/workflows/backend-infra.yml` | layer `monitoring`; reads secrets `NEW_RELIC_LICENSE_KEY`, `DATADOG_API_KEY`, variables `DATADOG_SITE`, `MONITORING_TOOL` |

Nothing in `services`, `k8s/ecommerce-backend` or the Java code changes.

### What it costs

| Thing | Price |
|---|---|
| New Relic | free tier: 100 GB of data a month and 1 full user. Low data mode + a few days of a small cluster stays far below that |
| Datadog | free for the 14-day trial; after that it bills per host, so **destroy this layer (or delete the secret and apply) before the trial ends** |
| AWS | the agents need ~0.5-1 vCPU and ~1-1.5 GB in total, so Auto Mode may start one more small node: roughly **+$1-2 a day** while the layer exists |

### Before you start (once)

**New Relic:** sign up at newrelic.com (free). Then your name (bottom left) > **API keys** >
copy the key of type **INGEST - LICENSE** (not "USER"). In GitHub: Settings > Secrets and
variables > Actions > **Secrets** > `NEW_RELIC_LICENSE_KEY`.

**Datadog:** start the trial at datadoghq.com. Pick the US1 region unless you have a reason not to.
Then Organization Settings > **API Keys** > copy one. In GitHub: secret `DATADOG_API_KEY`.
Look at the address you log in at: `app.datadoghq.com` = site `datadoghq.com` (the default, nothing to set);
anything else (e.g. `us5.datadoghq.com`): add a **variable** `DATADOG_SITE` with that value.

**Which tool runs:** GitHub **variable** `MONITORING_TOOL` = `newrelic`, `datadog` or `none`.
Unset = New Relic if its key exists, else Datadog. You can switch any time (below).

**Wake the backend up** (it's paused): start the database, then bring the pods back.

```bash
aws rds start-db-instance --db-instance-identifier ecommerce-mysql
aws rds wait db-instance-available --db-instance-identifier ecommerce-mysql    # ~5 minutes
kubectl scale deploy -n ecommerce --all --replicas=1
kubectl get pods -n ecommerce -w          # wait for 6 x 1/1 Running, Ctrl+C
```

### Run it

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-9.zip
git add infra/backend/monitoring k8s/newrelic-apm .github/workflows/backend-infra.yml infra/backend/README.md
git commit -m "Monitoring: New Relic and Datadog"
git push
```

Then Actions > Backend infrastructure > layer **`monitoring`**, `plan` first (expect 2-4 to add:
`terraform_data.checks`, plus the releases for the keys you set), then `apply` (~3-5 minutes).

The Java agent only goes into pods **when they start**, so restart the services once:

```bash
kubectl rollout restart deploy -n ecommerce
kubectl get pods -n ecommerce -w          # new pods take ~1-2 minutes, Ctrl+C when all 1/1
```

(Every later deploy restarts them anyway, so this is only needed after installing or switching.)

### Check it worked

```bash
kubectl get pods -n newrelic              # all Running (one infrastructure + one logging pod per node)
kubectl get pods -n datadog               # datadog-xxxxx per node (2/2 or 3/3) + datadog-cluster-agent
# Did the Java agent go in? Look for the extra init container:
kubectl get pod -n ecommerce -l app.kubernetes.io/name=order-service \
  -o jsonpath='{.items[0].spec.initContainers[*].name}'; echo
#   New Relic: nri-java--app      Datadog: datadog-lib-java-init (+ datadog-init-apm-inject)
kubectl logs -n ecommerce deploy/order-service | grep -i -m3 'newrelic\|datadog\|dd.trace'
```

Now use the site for a minute (browse, log in, add to cart, check out, ask the chatbot) so there is traffic.

**In New Relic** (data shows up in ~2-5 minutes):
- **Kubernetes** (All entities > Kubernetes clusters > `ecommerce`): nodes, pods, restarts, CPU/memory per pod
- **APM & Services**: `auth-service`, `order-service`, ... each with response time, throughput, errors,
  slowest endpoints (**Transactions**), slow SQL (**Databases**), and **Service map** to see order-service calling product-service
- **Logs**: every pod's output; filter `namespace_name:ecommerce`; click a log line with a trace ID to jump to its request

**In Datadog:**
- **Infrastructure > Kubernetes**: cluster `ecommerce`, pods, deployments
- **APM > Service Catalog / Traces**: the six services, flame graph per request, `env:demo`
- **Logs**: `kube_namespace:ecommerce`; logs carry `dd.trace_id`, so a trace links to its logs

Nice things to try for learning: stop the chatbot's model access or point a service at a wrong URL and
watch the error rate; build an alert ("order-service error rate > 5% for 5 min") in either tool.

### Step 9c: one switch for the tool (`MONITORING_TOOL`)

Before 9c, every tool with a key ran its metrics + logs, and `APM_TOOL` only picked the Java agent.
Now one variable picks the whole tool; the other one is uninstalled completely.

| `MONITORING_TOOL` | What runs in the cluster |
|---|---|
| `newrelic` | New Relic only: infrastructure, kube-state-metrics, events, logs, Java APM |
| `datadog` | Datadog only: Agent, Cluster Agent, logs, Java APM |
| `none` | neither (CloudWatch Logs from step 9b stays, it has its own switch) |
| unset | New Relic if `NEW_RELIC_LICENSE_KEY` exists, else Datadog |

(An old `APM_TOOL` variable still works as a fallback; once `MONITORING_TOOL` exists, delete `APM_TOOL`.)

**Switch tools:**

1. GitHub > Settings > Secrets and variables > Actions > **Variables** > set `MONITORING_TOOL`.
2. Actions > Backend infrastructure > layer `monitoring` > `plan` (shows one tool's releases
   destroyed and the other's added), then `apply` (~3-5 minutes).
3. `kubectl rollout restart deploy -n ecommerce`, so the pods drop the old Java agent and get the new one.
4. Check: `kubectl get pods -n newrelic` / `kubectl get pods -n datadog`: only the chosen namespace has pods
   (the other namespace may stay, empty).

Your alerts live in the tools themselves, so they keep their settings. But while a tool is switched
off it gets no data, so its "service down" alert will fire as "no data" / loss of signal. Mute or
disable it there while you use the other tool.

**Turn monitoring off:** `MONITORING_TOOL` = `none` + apply, or `monitoring` > `destroy` (which also removes
CloudWatch Logs). Then restart the pods so they start without an agent.

### If something goes wrong

- **A pod in `ecommerce` restarts with `OOMKilled`** (`kubectl get pods -n ecommerce` shows
  restarts; `kubectl describe pod` says OOMKilled): the Java agent adds ~100-200 MB and the pods are
  capped at 1 GiB. Raise `resources.limits.memory` in `k8s/ecommerce-backend/values.yaml` to `1280Mi`
  and push (the deploy workflow rolls it out).
- **No APM data, init container missing:** the pods were started before the agent existed. Restart them.
- **New Relic APM: init container there, still no data:** `kubectl logs -n newrelic deploy/newrelic-bundle-k8s-agents-operator`
  and `kubectl get secret -n ecommerce newrelic-key-secret` (the operator copies the license key there).
- **Datadog pods `CrashLoopBackOff` with "API key invalid":** wrong key or wrong `DATADOG_SITE`.
- **Pods `Pending` in newrelic/datadog:** Auto Mode is starting a node; give it 2-3 minutes.

### GitHub role permissions

Nothing to add: the GitHub role is already cluster admin, and this layer only installs Helm charts
into the cluster.

### Step 9b: pod logs in CloudWatch too

Same `monitoring` layer, new file `cloudwatch.tf`. It needs no key, so it's on by default
(`cloudwatch_logs = true`).

```
 pods ─ log files on each node ─▶ Fluent Bit (per node, namespace amazon-cloudwatch)
                                        │  role ecommerce-cloudwatch-agent (Pod Identity)
                                        ▼
        CloudWatch Logs  /aws/containerinsights/ecommerce/application   (kept 7 days)
                         /aws/containerinsights/ecommerce/dataplane
                         /aws/containerinsights/ecommerce/host
```

- **The add-on** `amazon-cloudwatch-observability` is AWS's own EKS add-on (works with Auto Mode).
  Container Insights metrics and Application Signals are switched **off**: only logs, which is the
  cheap part. Metrics already come from New Relic/Datadog.
- **The log groups** are made by Terraform with **7-day** retention (CloudWatch's default is "keep
  forever", which slowly adds up). `destroy` deletes them.
- **Cost:** $0.50 per GB sent in + $0.03 per GB per month stored, and the first 5 GB a month are free.
  Six quiet Spring Boot pods plus the agents write well under 1 GB in a few days, so expect **$0**.

**Run it:**

```bash
cd ~/Documents/Projects/ecommerce-website
unzip -o ~/Downloads/step-9b.zip
git add infra/backend/monitoring infra/backend/README.md .github/workflows/backend-deploy.yml
git commit -m "Pod logs to CloudWatch"
git push
```

Then Actions > Backend infrastructure > layer `monitoring`: `plan` (adds 3 log groups, 1 role,
1 policy attachment, 1 add-on), then `apply` (~2-4 minutes). No pod restart needed: Fluent Bit
reads the log files on the node.

**Check it:**

```bash
kubectl get pods -n amazon-cloudwatch          # fluent-bit-xxxxx per node, Running
aws logs tail /aws/containerinsights/ecommerce/application --since 10m --follow \
  --filter-pattern '"order-service"'           # Ctrl+C to stop
```

In the console: CloudWatch > **Logs Insights**, log group `/aws/containerinsights/ecommerce/application`:

```
fields @timestamp, kubernetes.pod_name, log
| filter kubernetes.namespace_name = "ecommerce" and kubernetes.pod_name like /order-service/
| sort @timestamp desc
| limit 50
```

(Swap the service name; `| filter log like /ERROR/` finds errors.)

**Turn it off:** set `cloudwatch_logs = false` (e.g. `-var cloudwatch_logs=false` locally, or change the
default in `variables.tf` and push) and apply, or destroy the whole `monitoring` layer.

**Permissions:** nothing to add. The GitHub role may already create `ecommerce-*` roles and attach
AWS-managed policies (`CloudWatchAgentServerPolicy`).


---

## Teardown (after your 2-3 days)

Destroy layers in **reverse order**, network last. A layer can't be removed while
something from a later layer still sits in it (e.g. AWS refuses to delete a subnet that
still has a load balancer or a database in it).

```
frontend -> monitoring -> services (all six + payment) -> eks -> events -> platform -> data -> network
```

For each layer, either Actions > Backend infrastructure > layer, action `destroy`, confirm
= the layer name; or on your laptop:

```bash
cd infra/backend/<layer>
terraform destroy
```

That means `frontend`, then `monitoring`, then `services`, then `eks`, then `events`, then `platform`, then `data`, then `network`.
Destroy `services` before `eks`: it uninstalls the Helm release while the cluster can still clean up
the target groups. Destroying `eks` takes ~10-15 minutes; Auto Mode's nodes are terminated with it.
Destroying `frontend` takes ~5-10 minutes (CloudFront must switch the distribution off at every edge
before deleting it) and empties the bucket for you. Destroying `platform` also
deletes the ECR repo with its images and the two secrets immediately (no 7-day waiting period). Destroying
`data` takes about 5 minutes and deletes the database **with all its data** (no final
snapshot) and its secret. Afterwards,
check nothing billable is left:

```bash
aws ec2 describe-nat-gateways --filter Name=tag:Project,Values=ecommerce Name=state,Values=available,pending --query 'NatGateways[].NatGatewayId'
aws ec2 describe-addresses --filters Name=tag:Project,Values=ecommerce --query 'Addresses[].PublicIp'
aws rds describe-db-instances --query 'DBInstances[].DBInstanceIdentifier'
aws dynamodb list-tables --query 'TableNames'
aws elbv2 describe-load-balancers --query 'LoadBalancers[].LoadBalancerName'
aws ecr describe-repositories --query 'repositories[].repositoryName'
aws ecs list-services --cluster ecommerce 2>/dev/null
aws sns list-topics --query 'Topics[].TopicArn' | grep ecommerce
aws sqs list-queues --queue-name-prefix ecommerce
aws cloudfront list-distributions --query 'DistributionList.Items[].DomainName'
aws eks list-clusters --query clusters
aws ec2 describe-instances --filters Name=tag:eks:eks-cluster-name,Values=ecommerce Name=instance-state-name,Values=running,pending --query 'Reservations[].Instances[].InstanceId'
aws s3 ls | grep ecommerce          # only the tfstate bucket should be left
```

Destroying `events` also removes the SES sender identity; nothing is left to pay for.

**Lambda in a VPC:** after `services` is destroyed, AWS needs up to ~20 minutes to release the
payment Lambda's network interfaces. If destroying `platform` fails with *"DependencyViolation"*
on the `ecommerce-ecs-tasks` security group (or `network` on a subnet), wait 20 minutes and
run it again.

Then delete the one thing Terraform doesn't own, the image-tag parameter (free, but tidy):

```bash
aws ssm delete-parameter --name /ecommerce/backend/image-tag
```

(The `/ecommerce/frontend/*` parameters belong to the `frontend` layer and go with it.)

All should print `[]` (or no ecommerce entries).

Not removed by teardown, on purpose: the state bucket and GitHub role from
`infra/bootstrap` (they cost almost nothing). Delete those last, by hand, if you're done for good:
`cd infra/bootstrap && terraform destroy` (the state bucket must be emptied first:
`aws s3 rm s3://ecommerce-tfstate-<account> --recursive`, including old versions if versioning is on).

> **Aside: regional NAT gateways.** Since Nov 2025 AWS also offers a single "regional" NAT
> gateway that spans AZs by itself. It's new, so we use the classic one-per-AZ setup that
> you'll find in most companies' code today.
