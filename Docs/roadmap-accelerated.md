# Plan acelerado cloud-first
| Bloque | Entrega | Estado |
|---|---|---|
| A00 | ADR, costos, trade-offs | Documentado |
| A01 | React + Java, catálogo y scoring demo, pruebas, workflow | Código inicial y ambos jobs CI exitosos |
| A02 | Terraform bootstrap, budget, S3 privado/OAC, CDN, Lambda + HTTP API | Implementado; CI exitoso |
| A03 | Despliegue AWS lab, smoke test frontend/API, logs | Desplegado en us-east-2; evidencia abajo |
| A04 | DynamoDB real, intentos persistentes, temporizador servidor, leaderboard, idempotencia | Código implementado; CI exitoso; integración AWS pendiente |
| A05 | Cognito y autorización, seguridad, E2E, CI/CD OIDC y runbook | Código implementado; CI exitoso; aceptación AWS pendiente |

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

## Evidencia construcción A04/A05 — 2026-12-07
- A04: [React/Java CI 47904472853](https://github.com/hernanludena/quizarena/actions/runs/47904472853) y [Terraform CI 47904472948](https://github.com/hernanludena/quizarena/actions/runs/47904472948), success.
- A05: commit `ba187ad4f76ba2ac890e9c296211729469ff17b2`; [React/Java CI 47905450081](https://github.com/hernanludena/quizarena/actions/runs/47905450081) jobs frontend y backend success; 9 JUnit, 0 fallos, 0 errores. [Terraform CI 47905449922](https://github.com/hernanludena/quizarena/actions/runs/47905449922) success en ambos roots.
- Commit posterior `7707694b627e3f2387637abf02efbbed1a7f1c7b` agrega discovery Playwright a CI; ejecución de ese commit no comprobada aún. Los builds anteriores no validan Cognito, JWT ni transacciones contra AWS real.
- Construcción del laboratorio acelerado implementada, aceptación integral pendiente. A03 es el último despliegue confirmado. OIDC opcional publica solo frontend, necesita proveedor/rol y environment; Terraform manual actualiza Lambda y otros recursos. No se aplicó infraestructura ni se generaron gastos en esta tarea. Los scripts Playwright necesitan usuario confirmado y stack actualizado.
