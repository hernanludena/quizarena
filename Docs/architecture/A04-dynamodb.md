# A04 access patterns y smoke tests
| Operación | Acceso |
|---|---|
| Crear intento | TransactWrite Put ATTEMPT#id y LOCK#set |
| Recuperar intento | GetItem consistente por guest hash + id |
| Finalizar | TransactWrite Update intento + Delete lock + Put ranking condicional si mejora |
| Mejor marca | GetItem consistente setId + guestId |
| Top 20 | Query GSI ranking, scanIndexForward true |
| Siguiente página | Query ExclusiveStartKey del cursor |

Después de CI exitoso: descargar nuevo ZIP y dist de la misma ejecución, conservar terraform.tfvars/backend.hcl del despliegue anterior en us-east-2, cambiar lambda_zip_path, terraform plan. Esperar 2 tablas nuevas, 1 IAM policy y 4 rutas nuevas, actualización de Lambda; no reemplazos ni destroy. Revisar antes de apply y publicar dist con runbook. No aplicar desde GitHub CI.

Smoke manual (URL del stack):
1. TOKEN y ID = UUID aleatorios (uuidgen | tr '[:upper:]' '[:lower:]'); POST /api/attempts header X-Quiz-Guest: TOKEN, body {"attemptId":"ID","setId":"aws-basics"}; verificar STARTED y 120s.
2. Repetir start mismo ID: misma fecha. Otro ID antes de vencimiento: 409.
3. GET /api/attempts/ID mismo token: 200; token diferente: 404.
4. POST /api/attempts/ID/submit {"answers":{"q1":1,"q2":0,"q3":2}} mismo token: 3/3, COMPLETED; repetir: mismo resultado.
5. GET /api/leaderboard?setId=aws-basics: Guest y resultado, refrescar si GSI aún no visible. Repetir con peor puntuación: no reduce mejor marca.
6. Nuevo intento, esperar deadline, submit: 409; nuevo ID permitido. Probar concurrencia y confirmar logs sin tokens. No exponer datos personales.
7. Revisar costos DynamoDB, métricas, latencia y throttling. Pruebas AWS no ejecutadas en CI.
