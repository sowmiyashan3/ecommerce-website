# ---------------------------------------------------------------------------
# 2. Let GitHub Actions log in to AWS without any stored password.
#
# Old way: create an IAM user, copy its access key into a GitHub secret.
# The key never expires, so if it leaks, anyone can use your account.
#
# New way (OIDC): on every run, GitHub hands the workflow a short-lived signed
# token that says "I am repo X, branch Y". AWS checks the signature, checks the
# repo/branch against the trust policy below, and gives back credentials that
# expire after an hour. Nothing secret is stored in GitHub at all.
# ---------------------------------------------------------------------------

# Tells AWS to trust tokens signed by GitHub. One per AWS account.
resource "aws_iam_openid_connect_provider" "github" {
  count          = var.create_github_oidc_provider ? 1 : 0
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

# If the provider already existed, look it up instead of creating it.
data "aws_iam_openid_connect_provider" "github" {
  count = var.create_github_oidc_provider ? 0 : 1
  url   = "https://token.actions.githubusercontent.com"
}

locals {
  oidc_provider_arn = var.create_github_oidc_provider ? aws_iam_openid_connect_provider.github[0].arn : data.aws_iam_openid_connect_provider.github[0].arn
}

# The trust policy: WHO may use the role. Only workflows running on the main
# branch of your repo. A fork, another repo, or another branch gets "denied".
data "aws_iam_policy_document" "github_trust" {
  statement {
    actions = ["sts:AssumeRoleWithWebIdentity"]

    principals {
      type        = "Federated"
      identifiers = [local.oidc_provider_arn]
    }

    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }

    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:sub"
      values   = ["repo:${var.github_repo}:ref:refs/heads/main"]
    }
  }
}

resource "aws_iam_role" "github_actions" {
  name               = "${var.project}-github-actions"
  assume_role_policy = data.aws_iam_policy_document.github_trust.json
}

# WHAT the role may do. PowerUserAccess = everything except IAM (users, roles).
# Terraform needs to create EC2, VPC, S3 and SSM things, so this covers it.
resource "aws_iam_role_policy_attachment" "power_user" {
  role       = aws_iam_role.github_actions.name
  policy_arn = "arn:aws:iam::aws:policy/PowerUserAccess"
}

# The one IAM thing Terraform does need: create the EC2 server's own role.
# Limited to roles and instance profiles whose name starts with "ecommerce-",
# so the workflow can't make itself an admin.
data "aws_iam_policy_document" "limited_iam" {
  statement {
    actions = [
      "iam:CreateRole", "iam:DeleteRole", "iam:GetRole", "iam:UpdateRole",
      "iam:TagRole", "iam:UntagRole", "iam:ListRolePolicies", "iam:ListAttachedRolePolicies",
      "iam:PutRolePolicy", "iam:GetRolePolicy", "iam:DeleteRolePolicy",
      "iam:AttachRolePolicy", "iam:DetachRolePolicy", "iam:PassRole",
      "iam:ListInstanceProfilesForRole",
      "iam:CreateInstanceProfile", "iam:DeleteInstanceProfile", "iam:GetInstanceProfile",
      "iam:TagInstanceProfile", "iam:AddRoleToInstanceProfile", "iam:RemoveRoleFromInstanceProfile",
    ]
    resources = [
      "arn:aws:iam::${data.aws_caller_identity.current.account_id}:role/${var.project}-*",
      "arn:aws:iam::${data.aws_caller_identity.current.account_id}:instance-profile/${var.project}-*",
    ]
  }

  # Never let it touch its own role, even though the name matches the prefix.
  statement {
    effect    = "Deny"
    actions   = ["iam:*"]
    resources = [aws_iam_role.github_actions.arn]
  }
}

resource "aws_iam_role_policy" "limited_iam" {
  name   = "manage-${var.project}-roles"
  role   = aws_iam_role.github_actions.id
  policy = data.aws_iam_policy_document.limited_iam.json
}
