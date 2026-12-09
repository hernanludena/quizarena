# Quiz Arena — AWS Serverless Project

Estado: A02 — aplicación compilada y Terraform validado en GitHub; sin AWS desplegado. Fecha: 2026-12-07.

## Objetivo
Construir una plataforma de quizzes competitivos inspirada en las Jornadas Cloud 2026 de BettaTech. Aprender el ciclo completo de una aplicación AWS serverless: frontend estático, APIs, Lambda, DynamoDB, identidad, IaC, CI/CD, seguridad, observabilidad y costos. Proyecto educativo; no es una reproducción verificada del código original.

## Decisiones técnicas
React, Java/Spring Boot, Terraform y monolito modular con arquitectura tradicional por capas (sin hexagonal) confirmados el 2026-12-07; las versiones y demás elecciones son propuestas pendientes de ratificación.
- React + TypeScript + Vite (confirmado por el usuario); Redux Toolkit y RTK Query propuestos.
- Java + Spring Boot (confirmado por el usuario). Propuesta técnica: Java 21 LTS, Spring Boot 4.0.10, Maven, Spring MVC, Spring Security, AWS SDK for Java v2 (DynamoDB Enhanced Client), AWS Serverless Java Container con HTTP API payload v2. Una única Lambda para el backend Spring MVC como monolito modular, organizado por funcionalidad. No se crearán microservicios independientes ni se aplicará arquitectura hexagonal en el MVP. Medir cold starts y evaluar SnapStart con versiones/alias publicados. Validar versiones exactas y compatibilidad mediante un spike en F01.
- API Gateway HTTP API y JWT authorizer de Cognito; login inicial gestionado con OAuth 2.0/OIDC Authorization Code + PKCE.
- DynamoDB on-demand: tablas por dominio inicialmente; GSI y transacciones según patrones de acceso. Evaluar single-table mediante ADR, no por defecto.
- Terraform (HCL) con provider AWS, confirmado por el usuario; sustituye AWS SAM/CloudFormation como IaC del proyecto. Monorepo con npm para frontend y Maven para backend; GitHub Actions con OIDC, sin access keys permanentes.
- S3 privado + CloudFront OAC; comportamiento /api/* sin caché para datos personales, forwarding de Authorization y query strings necesarios; reescritura SPA solo para rutas frontend. El API Gateway conserva /api como prefijo en sus rutas o se reescribe explícitamente.
- Cognito email OTP opcional (no equivale a magic link; requiere validar plan y costos); magic link real como extensión con SES y flujo seguro de autenticación, sin emitir JWT propios improvisados.
- Región asignada y confirmada en AWS Settings: us-east-2 (US East, Ohio); un único ambiente dev/lab en AWS inicialmente; prod separado solo si se necesita.
- No EKS, ECS, EC2, RDS, VPC/NAT ni microservicios de red adicionales en MVP.

## Arquitectura objetivo
```mermaid
flowchart TD
 U[Browser] --> CF[CloudFront HTTPS]
 CF -->|Static / OAC| S3[S3 private bucket]
 CF -->|/api/* no cache| AP[API Gateway HTTP API]
 U -->|OIDC + PKCE| C[Cognito]
 C -. JWT issuer .-> AP
 AP --> L[Lambda Java 21 / Spring Boot - Monolito modular]
 L --> D[DynamoDB]
 L -. logs and metrics .-> CW[CloudWatch]
 AP -. metrics .-> CW
 GH[GitHub Actions OIDC] --> TF[Terraform / AWS Provider]
 TF -. provision .-> AP
 TF -. provision .-> CF
 TF -. provision .-> L
 TF -. provision .-> D
 TF -. provision .-> C
```

## Backend Java: monolito modular
Decisión confirmada: un único servicio backend, una aplicación Spring Boot, un artefacto Maven y una unidad de despliegue Lambda. Organización package by feature con arquitectura tradicional por capas (Controller, Service, Repository, Model, DTO) dentro de cada módulo; sin puertos/adaptadores hexagonales ni microservicios independientes.

| Módulo | Responsabilidad |
|---|---|
| users | Perfil y alias, identificación del usuario autenticado |
| quizzes | Catálogo, sets y preguntas versionadas |
| attempts | Inicio, temporizador, respuestas, puntuación e historial |
| leaderboard | Mejor resultado por usuario, ranking y paginación |

Las llamadas entre módulos se realizan en memoria mediante sus servicios o interfaces públicas, sin HTTP interno. Cada módulo encapsula sus repositorios y modelos de persistencia; la coordinación transaccional de intentos y ranking se realiza mediante un servicio explícito con DynamoDB TransactWriteItems, preservando las reglas de idempotencia y concurrencia. common contiene únicamente utilidades/configuración transversal; security y lambda son componentes técnicos, no módulos de negocio. No utilizar JPA para DynamoDB; usar AWS SDK Java v2. Spring Modulith queda como opción futura, no dependencia obligatoria. No dividir el backend en servicios independientes sin una nueva decisión de arquitectura.

AWS Serverless Java Container adapta eventos de API Gateway a Spring MVC. Pruebas: JUnit y fixtures del adaptador; integración DynamoDB en AWS. Validar compatibilidad del adaptador y medir cold starts en F01.

## Infraestructura como código: Terraform
Decisión confirmada: Terraform con HCL y provider AWS, sin AWS SAM ni CloudFormation para aprovisionamiento. Propuesta inicial: módulos por capacidad, root modules independientes dev/prod (prod es una demo controlada), versiones compatibles fijadas y .terraform.lock.hcl versionado por root module. Evitar módulos innecesarios hasta tener recursos reutilizables.

- Bootstrap separado: crear bucket S3 privado, cifrado, versionado y con permisos mínimos para estado remoto; migrar estado inicial de forma segura y documentada. Backend S3 con use_lockfile = true; no crear una tabla DynamoDB para locking (mecanismo deprecado). DynamoDB permanece como base de datos de negocio.
- Estados por entorno separados, sin guardar tfstate, planes sensibles, credenciales ni archivos de variables con secretos en Git.
- Terraform aprovisiona S3/OAC/CloudFront, HTTP API, Lambda, IAM, Cognito, DynamoDB, CloudWatch y Budgets. No es un emulador local: compilar y ejecutar pruebas unitarias en GitHub; probar el adaptador con eventos HTTP API v2 y realizar integración en AWS real. Sin emuladores locales.
- Maven genera un artefacto Lambda compatible (JAR/ZIP con dependencias); GitHub Actions compila y prueba antes del plan. Terraform referencia el artefacto y su hash para actualizar Lambda. Frontend Vite: build y sincronización de dist a S3 mediante pipeline; invalidación selectiva de CloudFront. Separar recursos de infraestructura de archivos de aplicación.
- CI/CD: terraform fmt -check, init, validate, plan, revisión y apply del plan aprobado; GitHub Actions OIDC, roles por entorno y aprobación de prod. No ejecutar destroy automáticamente; documentar teardown y conservar el estado necesario.
- Las versiones exactas, separación de módulos y estrategia de artefactos se validarán en F01/F02.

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
| F01 Foundation & CI | Monorepo React + Maven Wrapper, módulos por funcionalidad y capas tradicionales, TypeScript strict, Vitest, JUnit 5/Mockito, Spring Boot, spike Java Container HTTP API v2, Terraform CLI, AWS CLI, Spring Boot local y pruebas con eventos Lambda v2, pruebas unitarias sin servicios AWS, seed, README operativo | Build/test reproducibles en GitHub |
| F02 AWS Foundation & Frontend Delivery | IAM mínimo, tags, AWS Budgets y alertas, S3 privado, OAC, CloudFront, SPA routing, HTTPS, bootstrap del estado remoto S3 y módulos Terraform | Frontend demo accesible por CDN; S3 directo denegado |
| F03 Serverless Backend & Data | HTTP API, health, Spring MVC controllers, adaptador Lambda, services/repositorios por módulo con AWS SDK Java v2, DynamoDB tablas e índices, Jakarta Bean Validation, errores, logs correlacionados | API en AWS; consultas sin Scan en rutas normales |
| F04 Identity & Profile | Cognito, PKCE, JWT authorizer, Spring Security OAuth2 Resource Server, scopes, /mi, perfil, ownership, logout | Acceso válido y 401/403 comprobados |
| F05 Quiz Engine | Catálogo, seed, versiones, iniciar intento, reloj servidor, respuestas, scoring, idempotencia | Flujo completo de quiz funciona; duplicados y expiración probados |
| F06 Leaderboard & UX | Mejor resultado, orden determinista, paginación, historial, navegación, timer y estados de error | MVP end-to-end integrado |
| F07 CI/CD & Quality | Actions, OIDC, npm lint/test/build, Maven verify/package, terraform fmt -check, init, validate, plan revisado y apply dev y promoción manual a prod-demo, smoke tests y rollback | Despliegue repetible sin credenciales estáticas |
| F08 Security, Observability & FinOps | IAM por Lambda, rate limiting, CORS, security headers, PII redaction, logs retención, alarmas, dashboard, X-Ray en componentes compatibles, pruebas de carga, cold starts Java, evaluación SnapStart y memoria Lambda, costos, runbook | Pruebas y evidencia de controles, costos y recuperación |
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

## Estructura objetivo (parcialmente creada)
```
quizarena/
  apps/web/
  apps/api/pom.xml
  apps/api/src/main/java/com/quizarena/
    QuizArenaApplication.java
    users/ (controller, service, repository, model, dto)
    quizzes/ (controller, service, repository, model, dto)
    attempts/ (controller, service, repository, model, dto)
    leaderboard/ (controller, service, repository, model, dto)
    common/ (exception, config)
    security/
    lambda/
  apps/api/src/test/java/com/quizarena/
  packages/contracts/ (OpenAPI, tipos TS generados)
  infra/
    bootstrap/ (bucket de estado y configuración inicial)
    modules/
      frontend/
      backend/
      database/
      identity/
      monitoring/
    environments/
      dev/
      prod/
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
- [ ] F00-T03 C4 C1/C2 y ADRs (monolito modular y capas tradicionales (decisión confirmada), adaptador Java Lambda, Terraform (decisión confirmada), identidad, modelo DynamoDB).
- [ ] F00-T04 access patterns, OpenAPI y modelo de datos.
- [ ] F00-T05 presupuesto, región, amenazas y estrategia de despliegue.

## Referencias
- BettaTech Jornadas Cloud: [Día 1](https://www.youtube.com/watch?v=nCVXVgEI1ng), [Día 2](https://www.youtube.com/watch?v=bmgZZXFJisE), [Día 3](https://www.youtube.com/watch?v=FPxn4taI-6w). Resumen aportado por el usuario; no se verificó el tramo omitido del tercer directo.
- [Terraform S3 backend](https://developer.hashicorp.com/terraform/language/backend/s3)
- [Terraform Lambda and API Gateway](https://developer.hashicorp.com/terraform/tutorials/aws/lambda-api-gateway)
- [AWS Lambda Java](https://docs.aws.amazon.com/lambda/latest/dg/lambda-java.html)
- [AWS Serverless Java Container Spring Boot 3](https://github.com/aws/serverless-java-container/wiki/Quick-start---Spring-Boot4)
- [Spring Boot 4.0.10](https://spring.io/blog/2026/11/20/spring-boot-4-0-10-available-now/)
- [Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart.html)
- [CloudFront OAC](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html)
- [API Gateway JWT authorizers](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-jwt-authorizer.html)
- [Cognito authentication](https://docs.aws.amazon.com/cognito/latest/developerguide/authentication.html)

Infraestructura A03 desplegada en `us-east-2`; ver [evidencia y URL](infra/README.md#evidencia-a03--2026-12-07). Revisar AWS Settings > Billing para cargos reales; el presupuesto configurado solo alerta y no limita gasto.

## Ejecución acelerada (cloud-first)
Ver [plan acelerado](Docs/roadmap-accelerated.md), [costos](Docs/finops/aws-cost-estimate.md) y [decisiones y trade-offs](Docs/adr/ADR-002-cloud-first-and-stack.md). El flujo inicial implementa un catálogo estático y scoring sin persistencia; no constituye el MVP completo ni debe exponerse como aplicación productiva. No usa Cognito, DynamoDB, intentos persistentes, leaderboard ni temporizador de servidor todavía. API pública de demo sin datos privados, pendiente de auth antes de usuarios reales.
- CI: [GitHub Actions](https://github.com/hernanludena/quizarena/actions); compila TypeScript/Vite, prueba Java y produce ZIP Lambda. No hace deploy.
- Spring Boot 4.0.10 reemplaza la propuesta 3.5.x (fin del soporte OSS); adaptador AWS Serverless Java Container 3.0.4. Versiones elegidas para spike; compilaciones CI exitosas y validación runtime inicial en AWS documentada en A03.
- Pruebas unitarias y builds en GitHub. Desarrollo de infraestructura e integración en AWS lab; no LocalStack, SAM ni DynamoDB Local.
- Presupuesto objetivo $5/mes, estimación $0.10–$2/mes con supuestos detallados. No es tope de gasto.

## Evidencia CI — 2026-12-07
- Commit `6fa6086110130dcba21e9cc576ce2e7acd94f685`: frontend y backend con conclusión `success` en [run 47879660169](https://github.com/hernanludena/quizarena/actions/runs/47879660169).
- Artefactos publicados: frontend-dist, backend-lambda (ZIP), frontend-lockfile. Maven verify incluye pruebas unitarias de scoring; el runtime Lambda e integración inicial se verificaron durante A03.
- Pendiente incorporar package-lock.json al repo y cambiar npm install por npm ci; no afirmar builds totalmente reproducibles hasta entonces.
- A02 Terraform implementado y validado; A03 desplegado en AWS. El CI no realiza deploy.

## Evidencia A03 — 2026-12-07
- Aplicación disponible: https://d3e1v6ntqsv69p.cloudfront.net
- CloudFront desplegado; Lambda Java 21 activa y HTTP API en `us-east-2`. Portada y cuatro endpoints funcionales comprobados con HTTP 200; scoring demo respondió 3/3.
- S3 privado con bloqueo público completo y cifrado AES256. Budget mensual de USD 5 para toda la cuenta; revisar Billing, pues un budget no detiene cargos.
- Detalles del apply, seguridad, límites y smoke checks en [infra/README.md](infra/README.md).
- Plan de eliminación completa de A03 (no ejecutado): [infra/TEARDOWN.md](infra/TEARDOWN.md).
- Tabla HCL explicada de los 21 recursos iniciales: [infra/recursos-a03.md](infra/recursos-a03.md).

## Evidencia A02 — 2026-12-07
- Commit `c42c53d7819310d95eb1935fb814cf6ffb05cb47`.
- [Terraform CI 47881354098](https://github.com/hernanludena/quizarena/actions/runs/47881354098): bootstrap y dev exitosos (fmt -check, init -backend=false, validate).
- [React/Java CI 47881353435](https://github.com/hernanludena/quizarena/actions/runs/47881353435): success.
- Validación estática sin credenciales; no se ejecutó plan contra AWS ni apply. Pendientes para A03: lockfiles versionados, acceso temporal AWS, email de alertas, plan revisado, bootstrap, despliegue, smoke tests. No recursos ni gastos generados por esta tarea.

## A04 — DynamoDB y motor de intentos
Código inicial de intentos persistentes, límite de 120 s en servidor, idempotencia por ID, ranking top 20 paginado con GSI, Terraform on-demand y UI de invitado. Ver [ADR-004](Docs/adr/ADR-004-attempts-leaderboard.md). No confundir código con despliegue; verificar CI y aplicar únicamente sobre estado A03 en us-east-2. Cognito sigue pendiente.

## A05 — Seguridad y cierre de construcción
Cognito, JWT authorizer y Spring Security, catálogo DynamoDB, historial paginado y pruebas Playwright de aceptación. Ver [ADR-005](Docs/adr/ADR-005-cognito-security.md) y [runbook A05](Docs/runbooks/A05-acceptance.md). Compilaciones de A04/A05 verificadas; pruebas AWS pendientes; la URL A03 no es todavía la versión autenticada. No publicar usuarios reales antes de verificar controles.

## Evidencia construcción A04/A05 — 2026-12-07
- A04: [React/Java CI 47904472853](https://github.com/hernanludena/quizarena/actions/runs/47904472853) y [Terraform CI 47904472948](https://github.com/hernanludena/quizarena/actions/runs/47904472948), success.
- A05: commit `ba187ad4f76ba2ac890e9c296211729469ff17b2`; [React/Java CI 47905450081](https://github.com/hernanludena/quizarena/actions/runs/47905450081) jobs frontend y backend success; 9 JUnit, 0 fallos, 0 errores. [Terraform CI 47905449922](https://github.com/hernanludena/quizarena/actions/runs/47905449922) success en ambos roots.
- Commit posterior `7707694b627e3f2387637abf02efbbed1a7f1c7b` agrega discovery Playwright a CI; ejecución de ese commit no comprobada aún. Los builds anteriores no validan Cognito, JWT ni transacciones contra AWS real.
- Construcción del laboratorio acelerado implementada, aceptación integral pendiente. A03 es el último despliegue confirmado. OIDC opcional publica solo frontend, necesita proveedor/rol y environment; Terraform manual actualiza Lambda y otros recursos. No se aplicó infraestructura ni se generaron gastos en esta tarea. Los scripts Playwright necesitan usuario confirmado y stack actualizado.

## Diagrama de arquitectura AWS

![Quiz Arena — arquitectura AWS serverless](Docs/architecture/quiz-arena-aws.svg)

[Ver explicación del diagrama](Docs/architecture/quiz-arena-aws.md).
