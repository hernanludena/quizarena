# A02 — Terraform AWS lab

Un ambiente en la Región asignada al proyecto AWS (no asumir us-east-1); sin emulación local. Terraform 1.12.2 y provider AWS 6.64.0, fijado en los lockfiles versionados de cada root. Bootstrap independiente (estado local inicial, protegido y respaldado fuera de Git); estado del lab en S3 privado cifrado/versionado con lockfile. No desplegar hasta CI verde y revisión del plan. No credenciales en Git.

## A03 — Runbook y evidencia

El plan de teardown completo, separado entre el stack dev y el backend bootstrap, está en [TEARDOWN.md](TEARDOWN.md). No se ha ejecutado ningún destroy.

La tabla de los 21 recursos del plan, con fragmentos HCL y explicación, está en [recursos-a03.md](recursos-a03.md).

1. En AWS Settings > View all projects > Overview > Additional Info, confirmar la Región asignada al proyecto; verificar plan y gasto en AWS Settings > Billing. Si no se puede confirmar la Región, revisar ~/.aws/config. Confirmar cualquier límite de gasto configurado. Consultar AWS Budgets existente para evitar duplicar alertas de cuenta. Verificar identidad con aws sts get-caller-identity. Confirmar permisos y habilitar acceso IAM a Billing/Budgets si corresponde. No usar root ni access keys permanentes; preferir AWS IAM Identity Center o sesión temporal. El perfil AWS CLI debe estar asociado al proyecto correcto.
2. Configurar la Región confirmada en AWS_DEFAULT_REGION/AWS_REGION y en terraform.tfvars/backend.hcl; ambos deben coincidir. En infra/bootstrap: terraform init; terraform plan -out=bootstrap.tfplan; revisar; terraform apply bootstrap.tfplan. Registrar y respaldar su estado local cifrado fuera de Git. terraform output -raw state_bucket. El bucket tiene prevent_destroy.
3. En infra/environments/dev: copiar backend.hcl.example a backend.hcl (ignorado), completar bucket, copiar terraform.example.tfvars a terraform.tfvars (ignorado); usar email real y ruta absoluta al ZIP Lambda descargado del CI de aplicación (descomprimir el envoltorio de GitHub Actions; no el ZIP Lambda interior). Ejecutar terraform init -backend-config=backend.hcl, terraform plan -out=lab.tfplan y revisar.
4. Revisar el presupuesto en el plan ANTES de aprovisionar. El budget de $5 monitorea toda la cuenta y no es un límite de gasto; puede duplicar alertas existentes. Después de revisar el plan completo y contar con autorización, ejecutar terraform apply lab.tfplan.
5. Descargar frontend-dist, descomprimir a una carpeta dist que contenga index.html. Desde el root dev:
   - bucket=$(terraform output -raw frontend_bucket)
   - aws s3 sync /absolute/path/dist/ "s3://$bucket/" --exclude index.html --cache-control 'public,max-age=31536000,immutable'
   - aws s3 cp /absolute/path/dist/index.html "s3://$bucket/index.html" --cache-control 'no-cache' --content-type 'text/html'
   - aws cloudfront create-invalidation --distribution-id "$(terraform output -raw distribution_id)" --paths / /index.html
6. Smoke tests: URL=$(terraform output -raw web_url); curl -fsS "$URL/"; curl -fsS "$URL/api/health"; curl -fsS "$URL/api/sets"; curl -fsS -H 'Content-Type: application/json' -d '{"answers":{"q1":1,"q2":0,"q3":2}}' "$URL/api/sets/aws-basics/score". Esperar 3/3. Verificar S3 directo 403, API inválida 400/404 y revisar logs. API Gateway endpoint directo sigue público para esta demo; no contiene PII. Cognito antes de usuarios reales.
7. Teardown: vaciar bucket frontend de forma explícita después de verificar identidad y nombre; terraform plan -destroy -out=destroy.tfplan y revisar, terraform apply destroy.tfplan. Mantener bootstrap y respaldos de estado. El budget del lab se eliminará al destruir este root; conservar alertas de cuenta independientes si se necesitan.

