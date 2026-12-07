# Recursos AWS de A03 (plan principal de Terraform)

Este documento explica los **21 recursos del plan principal de la aplicación** en la Región `us-east-2` (Ohio). Está escrito como guía para quien empieza con AWS y Terraform.

La infraestructura está escrita en HCL, el lenguaje de configuración de Terraform. Cada fila incluye un fragmento HCL representativo, el nombre o valor que AWS muestra y una explicación sencilla. Los fragmentos son extractos para leer la tabla; el bloque completo está en el archivo fuente enlazado. En Terraform, una dirección como `module.backend.aws_lambda_function.api` identifica el bloque lógico de Lambda dentro del módulo `backend`.

## API y backend — 13 recursos

| # | Dirección Terraform | HCL (fragmento) | Nombre/recurso generado en AWS | ¿Qué hace? | Código completo |
|---:|---|---|---|---|---|
| 1 | `module.backend.aws_cloudwatch_log_group.lambda` | `resource "aws_cloudwatch_log_group" "lambda" { name = "/aws/lambda/${var.name}" }` | Grupo `/aws/lambda/quizarena-lab`; retiene logs 7 días. | Guarda los mensajes de ejecución de Lambda para investigar errores. | [backend/main.tf](modules/backend/main.tf) |
| 2 | `module.backend.aws_iam_role.lambda` | `resource "aws_iam_role" "lambda" { name = "${var.name}-lambda" }` | Rol `quizarena-lab-lambda`. | Identidad que Lambda asume cuando necesita permisos de AWS. | [backend/main.tf](modules/backend/main.tf) |
| 3 | `module.backend.aws_iam_role_policy.logs` | `resource "aws_iam_role_policy" "logs" { name = "write-own-logs" }` | Política `write-own-logs`, adjunta al rol de Lambda. | Autoriza a Lambda a crear streams y escribir en su grupo de logs. | [backend/main.tf](modules/backend/main.tf) |
| 4 | `module.backend.aws_lambda_function.api` | `resource "aws_lambda_function" "api" { runtime = "java21" }` | Función `quizarena-lab`; 2 GB, timeout 28 s. | Ejecuta el backend Java cuando llega una petición. | [backend/main.tf](modules/backend/main.tf) |
| 5 | `module.backend.aws_apigatewayv2_api.api` | `resource "aws_apigatewayv2_api" "api" { protocol_type = "HTTP" }` | HTTP API `quizarena-lab`. | Recibe peticiones web y las enruta al backend. | [backend/main.tf](modules/backend/main.tf) |
| 6 | `module.backend.aws_apigatewayv2_integration.lambda` | `resource "aws_apigatewayv2_integration" "lambda" { integration_type = "AWS_PROXY" }` | Integración HTTP API–Lambda. | Conecta API Gateway con la función para que procese peticiones. | [backend/main.tf](modules/backend/main.tf) |
| 7 | `module.backend.aws_apigatewayv2_route.routes["GET /api/health"]` | `route_key = each.value` dentro de `resource "aws_apigatewayv2_route" "routes"`. | Ruta `GET /api/health`. | Comprueba que la API responde. | [backend/main.tf](modules/backend/main.tf) |
| 8 | `module.backend.aws_apigatewayv2_route.routes["GET /api/sets"]` | `route_key = each.value` dentro de `resource "aws_apigatewayv2_route" "routes"`. | Ruta `GET /api/sets`. | Devuelve la lista de cuestionarios. | [backend/main.tf](modules/backend/main.tf) |
| 9 | `module.backend.aws_apigatewayv2_route.routes["GET /api/sets/{id}"]` | `route_key = each.value` dentro de `resource "aws_apigatewayv2_route" "routes"`. | Ruta `GET /api/sets/{id}`. | Devuelve un cuestionario; `{id}` se reemplaza por su identificador. | [backend/main.tf](modules/backend/main.tf) |
| 10 | `module.backend.aws_apigatewayv2_route.routes["POST /api/sets/{id}/score"]` | `route_key = each.value` dentro de `resource "aws_apigatewayv2_route" "routes"`. | Ruta `POST /api/sets/{id}/score`. | Recibe respuestas y devuelve el puntaje del cuestionario. | [backend/main.tf](modules/backend/main.tf) |
| 11 | `module.backend.aws_cloudwatch_log_group.api` | `resource "aws_cloudwatch_log_group" "api" { name = "/aws/apigateway/${var.name}" }` | Grupo `/aws/apigateway/quizarena-lab`; retiene logs 7 días. | Guarda registros de las peticiones, como ruta, estado y latencia. | [backend/main.tf](modules/backend/main.tf) |
| 12 | `module.backend.aws_apigatewayv2_stage.default` | `resource "aws_apigatewayv2_stage" "default" { name = "$default" }` | Stage `$default`; despliegue automático. | Publica la configuración de rutas y aplica el límite de tráfico; también registra accesos. | [backend/main.tf](modules/backend/main.tf) |
| 13 | `module.backend.aws_lambda_permission.api` | `resource "aws_lambda_permission" "api" { statement_id = "AllowQuizArenaHttpApi" }` | Permiso `AllowQuizArenaHttpApi`. | Permite que esta API Gateway invoque Lambda. | [backend/main.tf](modules/backend/main.tf) |

