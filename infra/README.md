# Terraform — siguiente bloque A02

No hay recursos aprovisionados ni HCL ejecutable todavía. Primero validar compilación GitHub y artefactos. Siguiente: bootstrap S3 state, budgets, IAM, Lambda ZIP Java 21, HTTP API payload v2 con /api/{proxy+}, S3 privado, CloudFront OAC y behavior /api/* sin caché (Host de origen correcto, headers necesarios). Un ambiente lab us-east-1. Cognito y DynamoDB se incorporan cuando exista integración real; no datos privados hasta autenticación. No aplicar Terraform desde CI hasta configurar acceso AWS/OIDC y aprobar plan.
