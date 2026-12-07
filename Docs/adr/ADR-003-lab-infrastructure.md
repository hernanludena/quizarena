# ADR-003 — Infraestructura lab, seguridad y costos
Fecha 2026-12-07. A02 implementado; decisiones técnicas de implementación sujetas a validación A03.
| Decisión | Alternativa | Trade-off |
|---|---|---|
| Bootstrap separado + S3 locking | Estado local solamente / DynamoDB locking | Estado remoto seguro; bootstrap requiere proteger su propio estado |
| CloudFront OAC + S3 privado | S3 público | Mayor seguridad; configuración adicional |
| Mismo dominio /api/* sin caché | API separada con CORS | Simplicidad frontend; gestión de headers de origen |
| HTTP API payload 2.0 y rutas explícitas | REST API / proxy ANY | Menor costo y superficie; registrar cada ruta |
| API directa pública solo para demo | API privada o Cognito inmediato | Validar rápido; bypass CDN posible, prohibido para datos reales sin auth |
| Lambda 2 GB x86 y concurrencia 2 | Provisioned concurrency | Control de consumo; posibles 429 y cold starts |
| Budget $5 de cuenta con alertas $1/3/5 | Filtrar por tags | Alerta desde inicio; incluye otros proyectos y no bloquea gastos |
| Logs 7 días | Retención indefinida | Menor costo; historial limitado |
| CI estática sin credenciales | Plan/apply automático | Seguridad inicial; plan real pendiente |
No AWS apply. DynamoDB/Cognito y OIDC se reservan para los bloques siguientes. Ver infra/README.md.
