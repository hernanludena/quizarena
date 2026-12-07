# Estimación AWS — Quiz Arena

2026-12-07. Estimación orientativa inicial, no recalculada ni validada contra una factura para la Región asignada `us-east-2`. Supuestos: 1 ambiente, 10.000 API requests/mes, Lambda x86 Java 2 GB, 500 ms facturables por request, 5 RRU y 5 WRU DynamoDB por request, tráfico bajo CDN, logs < 5 GB, almacenamiento bajo. No créditos promocionales; cuotas recurrentes compartidas disponibles. USD, sin impuestos. El stack A03 desplegado no incluye DynamoDB ni Cognito.

| Servicio | USD/mes orientativo |
|---|---:|
| S3 frontend | 0.03 |
| S3 Terraform state | 0.02 |
| CloudFront | 0.00 |
| Lambda | 0.00 |
| API Gateway HTTP | 0.01 |
| DynamoDB on-demand | 0.04 |
| Cognito | 0.00 |
| CloudWatch | 0.00 |
| IAM / Terraform CLI | 0.00 |
| Budgets básico (sin acciones pagas) | 0.00 |
| Total de ejemplo | 0.10 |

Cálculo: 10.000 × 2 GB × 0.5 s = 10.000 GB-s; dentro de 400.000 GB-s y 1 millón de requests Lambda mensuales si disponibles. HTTP API ≈ $1/millón. DynamoDB 50.000 RRU × $0.125/millón + 50.000 WRU × $0.625/millón ≈ $0.0375. S3 estimación, no medición. Sin cuota Lambda ≈ $0.17 compute + $0.002 requests adicionales a este ejemplo. Cognito depende del plan y MAU; CDN y CloudWatch dependen de límites. No incluye dominio, SES, WAF, backups opcionales, GitHub Actions fuera de cuota, impuestos ni tráfico abusivo.

Rango preliminar $0.10–$2/mes a tráfico bajo; no es una tarifa garantizada ni medición posterior al despliegue. Hay un budget mensual de $5 con alertas $1/$3/$5 para toda la cuenta; no es un límite duro. API Gateway limita a 2 solicitudes/s y ráfaga 5; Lambda usa concurrencia reservada sin fijar por la cuota de ejecuciones sin reservar. Revisar AWS Settings > Billing y costos semanales; logs con retención 7 días. Sin NAT/EC2/RDS/ALB/EKS ni provisioned concurrency. Documentar teardown y conservar estado.

Fuentes: https://aws.amazon.com/lambda/pricing/ ; https://aws.amazon.com/dynamodb/pricing/on-demand/ ; https://aws.amazon.com/api-gateway/pricing/ ; https://aws.amazon.com/s3/pricing/ ; https://aws.amazon.com/cloudfront/pricing/ ; https://aws.amazon.com/cognito/pricing/ ; https://aws.amazon.com/cloudwatch/pricing/ ; https://aws.amazon.com/aws-cost-management/aws-budgets/pricing/ ; https://calculator.aws/ .
