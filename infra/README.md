# infra

Terraform for everything on AWS (region `us-east-1`).

| Folder | Purpose |
|---|---|
| `bootstrap/` | made once from a laptop, state kept locally: the Terraform state bucket `ecommerce-tfstate-<account>` and the GitHub Actions role `ecommerce-github-actions` (OIDC, `main` branch only) |
| `backend/` | the whole site, one layer per folder, run by the *Backend infrastructure* workflow. See [backend/README.md](backend/README.md) |

`.gitignore` keeps state files and `.terraform/` folders out of git.
