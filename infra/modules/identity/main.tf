terraform {
  required_providers {
    aws = {
      source = "hashicorp/aws"
    }
  }
}

variable "name" {
  type = string
}

variable "domain_prefix" {
  type = string
}

variable "web_origin" {
  type = string
}

variable "region" {
  type = string
}

resource "aws_cognito_user_pool" "users" {
  name                     = var.name
  username_attributes      = ["email"]
  auto_verified_attributes = ["email"]
  user_pool_tier           = "LITE"
  mfa_configuration        = "OFF"

  admin_create_user_config {
    allow_admin_create_user_only = true
  }

  password_policy {
    minimum_length    = 12
    require_lowercase = true
    require_uppercase = true
    require_numbers   = true
    require_symbols   = true
  }

  account_recovery_setting {
    recovery_mechanism {
      name     = "verified_email"
      priority = 1
    }
  }
}

resource "aws_cognito_resource_server" "api" {
  identifier   = "quizarena"
  name         = "Quiz Arena API"
  user_pool_id = aws_cognito_user_pool.users.id

  scope {
    scope_name        = "play"
    scope_description = "Play quizzes and read own history"
  }
}

resource "aws_cognito_user_pool_client" "web" {
  name                                 = "quizarena-web"
  user_pool_id                         = aws_cognito_user_pool.users.id
  generate_secret                      = false
  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_flows                  = ["code"]
  allowed_oauth_scopes                 = ["openid", "quizarena/play"]
  supported_identity_providers         = ["COGNITO"]
  callback_urls                        = ["${var.web_origin}/"]
  logout_urls                          = ["${var.web_origin}/"]
  prevent_user_existence_errors        = "ENABLED"
  enable_token_revocation              = true
  access_token_validity                = 15
  id_token_validity                    = 15
  refresh_token_validity               = 1

  token_validity_units {
    access_token  = "minutes"
    id_token      = "minutes"
    refresh_token = "days"
  }

  depends_on = [aws_cognito_resource_server.api]
}

resource "aws_cognito_user_pool_domain" "login" {
  domain                = var.domain_prefix
  user_pool_id          = aws_cognito_user_pool.users.id
  managed_login_version = 1
}

output "issuer" {
  value = "https://${aws_cognito_user_pool.users.endpoint}"
}

output "client_id" {
  value = aws_cognito_user_pool_client.web.id
}

output "pool_id" {
  value = aws_cognito_user_pool.users.id
}

output "login_url" {
  value = "https://${aws_cognito_user_pool_domain.login.domain}.auth.${var.region}.amazoncognito.com"
}
