variable "github_oidc_provider_arn" {
  description = "Existing AWS IAM GitHub Actions OIDC provider ARN; null disables optional publishing role."
  type        = string
  default     = null
}

resource "aws_iam_role" "github_frontend" {
  count = var.github_oidc_provider_arn == null ? 0 : 1
  name  = "quizarena-lab-github-frontend"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Federated = var.github_oidc_provider_arn }
      Action    = "sts:AssumeRoleWithWebIdentity"
      Condition = {
        StringEquals = {
          "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"
          "token.actions.githubusercontent.com:sub" = "repo:hernanludena/quizarena:environment:aws-lab"
        }
      }
    }]
  })
}

resource "aws_iam_role_policy" "github_frontend" {
  count = var.github_oidc_provider_arn == null ? 0 : 1
  name  = "publish-only"
  role  = aws_iam_role.github_frontend[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["s3:ListBucket", "s3:GetBucketLocation"]
        Resource = ["arn:aws:s3:::${module.frontend.bucket_name}"]
      },
      {
        Effect   = "Allow"
        Action   = ["s3:PutObject", "s3:GetObject"]
        Resource = ["arn:aws:s3:::${module.frontend.bucket_name}/assets/*", "arn:aws:s3:::${module.frontend.bucket_name}/index.html"]
      },
      {
        Effect   = "Allow"
        Action   = ["cloudfront:CreateInvalidation"]
        Resource = ["arn:aws:cloudfront::${data.aws_caller_identity.current.account_id}:distribution/${module.frontend.distribution_id}"]
      }
    ]
  })
}

output "github_frontend_role_arn" {
  value = try(aws_iam_role.github_frontend[0].arn, null)
}
