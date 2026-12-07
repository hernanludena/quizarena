variable "aws_region" {
  type    = string
  default = "us-east-2"
}

variable "lambda_zip_path" {
  description = "Absolute path to the Lambda ZIP built in CI."
  type        = string
}

variable "budget_email" {
  description = "Recipient for account-wide cost alerts."
  type        = string
  sensitive   = true
  validation {
    condition     = can(regex("^[^@ ]+@[^@ ]+[.][^@ ]+$", var.budget_email))
    error_message = "Provide a valid email address."
  }
}
