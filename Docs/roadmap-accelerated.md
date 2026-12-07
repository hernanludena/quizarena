# Plan acelerado cloud-first
| Bloque | Entrega | Estado |
|---|---|---|
| A00 | ADR, costos, trade-offs | Documentado |
| A01 | React + Java, catálogo y scoring demo, pruebas, workflow | Código inicial y ambos jobs CI exitosos |
| A02 | Terraform bootstrap, budget, S3 privado/OAC, CDN, Lambda + HTTP API | Pendiente |
| A03 | Despliegue AWS lab, smoke test frontend/API, logs | Pendiente; requiere acceso AWS y autorización |
| A04 | DynamoDB real, intentos persistentes, temporizador servidor, leaderboard, idempotencia | Pendiente |
| A05 | Cognito y autorización, seguridad, E2E, CI/CD OIDC y runbook | Pendiente; no publicar datos reales antes de auth |

Foco: código mínimo para validar infraestructura primero. Mantener roadmap original como backlog funcional; esta secuencia tiene prioridad. Nada de LocalStack o DynamoDB Local. Único ambiente lab. Sin deploy automático en CI inicial. No afirmar build verde hasta comprobar jobs. 

Evidencia: [run 47879660169](https://github.com/hernanludena/quizarena/actions/runs/47879660169), commit `6fa6086110130dcba21e9cc576ce2e7acd94f685`. El lockfile generado falta versionarlo; el adaptador Lambda falta probarlo en AWS.
