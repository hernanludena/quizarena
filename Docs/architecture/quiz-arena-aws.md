# Quiz Arena — arquitectura AWS serverless

![Diagrama de arquitectura de Quiz Arena](quiz-arena-aws.svg)

## Lectura del diagrama

- Runtime: navegador y Cognito realizan OAuth2/OIDC con PKCE. CloudFront sirve React desde S3 privado mediante OAC y enruta /api/* a HTTP API; JWT authorizer y Spring Security validan acceso. Lambda usa su rol IAM para las tres tablas DynamoDB y logs.
- Entrega: CI genera artefactos; Terraform Validate comprueba HCL sin desplegar; Publish Frontend y AWS Acceptance son manuales. Release se dispara con un tag semántico y reutiliza artefactos CI, generando un borrador. No despliega infraestructura.
- Terraform CLI utiliza un perfil AWS local; el stack dev conserva estado remoto S3 con locking. Bootstrap mantiene estado independiente. Budgets alerta, no impone un tope.
- Diagrama de la arquitectura documentada y código del repositorio; no es una comprobación en vivo. OIDC de publicación es opcional. El workflow Release está definido, sin evidencia de ejecución real en esta revisión.

Referencias: [infraestructura](../../infra/README.md), [aceptación](../runbooks/A05-acceptance.md), [release](../adr/ADR-006-release-management.md).
