resource "aws_dynamodb_table" "catalog" {
  name         = "${var.name}-catalog"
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
}

resource "aws_dynamodb_table_item" "demo" {
  table_name = aws_dynamodb_table.catalog.name
  hash_key   = aws_dynamodb_table.catalog.hash_key
  range_key  = aws_dynamodb_table.catalog.range_key
  item = jsonencode({
    pk      = { S = "CATALOG" }
    sk      = { S = "aws-basics" }
    title   = { S = "AWS Serverless Fundamentals" }
    version = { S = "v1" }
    questions = { L = [
      { M = { id = { S = "q1" }, text = { S = "¿Qué servicio ejecuta código bajo demanda?" }, options = { L = [{ S = "S3" }, { S = "Lambda" }, { S = "Route 53" }] }, correct = { N = "1" } } },
      { M = { id = { S = "q2" }, text = { S = "¿Qué servicio entrega contenido desde una CDN?" }, options = { L = [{ S = "CloudFront" }, { S = "DynamoDB" }, { S = "IAM" }] }, correct = { N = "0" } } },
      { M = { id = { S = "q3" }, text = { S = "¿Qué base de datos NoSQL administrada usaremos?" }, options = { L = [{ S = "RDS" }, { S = "EKS" }, { S = "DynamoDB" }] }, correct = { N = "2" } } }
    ] }
  })
}

output "catalog_name" {
  value = aws_dynamodb_table.catalog.name
}

output "catalog_arn" {
  value = aws_dynamodb_table.catalog.arn
}
