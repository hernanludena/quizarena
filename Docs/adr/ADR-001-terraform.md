# ADR-001 — Terraform como herramienta IaC

- Estado: aceptada por el usuario
- Fecha: 2026-12-07

## Contexto
Quiz Arena es una aplicación educativa AWS serverless (React, Java Spring Boot como monolito modular en Lambda, API Gateway, DynamoDB, Cognito, S3, CloudFront). Se prioriza experiencia IaC reutilizable en proyectos empresariales y multicloud.

## Decisión
Utilizar Terraform con HCL y el provider AWS para aprovisionar infraestructura, en sustitución de AWS SAM y CloudFormation. No se modifica la arquitectura de ejecución.

## Alternativas
- AWS SAM: buena integración con Lambda y pruebas locales, específico de AWS.
- AWS CDK: IaC programática, AWS nativo.
- Terraform: HCL declarativo, ecosistema de providers, módulos y estado; requiere manejar el estado y construir artefactos fuera de Terraform.

## Consecuencias y propuestas de implementación
- Módulos reutilizables y estados dev/prod separados.
- Backend remoto S3 cifrado, versionado y privado con use_lockfile = true; bootstrap separado. No usar DynamoDB para locking, puesto que dicho mecanismo está deprecado. DynamoDB sigue siendo persistencia de negocio.
- GitHub Actions con OIDC, validación, plan revisado y apply aprobado.
- Maven empaqueta Lambda; Vite compila frontend; Terraform aprovisiona infraestructura y gestiona la referencia al artefacto Lambda.
- Cloud-first según ADR-002: builds y tests unitarios en GitHub, integración y smoke tests en AWS real, sin DynamoDB Local ni otros emuladores. Terraform no reemplaza la emulación local de SAM.
- No guardar estado ni secretos en Git; fijar versiones de herramientas y providers.
- Propuestas técnicas pendientes de validación durante F01/F02: versiones exactas, límites de módulos, bootstrap y estrategia de empaquetado.

## Referencias
- https://developer.hashicorp.com/terraform/language/backend/s3
- https://developer.hashicorp.com/terraform/tutorials/aws/lambda-api-gateway

Estado de implementación: planificación; no se ha aprovisionado infraestructura.
