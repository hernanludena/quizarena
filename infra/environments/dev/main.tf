provider "aws" {
  region = var.aws_region
  default_tags {
    tags = {
      Project     = "quizarena"
      Environment = "lab"
      ManagedBy   = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}

module "database" {
  source = "../../modules/database"
  name   = "quizarena-lab"
}

module "identity" {
  source        = "../../modules/identity"
  name          = "quizarena-lab"
  domain_prefix = "quizarena-${data.aws_caller_identity.current.account_id}-${var.aws_region}"
  web_origin    = var.web_origin
  region        = var.aws_region
}

module "backend" {
  source           = "../../modules/backend"
  name             = "quizarena-lab"
  lambda_zip_path  = var.lambda_zip_path
  attempts_name    = module.database.attempts_name
  leaderboard_name = module.database.leaderboard_name
  attempts_arn     = module.database.attempts_arn
  leaderboard_arn  = module.database.leaderboard_arn
  issuer           = module.identity.issuer
  client_id        = module.identity.client_id
  catalog_name     = module.database.catalog_name
  catalog_arn      = module.database.catalog_arn
}

module "frontend" {
  source      = "../../modules/frontend"
  name        = "quizarena-lab"
  bucket_name = "quizarena-lab-web-${data.aws_caller_identity.current.account_id}-${var.aws_region}"
  api_domain  = module.backend.api_domain
}

resource "aws_s3_object" "auth_config" {
  bucket        = module.frontend.bucket_name
  key           = "auth-config.json"
  content_type  = "application/json"
  cache_control = "no-store"
  content = jsonencode({
    issuer   = module.identity.issuer
    clientId = module.identity.client_id
    loginUrl = module.identity.login_url
  })

  lifecycle {
    precondition {
      condition     = var.web_origin == module.frontend.web_url
      error_message = "web_origin must match the existing CloudFront URL."
    }
  }
}

resource "aws_budgets_budget" "lab" {
  name         = "quizarena-lab-account-watch"
  budget_type  = "COST"
  limit_amount = "5"
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  dynamic "notification" {
    for_each = toset([1, 3, 5])
    content {
      comparison_operator        = "GREATER_THAN"
      threshold                  = notification.value
      threshold_type             = "ABSOLUTE_VALUE"
      notification_type          = "ACTUAL"
      subscriber_email_addresses = [var.budget_email]
    }
  }
}
