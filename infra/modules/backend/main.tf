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

variable "lambda_zip_path" {
  type = string
}

variable "attempts_name" {
  type = string
}

variable "leaderboard_name" {
  type = string
}

variable "attempts_arn" {
  type = string
}

variable "leaderboard_arn" {
  type = string
}

variable "issuer" {
  type = string
}

variable "client_id" {
  type = string
}

variable "catalog_name" {
  type = string
}

variable "catalog_arn" {
  type = string
}

resource "aws_iam_role_policy" "database" {
  name = "quizarena-data"
  role = aws_iam_role.lambda.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem"]
        Resource = [var.attempts_arn, var.leaderboard_arn]
      },
      {
        Effect   = "Allow"
        Action   = ["dynamodb:GetItem"]
        Resource = [var.catalog_arn]
      },
      {
        Effect   = "Allow"
        Action   = ["dynamodb:Query"]
        Resource = [var.attempts_arn, var.catalog_arn, "${var.leaderboard_arn}/index/ranking"]
      }
    ]
  })
}

resource "aws_cloudwatch_log_group" "lambda" {
  name              = "/aws/lambda/${var.name}"
  retention_in_days = 7
}

resource "aws_iam_role" "lambda" {
  name = "${var.name}-lambda"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy" "logs" {
  name = "write-own-logs"
  role = aws_iam_role.lambda.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = ["logs:CreateLogStream", "logs:PutLogEvents"]
      Resource = "${aws_cloudwatch_log_group.lambda.arn}:*"
    }]
  })
}

resource "aws_lambda_function" "api" {
  function_name    = var.name
  role             = aws_iam_role.lambda.arn
  filename         = var.lambda_zip_path
  source_code_hash = filebase64sha256(var.lambda_zip_path)
  runtime          = "java21"
  handler          = "com.quizarena.lambda.StreamLambdaHandler"
  architectures    = ["x86_64"]
  memory_size      = 2048
  timeout          = 28
  environment {
    variables = {
      QUIZ_ATTEMPTS_TABLE    = var.attempts_name
      QUIZ_LEADERBOARD_TABLE = var.leaderboard_name
      QUIZ_CATALOG_TABLE     = var.catalog_name
      QUIZ_ISSUER            = var.issuer
      QUIZ_CLIENT_ID         = var.client_id
    }
  }
  depends_on = [aws_iam_role_policy.logs, aws_iam_role_policy.database]
}

resource "aws_apigatewayv2_api" "api" {
  name          = var.name
  protocol_type = "HTTP"
}

resource "aws_apigatewayv2_integration" "lambda" {
  api_id                 = aws_apigatewayv2_api.api.id
  integration_type       = "AWS_PROXY"
  integration_uri        = aws_lambda_function.api.invoke_arn
  integration_method     = "POST"
  payload_format_version = "2.0"
  timeout_milliseconds   = 29000
}

resource "aws_apigatewayv2_authorizer" "cognito" {
  api_id           = aws_apigatewayv2_api.api.id
  name             = "cognito-jwt"
  authorizer_type  = "JWT"
  identity_sources = ["$request.header.Authorization"]

  jwt_configuration {
    audience = [var.client_id]
    issuer   = var.issuer
  }
}

resource "aws_apigatewayv2_route" "routes" {
  for_each = toset([
    "GET /api/health",
    "GET /api/sets",
    "GET /api/sets/{id}",
    "GET /api/mi",
    "GET /api/attempts",
    "POST /api/attempts",
    "GET /api/attempts/{id}",
    "POST /api/attempts/{id}/submit",
    "GET /api/leaderboard",
    "POST /api/sets/{id}/score"
  ])
  api_id               = aws_apigatewayv2_api.api.id
  route_key            = each.value
  target               = "integrations/${aws_apigatewayv2_integration.lambda.id}"
  authorization_type   = each.value == "GET /api/health" ? "NONE" : "JWT"
  authorizer_id        = each.value == "GET /api/health" ? null : aws_apigatewayv2_authorizer.cognito.id
  authorization_scopes = each.value == "GET /api/health" ? null : ["quizarena/play"]
}

resource "aws_cloudwatch_log_group" "api" {
  name              = "/aws/apigateway/${var.name}"
  retention_in_days = 7
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.api.id
  name        = "$default"
  auto_deploy = true

  default_route_settings {
    throttling_burst_limit = 5
    throttling_rate_limit  = 2
  }

  access_log_settings {
    destination_arn = aws_cloudwatch_log_group.api.arn
    format = jsonencode({
      requestId      = "$context.requestId"
      routeKey       = "$context.routeKey"
      status         = "$context.status"
      responseLength = "$context.responseLength"
      latency        = "$context.responseLatency"
    })
  }
}

resource "aws_lambda_permission" "api" {
  statement_id  = "AllowQuizArenaHttpApi"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.api.function_name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.api.execution_arn}/$default/*/api/*"
}

output "api_domain" {
  value = trimprefix(aws_apigatewayv2_api.api.api_endpoint, "https://")
}

output "api_url" {
  value = aws_apigatewayv2_api.api.api_endpoint
}

output "lambda_name" {
  value = aws_lambda_function.api.function_name
}