## Frontend y distribución — 7 recursos

| # | Dirección Terraform | HCL (fragmento) | Nombre/recurso generado en AWS | ¿Qué hace? | Código completo |
|---:|---|---|---|---|---|
| 14 | `module.frontend.aws_s3_bucket.web` | `resource "aws_s3_bucket" "web" { bucket = var.bucket_name }` | Bucket `quizarena-lab-web-<id-AWS>-us-east-2`; Terraform incorpora el ID de la cuenta al nombre. | Almacena HTML, JavaScript y CSS del sitio. | [frontend/main.tf](modules/frontend/main.tf) |
| 15 | `module.frontend.aws_s3_bucket_public_access_block.web` | `resource "aws_s3_bucket_public_access_block" "web" { block_public_acls = true }` | Configuración de bloqueo público del bucket web. | Evita que S3 publique objetos directamente en Internet. | [frontend/main.tf](modules/frontend/main.tf) |
| 16 | `module.frontend.aws_s3_bucket_ownership_controls.web` | `resource "aws_s3_bucket_ownership_controls" "web" { rule { object_ownership = "BucketOwnerEnforced" } }` | Control de propiedad `BucketOwnerEnforced`. | Mantiene la propiedad de los objetos bajo el dueño del bucket. | [frontend/main.tf](modules/frontend/main.tf) |
| 17 | `module.frontend.aws_s3_bucket_server_side_encryption_configuration.web` | `sse_algorithm = "AES256"` dentro del bloque `apply_server_side_encryption_by_default`. | Configuración SSE-S3 con `AES256`. | Cifra los archivos mientras están guardados en S3. | [frontend/main.tf](modules/frontend/main.tf) |
| 18 | `module.frontend.aws_cloudfront_origin_access_control.web` | `resource "aws_cloudfront_origin_access_control" "web" { signing_protocol = "sigv4" }` | OAC `quizarena-lab`. | Permite a CloudFront autenticarse al pedir archivos del bucket privado. | [frontend/main.tf](modules/frontend/main.tf) |
| 19 | `module.frontend.aws_cloudfront_distribution.web` | `default_root_object = "index.html"` dentro de `resource "aws_cloudfront_distribution" "web"`. | Distribución `E1TUPYVLRU9ECJ`. | Entrega el frontend con HTTPS y envía `/api/*` hacia API Gateway. | [frontend/main.tf](modules/frontend/main.tf) |
| 20 | `module.frontend.aws_s3_bucket_policy.web` | `policy = jsonencode({ Statement = [{ Action = "s3:GetObject" }] })` | Política del bucket web, limitada a la distribución CloudFront de Quiz Arena. | Permite que la distribución lea los objetos sin abrir S3 al público. | [frontend/main.tf](modules/frontend/main.tf) |

## Presupuesto — 1 recurso

| # | Dirección Terraform | HCL (fragmento) | Nombre/recurso generado en AWS | ¿Qué hace? | Código completo |
|---:|---|---|---|---|---|
| 21 | `aws_budgets_budget.lab` | `resource "aws_budgets_budget" "lab" { limit_amount = "5" }` | Budget `quizarena-lab-account-watch`; USD 5 al mes, alertas al superar USD 1, 3 y 5. Aplica a toda la cuenta. | Envía avisos de gasto. **No limita ni detiene los cargos.** | [environments/dev/main.tf](environments/dev/main.tf) |

## Cómo leer el resumen del plan

El resumen del plan principal fue:

```text
Plan: 21 to add, 0 to change, 0 to destroy.
```

Significa que Terraform propuso crear estos 21 recursos, no modificar los recursos existentes y no destruir ninguno. Las cuatro rutas de API cuentan como cuatro recursos separados aunque se declaren juntas en un bloque `for_each`.

El bootstrap del backend remoto de Terraform fue independiente y tuvo **4 recursos adicionales**: un bucket S3 para el estado, bloqueo de acceso público, versionado y cifrado. Por tanto, contando el bootstrap y el stack principal, son 25 recursos gestionados por Terraform en ambos estados. El bootstrap no forma parte de la lista de 21 recursos de la aplicación.

Los bloques HCL completos se encuentran en [environments/dev/main.tf](environments/dev/main.tf), [modules/backend/main.tf](modules/backend/main.tf) y [modules/frontend/main.tf](modules/frontend/main.tf). En la carpeta `infra/environments/dev`, `terraform plan -out=lab.tfplan` genera el archivo binario del plan y `terraform show lab.tfplan` lo presenta para lectura. El plan inicial se guardó temporalmente en `/tmp/quizarena-dev-us-east-2.tfplan`; no se sube a Git porque es un artefacto local y puede contener valores de configuración sensibles. La evidencia del despliegue está en [README.md](README.md) (la documentación del ambiente).
