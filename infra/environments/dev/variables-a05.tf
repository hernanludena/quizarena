variable "web_origin" {
  description = "Existing A03 CloudFront URL without trailing slash."
  type        = string
  default     = "https://d3e1v6ntqsv69p.cloudfront.net"
  validation {
    condition     = can(regex("^https://[a-z0-9]+[.]cloudfront[.]net$", var.web_origin))
    error_message = "Use the HTTPS CloudFront origin without a trailing slash."
  }
}
