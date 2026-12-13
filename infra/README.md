# Deploying the React frontend to AWS (EC2)

We build this in 4 steps. Each step is a folder or a workflow, and you run it
before moving to the next one.

```
 You (laptop) ──terraform apply──▶ infra/bootstrap   (once, by hand)
                                     ├─ S3 bucket for Terraform state
                                     └─ IAM role GitHub Actions can assume (OIDC)

 git push ─▶ GitHub Actions ─▶ infra/frontend     (Step 2 + 3)
                                     ├─ VPC, subnet, security group
                                     └─ EC2 server running nginx

 git push ─▶ GitHub Actions ─▶ npm run build ─▶ copy build/ to the EC2  (Step 4)
```

> **Why EC2?** For a pure static React site, the usual AWS answer is S3 + CloudFront
> (no server to patch, cheaper, global CDN). We use EC2 here because you want to
> learn servers, networking and nginx, and the same EC2 skills carry over to the
> backend later. Switching to S3 + CloudFront later is a small change.

---

## Step 0: one-time setup on your laptop

1. **Install tools:** [Terraform](https://developer.hashicorp.com/terraform/install) (1.10 or newer)
   and the [AWS CLI v2](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html).
2. **AWS credentials.** You already have an IAM user set up with `aws configure` (the
   `default` profile), so Terraform will use that automatically. Two habits worth having:
   turn on MFA for that IAM user, and never put its access key in the repo or in GitHub.
   (GitHub Actions won't need it at all; that's what the OIDC role in Step 1 is for.)
3. **Check it works:** `aws sts get-caller-identity` should print your 12-digit account id.

## Step 1: bootstrap (`infra/bootstrap`)

**What it creates and why**

| Thing | Why |
|-------|-----|
| S3 bucket `ecommerce-tfstate-<account id>` | Stores Terraform *state* (Terraform's memory of what it created) so you and GitHub Actions share it. Versioned, encrypted, private. Terraform 1.10+ locks it with a small lock file in the bucket, so two applies can't run at once (no DynamoDB table needed anymore). |
| GitHub OIDC provider | Tells AWS to trust login tokens signed by GitHub. |
| IAM role `ecommerce-github-actions` | What your workflows log in as. Only `main` of `sowmiyashan3/ecommerce-website` may use it. No access keys stored in GitHub. |

**Chicken and egg:** this folder creates the state bucket, so its *own* state can't be
in that bucket. It stays in `infra/bootstrap/terraform.tfstate` on your laptop. Keep that
file safe (it's gitignored). You rarely touch this folder again.

**Run it**

```bash
cd infra/bootstrap
terraform init        # downloads the AWS provider, creates .terraform.lock.hcl
terraform plan        # dry run: read what it WILL create (should be ~9 resources)
terraform apply       # type "yes"
```

If `apply` fails with *"Provider with url https://token.actions.githubusercontent.com already exists"*,
your account already has one. Run `terraform apply -var create_github_oidc_provider=false`.

**Afterwards**

- Note the 3 outputs (`terraform output` shows them again).
- In GitHub: repo **Settings > Secrets and variables > Actions**, add these as **Secrets**:
  - `AWS_ROLE_ARN` = the `github_actions_role_arn` output
  - `TF_STATE_BUCKET` = the `state_bucket` output
  - `AWS_REGION` = `us-east-1` (a secret or a variable both work; the workflows read either)

  Strictly speaking none of these is a password (the role is protected by its trust policy),
  but keeping them as secrets also hides your account id from the public workflow logs.
- Commit `infra/bootstrap/*.tf`, `infra/.gitignore` and `infra/bootstrap/.terraform.lock.hcl`.
  Don't commit `terraform.tfstate` (the .gitignore already blocks it).

**Region:** everything uses `us-east-1` (N. Virginia), AWS's cheapest and biggest region.
To use another one, change the `region` default in `variables.tf` before your first apply.

**No domain? No problem.** You'll open the site at the EC2's public address over plain HTTP
(e.g. `http://54.12.34.56`). HTTPS needs a domain for the certificate, so it waits until you
have one. For `REACT_APP_API_URL`, leave the GitHub variable unset for now: the app then calls
`/api/...` on the same address it was loaded from, and later we'll have nginx forward `/api/`
to the backend. Until the backend is deployed, pages load but product data won't.

**Cost:** close to zero. An S3 bucket with a few KB in it, and IAM is free.

## Step 2: the server (`infra/frontend`)

**What it creates and why**

```
Internet ─▶ Internet Gateway ─▶ VPC 10.0.0.0/16
                                  └─ public subnet 10.0.1.0/24
                                       └─ EC2 (t3.micro, Amazon Linux 2023, nginx)
                                            ├─ security group: port 80 in, nothing else
                                            ├─ Elastic IP: an address that never changes
                                            └─ IAM role: lets Systems Manager reach it
```

| File | What's in it |
|------|--------------|
| `versions.tf` | The **S3 backend**: this stack's state goes into the bucket from Step 1. |
| `network.tf` | The VPC (your private network), a subnet, an internet gateway (the door), and a route table (the signpost that sends internet traffic through the door). |
| `security_group.tf` | The firewall. Only HTTP (80) comes in. **No SSH**: you get a shell through Session Manager instead, so there's no open port and no key file. |
| `server.tf` | The EC2 instance, its IAM role, and the Elastic IP. |
| `user_data.sh` | A script that runs on first boot: installs nginx and writes its config. The config serves React's `build/` folder, sends unknown paths like `/products/12` to `index.html` (so React Router works on refresh), and sets caching headers. |
| `outputs.tf` | Prints the website URL and the instance id. |

**Run it** (from your laptop this time. Step 3 makes GitHub do it for you.)

```bash
cd infra/frontend
terraform init -backend-config="bucket=<state_bucket output from Step 1>"
terraform plan      # expect about 13 to add
terraform apply
```

Then wait **2 to 3 minutes** (the server is booting and installing nginx) and open the
`website_url` output. You should see "The server is up 🎉".

**If the page doesn't load**
- Make sure it's `http://`, not `https://` (some browsers switch on their own).
- Open a shell on the server: EC2 console > select `ecommerce-web` > **Connect** >
  **Session Manager** > Connect. Then run
  `sudo tail -50 /var/log/cloud-init-output.log` and `sudo systemctl status nginx`.

**Cost**
- t3.micro: about $7.50/month (free for the first 12 months on older accounts, or
  covered by the free-tier credits on accounts made after July 2025).
- Public IPv4 address: about $3.60/month (AWS charges for every public IPv4).
- 8 GB disk: about $0.65/month.
- To stop paying: `terraform destroy` in `infra/frontend`. It deletes the server and the
  network, and leaves the bootstrap bucket alone.

**Commit:** `infra/frontend/*.tf`, `user_data.sh` and `.terraform.lock.hcl`.

## Step 3: GitHub runs Terraform for you (`.github/workflows/infra.yml`)

Until now *you* ran `terraform apply`. From now on, you change a `.tf` file, push to
`main`, and GitHub Actions runs it. Everyone (and every future you) can see what was
applied and when, in the **Actions** tab.

**What happens on each push that touches `infra/frontend/`**

1. **Check out** the code onto a fresh Linux machine GitHub lends you.
2. **Log in to AWS** with OIDC: no keys, just the role from Step 1 (`secrets.AWS_ROLE_ARN`).
3. **Install Terraform**, then `init` with your state bucket (`secrets.TF_STATE_BUCKET`).
   Because state lives in S3, GitHub sees exactly what you created from your laptop in
   Step 2. It won't create a second server.
4. **fmt** and **validate**: cheap checks that fail fast on typos.
5. **plan -out=tfplan**, then **apply tfplan**: apply runs the saved plan, nothing more.
6. Writes the website URL on the run's summary page.

`concurrency` makes a second push wait for the first, and the S3 lock file is a second
safety net if you happen to run Terraform on your laptop at the same moment.

**Try it**

1. Copy `.github/workflows/infra.yml` into your repo and push it. Pushing the workflow
   file itself triggers a run. It should end with **"No changes"**, which proves GitHub
   reads the same state as your laptop.
2. Now make a real change. In `infra/frontend/versions.tf`, add a tag under `default_tags`:
   ```hcl
   Owner = "sowmiya"
   ```
   Push it, open the run, and read the plan: it should say "0 to add, N to change,
   0 to destroy". Tags change in place, so nothing is rebuilt.

**If the login step fails** with "Not authorized to perform sts:AssumeRoleWithWebIdentity",
check that the run is on `main` (the role trusts only main) and that `AWS_ROLE_ARN` is
exactly the `github_actions_role_arn` output.

**Habit to build:** before pushing a `.tf` change, run `terraform plan` locally so you're
not surprised by what GitHub applies. (Teams usually run plan on a pull request and
apply after merge. You push straight to main, so the local plan is your review.)

## Step 4: build and deploy the React app (`.github/workflows/frontend-deploy.yml`)

**The idea**

```
push to main ─▶ GitHub: npm ci ─▶ npm test ─▶ npm run build ─▶ site.tar.gz
                                                                  │ upload
                                                                  ▼
                                              S3 "artifacts" bucket (private)
                                                                  │ download
GitHub ─▶ Systems Manager: "run this script" ─▶ EC2 ─────────────┘
                                                 └─ unpack to a new folder, swap it in
```

GitHub can't copy files onto the server directly, because we never opened SSH. So it
leaves the build in a private S3 bucket (think parcel locker), then uses **Systems
Manager** (the same thing behind Session Manager) to tell the server: "fetch it and
install it". No open ports, no keys.

**What changed**

| File | Change |
|------|--------|
| `infra/frontend/artifacts.tf` (new) | The artifacts bucket (private, old builds deleted after 30 days), and permission for the server to *read* from it. |
| `infra/frontend/outputs.tf` | Adds `artifacts_bucket`. |
| `.github/workflows/frontend-deploy.yml` (new) | Build, test, upload, install, then `curl` the site to check it answers. The workflow finds the bucket and server by name, so no new secrets are needed. |
| `.github/workflows/backend-ci.yml` (new, optional) | Runs the backend tests (`mvn verify`), which used to be part of the Azure workflow. Nothing is deployed. |

**Order matters:** the bucket must exist before the first deploy. That's why the push
is split into two commits (infra first, then the workflows).

**Rolling back:** the previous version stays on the server in `/var/www/ecommerce.old`.
The cleaner way: in the Actions tab, re-run the deploy of an older commit.

## Later: order events (`infra/events`)

SNS topic + SQS queues + a Lambda that emails order confirmations. Only useful once the
backend runs on AWS, and not applied by any workflow. See [events/README.md](events/README.md).
