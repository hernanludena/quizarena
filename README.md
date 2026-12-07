# Quiz Arena — AWS Serverless Project

Estado: planificación (sin implementación). Fecha: 2026-12-07.

## Objetivo
Construir una plataforma de quizzes competitivos inspirada en las Jornadas Cloud 2026 de BettaTech. Aprender el ciclo completo de una aplicación AWS serverless: frontend estático, APIs, Lambda, DynamoDB, identidad, IaC, CI/CD, seguridad, observabilidad y costos. Proyecto educativo; no es una reproducción verificada del código original.

## Decisiones propuestas (pendientes de ratificación)
- React + TypeScript + Vite, Redux Toolkit y RTK Query (alternativa fiel al demo: Vue).
- Node.js 24 + TypeScript, AWS SDK v3, esbuild; un handler Lambda por operación, lógica de negocio compartida, sin frameworks pesados.
- API Gateway HTTP API y JWT authorizer de Cognito; login inicial gestionado con OAuth 2.0/OIDC Authorization Code + PKCE.
- DynamoDB on-demand: tablas por dominio inicialmente; GSI y transacciones según patrones de acceso. Evaluar single-table mediante ADR, no por defecto.
- AWS SAM + CloudFormation; monorepo npm workspaces; GitHub Actions con OIDC, sin access keys permanentes.
- S3 privado + CloudFront OAC; comportamiento /api/* sin caché para datos personales, forwarding de Authorization y query strings necesarios; reescritura SPA solo para rutas frontend. El API Gateway conserva /api como prefijo en sus rutas o se reescribe explícitamente.
- Cognito email OTP opcional (no equivale a magic link; requiere validar plan y costos); magic link real como extensión con SES y flujo seguro de autenticación, sin emitir JWT propios improvisados.
- Región inicial propuesta us-east-1; dev local y dev AWS primero, prod-demo separado posteriormente.
- No EKS, ECS, EC2, RDS, VPC/NAT ni microservicios de red adicionales en MVP.

## Arquitectura objetivo
```mermaid
flowchart TD
 U[Browser] --> CF[CloudFront HTTPS]
 CF -->|Static / OAC| S3[S3 private bucket]
 CF -->|/api/* no cache| AP[API Gateway HTTP API]
 U -->|OIDC + PKCE| C[Cognito]
 C -. JWT issuer .-> AP
 AP --> L[Lambda handlers TypeScript]
 L --> D[DynamoDB]
 L -. logs and metrics .-> CW[CloudWatch]
 AP -. metrics .-> CW
 GH[GitHub Actions OIDC] --> SAM[AWS SAM / CloudFormation]
 SAM -. provision .-> AP
 SAM -. provision .-> CF
```

## Alcance funcional
| ID | Historia de usuario | Entrega |
|---|---|---|
| HU-001 | Autenticarme y cerrar sesión | MVP |
| HU-002 | Consultar/editar perfil y alias público | MVP |
| HU-003 | Listar quizzes publicados y categorías | MVP |
| HU-004 | Consultar detalle de un quiz sin respuestas correctas | MVP |
| HU-005 | Iniciar intento con límite de tiempo definido por servidor | MVP |
| HU-006 | Enviar respuestas y recibir resultado | MVP |
| HU-007 | Consultar historial de intentos propios | MVP |
| HU-008 | Consultar leaderboard por quiz, paginado | MVP |
| HU-009 | Cargar preguntas y sets mediante script seed seguro | MVP |
| HU-010 | Administrar quizzes mediante interfaz y rol admin | Evolución |
| HU-011 | Acceder mediante magic link real por correo | Evolución |
| HU-012 | Rankings por temporadas, categorías y global | Evolución |

Reglas MVP propuestas: un intento en curso por usuario y quiz; pueden repetirse intentos finalizados, ranking usa la mejor puntuación; empate por menor duración y luego identificador estable. Puntaje = respuestas correctas × puntos configurados. Tiempo medido por servidor, no por reloj del navegador. Las preguntas tienen versión o snapshot; no se modifican reglas de un intento iniciado. No se envían soluciones al frontend antes de finalizar. Al expirar, rechazar envíos fuera de plazo según política definida; TTL es limpieza eventual, nunca autorización. Finalización y ranking se actualizan transaccionalmente con condiciones de concurrencia, idempotency key persistida y validación de propiedad; una solicitud repetida devuelve resultado ya persistido.

## Roadmap (estimación orientativa: 4–6 semanas a tiempo parcial; revisar tras F00)
| Fase | Objetivo y tareas | Criterio de salida |
|---|---|---|
| F00 Discovery & Architecture | Alcance, RF/RNF, C4 C1/C2, ADRs, reglas de quiz, presupuesto, amenazas, API OpenAPI, access patterns | Diseño y MVP aprobados |
| F01 Foundation & Local Dev | Monorepo, lint/format, TS strict, Vitest, SAM CLI, DynamoDB Local con Docker, seed, README operativo | Build/test locales reproducibles |
| F02 AWS Foundation & Frontend Delivery | IAM mínimo, tags, AWS Budgets y alertas, S3 privado, OAC, CloudFront, SPA routing, HTTPS, IaC | Frontend demo accesible por CDN; S3 directo denegado |
| F03 Serverless Backend & Data | HTTP API, health, handlers, repositorios, DynamoDB tablas e índices, validación Zod, errores, logs correlacionados | API local y dev AWS; consultas sin Scan en rutas normales |
| F04 Identity & Profile | Cognito, PKCE, JWT authorizer, scopes, /mi, perfil, ownership, logout | Acceso válido y 401/403 comprobados |
| F05 Quiz Engine | Catálogo, seed, versiones, iniciar intento, reloj servidor, respuestas, scoring, idempotencia | Flujo completo de quiz funciona; duplicados y expiración probados |
| F06 Leaderboard & UX | Mejor resultado, orden determinista, paginación, historial, navegación, timer y estados de error | MVP end-to-end integrado |
| F07 CI/CD & Quality | Actions, OIDC, lint/test/build, SAM validate, deploy dev y promoción manual a prod-demo, smoke tests y rollback | Despliegue repetible sin credenciales estáticas |
| F08 Security, Observability & FinOps | IAM por función, rate limiting, CORS, security headers, PII redaction, logs retención, alarmas, dashboard, X-Ray en componentes compatibles, pruebas de carga, costos, runbook | Pruebas y evidencia de controles, costos y recuperación |
| F09 Production Demo & Evolution | E2E Playwright, prueba de aceptación, backups/PITR según costo, demo pública controlada, teardown; backlog de SES/magic link, admin, Route 53/ACM y ranking global | Demo validada, documentación final y checklist operativo |

Seguridad y costos empiezan en F00/F02, no se posponen a F08. Cada fase termina con demo, pruebas, documentación y checklist revisados.

## API inicial (prefijo /api)
| Método | Ruta | Propósito |
|---|---|---|
| GET | /health | Smoke test |
| GET | /mi | Identidad |
| PATCH | /mi/profile | Editar perfil |
| GET | /sets | Catálogo publicado |
| GET | /sets/{setId} | Detalle público del quiz sin soluciones |
| POST | /attempts | Iniciar intento |
| GET | /attempts/{attemptId} | Consultar intento propio |
| POST | /attempts/{attemptId}/submit | Finalizar intento idempotente |
| GET | /attempts | Historial propio paginado |
| GET | /leaderboard?setId=... | Ranking paginado |

Contrato propuesto; especificar códigos 400/401/403/404/409/429, errores normalizados y cursor opaco. Rutas de negocio autenticadas por defecto, salvo health.

## DynamoDB: diseño inicial para validar
| Tabla | PK / SK | Patrones |
|---|---|---|
| Users | USER#id / PROFILE | Perfil por Cognito sub |
| QuizSets | SET#id / META o QUESTION#version#id | Detalle y preguntas versionadas; GSI catálogo publicado |
| Attempts | USER#id / ATTEMPT#id | Historial propio y detalle; item LOCK#SET#id para exclusividad con condición y expiración explícita |
| Leaderboard | SET#id / USER#id | Mejor resultado único por usuario; GSI por set con clave ordenable que codifica puntuación descendente, duración ascendente e id |

Diseñar consultas y ejemplos reales antes de cerrar esquema. Ranking GSI eventualmente consistente; al finalizar, mostrar puntuación inmediatamente y permitir refrescar ranking. Una transacción valida estado y propietario del intento, persiste resultado, libera lock si pertenece al intento y actualiza mejor marca si corresponde; gestionar conflictos con relectura/reintento acotado. No hacer Scan para top N. Considerar particiones calientes si la carga medida lo justifica.

## Requisitos no funcionales (metas iniciales, no garantías)
- Seguridad: HTTPS, JWT validado, autorización por propiedad, permisos mínimos, datos cifrados, sin secretos en repo/logs, protección frente a abuso, no confiar en score del cliente.
- Rendimiento: objetivo p95 API < 500 ms para lecturas con carga de referencia 10 req/s, reportar cold starts por separado; ajustar después de pruebas.
- Confiabilidad: reintentos limitados con backoff/jitter solo cuando seguros; envío idempotente; pruebas de concurrencia y recuperación.
- Observabilidad: logs JSON con requestId, métricas 4xx/5xx/429, Lambda errors/duration/throttles, DynamoDB throttling; alarmas y retención 7–14 días propuesta.
- Costos: objetivo experimental <= USD 10/mes, no estimación ni límite garantizado. Alertas de presupuesto a 50/80/100%, revisar costos reales, límites de tráfico, concurrencia justificada por carga y teardown documentado. No activar servicios pagos opcionales sin revisión.
- Accesibilidad y UX: teclado, foco, estados loading/error, responsive y temporizador accesible.

## Estructura prevista (no creada todavía)
```
quizarena/
  apps/web/
  apps/api/src/handlers/
  apps/api/src/application/
  apps/api/src/domain/
  apps/api/src/infrastructure/
  packages/contracts/
  infra/template.yaml
  infra/samconfig.toml
  scripts/
  tests/e2e/
  Docs/architecture/
  Docs/adr/
  Docs/api/
  Docs/runbooks/
  .github/workflows/
```

## Definition of Done
- Criterios de aceptación cumplidos y pruebas relevantes.
- Typecheck, lint y build pasan; cambios de API/IaC documentados.
- Logs sin secretos, permisos acotados, costos evaluados.
- Evidencia de demo y actualización del roadmap; implementación no se declara completa sin verificación.

## Próximo paso: F00
- [ ] F00-T01 definir reglas del juego y MVP.
- [ ] F00-T02 RF/RNF, criterios de aceptación y riesgos.
- [ ] F00-T03 C4 C1/C2 y ADRs (React/Vue, SAM/CDK, identidad, modelo DynamoDB).
- [ ] F00-T04 access patterns, OpenAPI y modelo de datos.
- [ ] F00-T05 presupuesto, región, amenazas y estrategia de despliegue.

## Referencias
- BettaTech Jornadas Cloud: [Día 1](https://www.youtube.com/watch?v=nCVXVgEI1ng), [Día 2](https://www.youtube.com/watch?v=bmgZZXFJisE), [Día 3](https://www.youtube.com/watch?v=FPxn4taI-6w). Resumen aportado por el usuario; no se verificó el tramo omitido del tercer directo.
- [AWS Lambda TypeScript](https://docs.aws.amazon.com/lambda/latest/dg/lambda-typescript.html)
- [CloudFront OAC](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html)
- [API Gateway JWT authorizers](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-jwt-authorizer.html)
- [Cognito authentication](https://docs.aws.amazon.com/cognito/latest/developerguide/authentication.html)

No se ha desplegado infraestructura ni se han generado cargos AWS.
