# ADR-002 — Arquitectura y estrategia cloud-first

Estado: React, Java/Spring Boot, monolito modular por capas y Terraform aceptados; detalles de ejecución y versiones propuestos para acelerar el laboratorio. 2026-12-07.

| Decisión | Alternativa | Beneficio | Trade-off |
|---|---|---|---|
| React + TS/Vite | Vue | Reutilizar experiencia | Menor fidelidad al demo |
| Java 21 + Spring Boot 4.0.x | Node.js TS / Boot 3.5 | Experiencia Java; versión con soporte OSS | Cold starts, mayor artefacto; validar adaptador |
| Una Lambda, monolito modular por feature, Controller/Service/Repository | Lambda por endpoint, microservicios, hexagonal | Simplicidad de despliegue y depuración | Escala y permisos compartidos, mayor blast radius |
| DynamoDB on-demand | RDS / provisionado | Sin servidor y costo por uso | Consultas por claves; consistencia eventual GSI y diseño de transacciones |
| S3 privado + CloudFront OAC, HTTP API | Hosting público / ALB | CDN, seguridad y costo bajo | Configuración cache/origen y JWT |
| Cognito OIDC/PKCE | Magic link propio | Identidad administrada | Flujo administrado diferente; costo/UX a revisar |
| Terraform HCL | SAM / CDK | Competencia multicloud | Estado remoto y empaquetado fuera de IaC |
| Un ambiente AWS lab, sin emuladores | DEV/PROD o LocalStack/DynamoDB Local | Menos infraestructura y foco AWS | Feedback remoto, cuotas y gastos; CI sin AWS |
| GitHub Actions, OIDC para deploy futuro | Credenciales estáticas | Automatización y seguridad | Bootstrap IAM inicial manual |
| Demo estática de catálogo y scoring primero | MVP entero antes de AWS | Validar rápido React–API–Lambda | No auth, timer servidor, ranking ni persistencia; no productivo |

Decisión de implementación adicional: evitar Redux inicialmente para este flujo pequeño; incorporarlo al crecer consultas/estado. Maven + ZIP con JARs en lib evita colisiones de recursos de fat JAR. No activar provisioned concurrency, VPC/NAT ni servidores. SnapStart solo tras medir. Nunca almacenar secretos/estado en Git.

Referencias: [última release OSS 3.5](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/), [Boot 4.0.10](https://spring.io/blog/2026/11/20/spring-boot-4-0-10-available-now/), [adaptador Boot 4](https://github.com/aws/serverless-java-container/wiki/Quick-start---Spring-Boot4).