## Decisiones
- API Gateway HTTP API payload 2.0, rutas explícitas y /api/* sin caché. CloudFront AllViewerExceptHostHeader mantiene Authorization y reemplaza Host por el origen. No reescritura SPA global: la demo actual no usa router.
- S3 OAC SigV4, bucket sin acceso público. HTTPS CloudFront por defecto, sin dominio de pago.
- Lambda Java 21, 2 GB, timeout 28 s; concurrencia reservada sin fijar porque la cuota del proyecto exige conservar 10 ejecuciones sin reservar. API throttle 2 rps / burst 5; logs 7 días. Sin provisioned concurrency.
- Budget de $5 con alertas ACTUAL $1/$3/$5 para **toda la cuenta**, no filtrado por tags: protege desde el día inicial sin esperar activación de cost allocation tags. Si hay otros proyectos puede alertar antes. No es límite automático de gasto. 
- No DynamoDB, Cognito, WAF, SES, ni OIDC de deploy aún; la demo es sin datos privados y el pipeline Terraform solo valida. 
- CI usa init -backend=false y validate; no plan ni apply, no AWS credentials. Los lockfiles generados deben versionarse antes del despliegue. Validación estática no garantiza IAM, cuotas, disponibilidad ni ejecución Lambda en AWS.

Referencias: https://developer.hashicorp.com/terraform/language/backend/s3 ; https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/using-managed-origin-request-policies.html ; https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/budgets_budget .

## Evidencia A03 — 2026-12-07
- Región asignada confirmada en AWS Settings: `us-east-2` (Ohio).
- Bootstrap aplicado con Terraform 1.12.2: 4 recursos creados, 0 modificados y 0 destruidos. Bucket `quizarena-tfstate-<account-id>-us-east-2`.
- Verificación AWS: ubicación `us-east-2`, versionado `Enabled`, cifrado SSE-S3 (AES256), bloqueo público completo.
- Estado bootstrap respaldado fuera del repositorio en copia cifrada; checksum de la copia descifrada coincide con `infra/bootstrap/terraform.tfstate`.
- Backend S3 de dev inicializado. Apply principal completado en dos pasos: primer intento creó parcialmente los recursos y falló al reservar concurrencia 2 porque la cuota del proyecto requiere dejar al menos 10 ejecuciones sin reservar. Se quitó esa reserva fija; API Gateway conserva throttle de 2 solicitudes/s y ráfaga 5. El plan de reanudación mostró 6 recursos por crear, 0 cambios y 0 destrucciones; apply completado: 6 agregados, 0 modificados y 0 destruidos.
- Infraestructura en `us-east-2`: Lambda `quizarena-lab` activa (Java 21, 2 GB, 28 s), HTTP API, 4 rutas, logs con retención de 7 días, S3 privado y cifrado AES256, CloudFront `E1TUPYVLRU9ECJ` en estado `Deployed`, budget mensual de USD 5 para toda la cuenta.
- Frontend de CI publicado en el bucket privado; 3 objetos. Invalidación CloudFront `I4NVAFXDNE20JUDRLZLR0DEIUS` solicitada. URL: https://d3e1v6ntqsv69p.cloudfront.net
- Smoke checks reales: `GET /`, `/api/health`, `/api/sets`, `/api/sets/aws-basics` y `POST /api/sets/aws-basics/score` respondieron HTTP 200; el scoring devolvió 3/3. El bucket bloquea todo acceso público; S3 location `us-east-2`; la distribución está `Deployed`.
- El plan de Billing revisado estaba en AWS Free con créditos promocionales y USD 0 MTD al momento de la consulta. El budget genera alertas y no limita ni detiene gasto; revisar AWS Settings > Billing y costos reales.

## Evidencia A02 — 2026-12-07
- Commit `c42c53d7819310d95eb1935fb814cf6ffb05cb47`.
- [Terraform CI 47881354098](https://github.com/hernanludena/quizarena/actions/runs/47881354098): bootstrap y dev exitosos (fmt -check, init -backend=false, validate).
- [React/Java CI 47881353435](https://github.com/hernanludena/quizarena/actions/runs/47881353435): success.
- Evidencia histórica A02: validación estática sin credenciales; no se ejecutó plan contra AWS ni apply en ese hito. La evidencia A03 arriba registra el despliegue posterior.

## A04/A05 (pendiente de desplegar)
Ver [runbook de validación integral](../Docs/runbooks/A05-acceptance.md). La evidencia A03 anterior es histórica; no implica Cognito o DynamoDB ya desplegados. Mantener estado y región Ohio. No usar sync --delete para el frontend: auth-config.json gestionado por Terraform.
