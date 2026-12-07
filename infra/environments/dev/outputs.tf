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
