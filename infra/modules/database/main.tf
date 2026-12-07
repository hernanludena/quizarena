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

resource "aws_dynamodb_table" "attempts" {
  name         = "${var.name}-attempts"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "pk"
  range_key    = "sk"

  attribute {
    name = "pk"
    type = "S"
  }

  attribute {
    name = "sk"
    type = "S"
  }

  ttl {
    attribute_name = "ttl"
    enabled        = true
  }
}

resource "aws_dynamodb_table" "leaderboard" {
  name         = "${var.name}-leaderboard"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "setId"
  range_key    = "guestId"

  attribute {
    name = "setId"
    type = "S"
  }

  attribute {
    name = "guestId"
    type = "S"
  }

  attribute {
    name = "rankKey"
    type = "S"
  }

  global_secondary_index {
    name            = "ranking"
    hash_key        = "setId"
    range_key       = "rankKey"
    projection_type = "ALL"
  }
}

output "attempts_name" {
  value = aws_dynamodb_table.attempts.name
}

output "leaderboard_name" {
  value = aws_dynamodb_table.leaderboard.name
}

output "attempts_arn" {
  value = aws_dynamodb_table.attempts.arn
}

output "leaderboard_arn" {
  value = aws_dynamodb_table.leaderboard.arn
}
