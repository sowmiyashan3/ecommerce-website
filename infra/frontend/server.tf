# ---------------------------------------------------------------------------
# The EC2 server itself.
# ---------------------------------------------------------------------------

# Always use the newest Amazon Linux 2023 image. AWS publishes its id in a
# public SSM parameter, so we don't hard-code an AMI id that goes stale.
data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

# --- The server's own identity (IAM role) ----------------------------------
# Like GitHub's role in Step 1, but this one is used BY the EC2 server.
# "AmazonSSMManagedInstanceCore" lets AWS Systems Manager talk to the server:
# that gives you Session Manager (a browser shell) and, in Step 4, lets
# GitHub Actions tell the server "download the new build".

data "aws_iam_policy_document" "ec2_trust" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "web" {
  name               = "${var.project}-web-server"
  assume_role_policy = data.aws_iam_policy_document.ec2_trust.json
}

resource "aws_iam_role_policy_attachment" "ssm" {
  role       = aws_iam_role.web.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# An "instance profile" is just the wrapper EC2 needs to wear a role.
resource "aws_iam_instance_profile" "web" {
  name = "${var.project}-web-server"
  role = aws_iam_role.web.name
}

# --- The instance ----------------------------------------------------------

resource "aws_instance" "web" {
  ami                    = data.aws_ssm_parameter.al2023.value
  instance_type          = var.instance_type
  subnet_id              = aws_subnet.public.id
  vpc_security_group_ids = [aws_security_group.web.id]
  iam_instance_profile   = aws_iam_instance_profile.web.name

  # A script that runs once, on first boot: installs and configures nginx.
  user_data = file("${path.module}/user_data.sh")
  # If you edit user_data.sh, Terraform replaces the server so the new script runs.
  user_data_replace_on_change = true

  root_block_device {
    volume_type = "gp3"
    volume_size = 8 # GB, the minimum for this image
    encrypted   = true
  }

  # Require IMDSv2 for the metadata service (blocks a common credential-theft trick).
  metadata_options {
    http_tokens = "required"
  }

  tags = { Name = "${var.project}-web" }

  lifecycle {
    # A new Amazon Linux image comes out every few weeks. Without this line,
    # each one would make Terraform want to rebuild your server.
    ignore_changes = [ami]
  }
}

# An Elastic IP is a public address that stays the same even if the server is
# stopped, started or replaced. Without it, the IP changes on every stop/start.
resource "aws_eip" "web" {
  instance = aws_instance.web.id
  domain   = "vpc"
  tags     = { Name = "${var.project}-web" }

  depends_on = [aws_internet_gateway.main]
}
