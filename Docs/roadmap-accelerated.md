# Plan acelerado cloud-first
| Bloque | Entrega | Estado |
|---|---|---|
| A00 | ADR, costos, trade-offs | Documentado |
| A01 | React + Java, catálogo y scoring demo, pruebas, workflow | Código inicial y ambos jobs CI exitosos |
| A02 | Terraform bootstrap, budget, S3 privado/OAC, CDN, Lambda + HTTP API | Implementado; CI exitoso |
| A03 | Despliegue AWS lab, smoke test frontend/API, logs | Desplegado en us-east-2; evidencia abajo |
| A04 | DynamoDB real, intentos persistentes, temporizador servidor, leaderboard, idempotencia | Implementación inicial en código; CI y despliegue pendientes |
| A05 | Cognito y autorización, seguridad, E2E, CI/CD OIDC y runbook | Código inicial y pruebas de aceptación; CI y despliegue pendientes |

Foco: código mínimo para validar infraestructura primero. Mantener roadmap original como backlog funcional; esta secuencia tiene prioridad. Nada de LocalStack o DynamoDB Local. Único ambiente lab. Sin deploy automático en CI inicial. No afirmar build verde hasta comprobar jobs. 

Evidencia: [run 47879660169](https://github.com/hernanludena/quizarena/actions/runs/47879660169), commit `6fa6086110130dcba21e9cc576ce2e7acd94f685`. A03 comprobó el adaptador Lambda en AWS; el lockfile de frontend aún falta versionarlo para builds reproducibles.

Despliegue A03: [aplicación](https://d3e1v6ntqsv69p.cloudfront.net), infraestructura y smoke checks documentados en [infra/README.md](../infra/README.md).

## Evidencia A02 — 2026-12-07
- Commit `c42c53d7819310d95eb1935fb814cf6ffb05cb47`.
- [Terraform CI 47881354098](https://github.com/hernanludena/quizarena/actions/runs/47881354098): bootstrap y dev exitosos (fmt -check, init -backend=false, validate).
- [React/Java CI 47881353435](https://github.com/hernanludena/quizarena/actions/runs/47881353435): success.
- Evidencia histórica A02: validación estática sin credenciales; no se ejecutó plan contra AWS ni apply en ese hito. Ver evidencia A03 en `infra/README.md`.

A04: [ADR y diseño](adr/ADR-004-attempts-leaderboard.md). Mantener A03 us-east-2 y estado existente. No ejecutar apply desde CI.

A05: [ADR](adr/ADR-005-cognito-security.md), [validación integral](runbooks/A05-acceptance.md). No cerrar A04/A05 hasta evidencia de CI y pruebas reales.
