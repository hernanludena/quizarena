# Logs y latencia de Quiz Arena en CloudWatch

Guía introductoria para entender los log groups, log streams y eventos que aparecen en la consola de AWS para Quiz Arena.

## La jerarquía

```mermaid
flowchart TD
  CW[CloudWatch Logs]
  LG1[Log group<br/>/aws/lambda/quizarena-lab]
  LG2[Log group<br/>/aws/apigateway/quizarena-lab]
  LS1[Log stream de Lambda]
  LS2[Log stream de API Gateway]
  E1[Eventos: START, END, REPORT<br/>y mensajes de la aplicación]
  E2[Eventos JSON: ruta, status,<br/>requestId, latency, responseLength]

  CW --> LG1
  CW --> LG2
  LG1 --> LS1 --> E1
  LG2 --> LS2 --> E2
```

- **Log group:** carpeta lógica que reúne logs de un recurso o servicio relacionado. En esta configuración hay un grupo para Lambda y otro para API Gateway.
- **Log stream:** secuencia ordenada de eventos dentro de un grupo. Su nombre lo asigna el servicio; no es un archivo `.log` ni tiene extensión `.stream`.
- **Log event:** entrada individual con hora y mensaje. En la consola, cada fila de la tabla “Log events” corresponde a un evento. Un evento puede ser texto o JSON.

## Qué registra cada grupo

| Log group | Qué contiene en Quiz Arena | Ejemplo visible |
|---|---|---|
| `/aws/lambda/quizarena-lab` | Mensajes de ejecución de la función Lambda y los registros que escriba la aplicación. Lambda también emite registros de ciclo de ejecución como `START`, `END` y `REPORT`. | En un evento `REPORT` puede aparecer `Duration`, la duración de la ejecución de Lambda. |
| `/aws/apigateway/quizarena-lab` | Access logs: un registro por solicitud que atiende el stage de la API. | JSON con `requestId`, `routeKey`, `status`, `responseLength` y `latency`. |

En la consola mostrada el 8 de diciembre de 2026 aparecían estos dos grupos, cada uno con retención de **1 semana**. El código también fija siete días en Terraform.

## Qué significa `latency`

`latency` es el tiempo de respuesta que API Gateway registra para la solicitud. En esta API se alimenta con `$context.responseLatency`. Incluye la latencia de integración y el procesamiento de API Gateway; por eso no es necesariamente igual a `Duration` en el log de Lambda.

La captura de la consola mostró eventos como estos:

```json
{"latency":"32","requestId":"...","responseLength":"37","routeKey":"GET /api/health","status":"200"}
{"latency":"193","requestId":"...","responseLength":"395","routeKey":"GET /api/sets","status":"200"}
{"latency":"97","requestId":"...","responseLength":"102","routeKey":"GET /api/leaderboard","status":"200"}
```

Los valores `32`, `193` y `97` son milisegundos. Se ven como texto (`"193"`) porque la línea JSON del log representa los valores de contexto de API Gateway como cadenas.

También aparecieron solicitudes `401` con `latency` igual a `0`. Eso muestra el valor que quedó registrado para esas solicitudes no autorizadas; por sí solo no permite concluir que una ejecución de Lambda haya durado cero. Para confirmar si Lambda se invocó, se puede buscar el mismo `requestId` o la hora correspondiente en el log group de Lambda.

### `latency` de API Gateway y `Duration` de Lambda

| Campo | Dónde verlo | Qué mide |
|---|---|---|
| `latency` (`$context.responseLatency`) | `/aws/apigateway/quizarena-lab` | Tiempo de respuesta que registra API Gateway para la solicitud, incluyendo integración y trabajo propio del gateway. |
| `Duration` | `/aws/lambda/quizarena-lab`, evento `REPORT` | Duración reportada de la ejecución de la función Lambda. |

Son mediciones de capas distintas. Una solicitud puede tener validación/autorización en API Gateway, integración, ejecución de Lambda y otros tiempos de procesamiento; por eso no conviene tratar ambos valores como sinónimos.

## ¿Dónde se configura la latencia?

La aplicación no calcula ni escribe el campo `latency`. Se configura en el **access log format del stage HTTP API de API Gateway**, en Terraform, dentro de `aws_apigatewayv2_stage.default`:

```hcl
access_log_settings {
  destination_arn = aws_cloudwatch_log_group.api.arn
  format = jsonencode({
    requestId      = "$context.requestId"
    routeKey       = "$context.routeKey"
    status         = "$context.status"
    responseLength = "$context.responseLength"
    latency        = "$context.responseLatency"
  })
}
```

Terraform configura dos cosas conectadas:

1. El log group `/aws/apigateway/quizarena-lab` como destino (`destination_arn`).
2. El formato JSON con campos que API Gateway completa para cada solicitud. `latency` usa la variable de contexto `$context.responseLatency`.

La definición completa está en [infra/modules/backend/main.tf](../infra/modules/backend/main.tf), bloque `aws_apigatewayv2_stage.default` y recurso `aws_cloudwatch_log_group.api`. El grupo de Lambda y su retención están definidos en el mismo módulo.

## Cómo verlo en la consola web

1. Abre **CloudWatch → Logs → Log groups** en la Región `us-east-2`.
2. Selecciona `/aws/apigateway/quizarena-lab`.
3. Abre un log stream reciente.
4. Cada fila en **Log events** es una solicitud registrada. El mensaje JSON incluye `latency`, `routeKey` y `status`.
5. Para comparar con Lambda, abre `/aws/lambda/quizarena-lab`, luego un stream y revisa los eventos `REPORT` y `Duration`.

La lista de streams muestra su nombre y la hora del último evento. En la captura compartida del grupo de API Gateway se veían 13 streams; al abrir uno, los eventos se mostraron como líneas JSON y se pudieron filtrar buscando `latency`.

## Fuentes y alcance

- Evidencia del proyecto: [infra/modules/backend/main.tf](../infra/modules/backend/main.tf).
- Observaciones de consola: capturas compartidas en esta conversación, tomadas el 8 de diciembre de 2026.
- AWS, [Configure logging for HTTP APIs in API Gateway](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-logging.html).
- AWS, [Variables for access logging for API Gateway](https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-variables-for-access-logging.html), define `$context.responseLatency` como la latencia de respuesta en milisegundos.
- AWS, [CloudWatch Logs concepts](https://docs.aws.amazon.com/AmazonCloudWatch/latest/logs/CloudWatchLogsConcepts.html).
- AWS, [API Gateway latency metrics](https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-metrics-and-dimensions.html).
