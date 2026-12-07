output "web_url" {
  value = module.frontend.web_url
}

output "frontend_bucket" {
  value = module.frontend.bucket_name
}

output "distribution_id" {
  value = module.frontend.distribution_id
}

output "api_url" {
  value = module.backend.api_url
}

output "lambda_name" {
  value = module.backend.lambda_name
}

output "cognito_pool_id" {
  value = module.identity.pool_id
}

output "cognito_client_id" {
  value = module.identity.client_id
}

output "cognito_login_url" {
  value = module.identity.login_url
}
