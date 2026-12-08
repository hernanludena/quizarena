# Perfiles AWS: preguntas y respuestas

Este documento describe los perfiles locales encontrados en `~/.aws/config` y cómo se relacionan con la infraestructura de Quiz Arena. Los nombres y ajustes son configuración local: no son recursos que Terraform cree en AWS.

## ¿Qué es un perfil AWS?

Un perfil es un conjunto con nombre de opciones locales que herramientas compatibles con AWS usan para seleccionar credenciales y valores como la Región. Por ejemplo, `AWS_PROFILE=quizarena-lab` selecciona ese conjunto. El nombre del perfil es una etiqueta elegida localmente; por sí solo no crea ni identifica un usuario o rol IAM.

## ¿Qué hace `delivery-dev-datagrip`?

En la configuración revisada, define `us-east-2` y obtiene credenciales ejecutando el proceso indicado por `credential_process`: `aws configure export-credentials --profile delivery-dev --format process`. En la práctica, reutiliza la cadena de autenticación del perfil `delivery-dev` para entregar credenciales temporales al cliente que las solicita, como DataGrip. No define un rol IAM propio ni permisos independientes.

## ¿Qué hace `quizarena-lab`?

Es el perfil con nombre de laboratorio usado para seleccionar credenciales de AWS y la Región `us-east-2` al trabajar con Quiz Arena. La configuración local apunta a una sesión iniciada con `AccountFullAccessRole`. El nombre `quizarena-lab` no significa que exista un rol IAM con ese nombre: el rol IAM identificado en esa configuración es `AccountFullAccessRole`.

El nombre del perfil facilita distinguir el proyecto en comandos y herramientas; no limita por sí mismo el alcance de los permisos. Los permisos efectivos dependen de la identidad autenticada y de las políticas que AWS evalúa.

## ¿Qué otros perfiles aparecen?

La configuración local revisada enumera:

| Perfil | Configuración visible | Lectura práctica |
| --- | --- | --- |
| `default` | Región `us-east-1`; no se vio una fuente explícita de credenciales en el archivo | Perfil predeterminado; no asumir que representa el proyecto o Región correctos. |
| `zonadevec` | Región `us-east-1`; sesión `AccountFullAccessRole` | Alias local para una sesión AWS; confirmar identidad y proyecto antes de operar. |
| `delivery-dev` | Región `us-east-2`; sesión `AccountFullAccessRole` | Perfil base de desarrollo usado también por `delivery-dev-datagrip`. |
| `delivery-dev-datagrip` | Región `us-east-2`; credenciales solicitadas a `delivery-dev` mediante `credential_process` | Adaptación para herramientas como DataGrip; no es una identidad IAM distinta por sí sola. |
| `delivery-lab-cleanup` | Sesión `AccountFullAccessRole`; no declara Región en su bloque | Perfil con nombre orientado a tareas de limpieza. El nombre no restringe las acciones; la Región efectiva puede venir de otra configuración. |
| `quizarena-lab` | Región `us-east-2`; sesión `AccountFullAccessRole` | Perfil local de trabajo para Quiz Arena. |

La lista refleja solo lo que está escrito en `~/.aws/config`. No prueba que cada perfil pueda autenticarse ahora ni determina por sí sola el proyecto AWS activo.

## ¿Cómo se relacionan perfiles e IAM?

- **Perfil local:** selector de configuración en este equipo.
- **Credenciales/sesión:** prueba temporal de autenticación obtenida por el mecanismo configurado.
- **Identidad IAM:** usuario o rol que AWS reconoce al recibir una solicitud. La sesión puede asumir un rol IAM.
- **Políticas IAM y controles del proyecto:** determinan qué acciones se permiten; el nombre del perfil no concede ni recorta permisos.

Por tanto, `delivery-dev-datagrip` y `quizarena-lab` son nombres de perfiles, mientras que `AccountFullAccessRole` es el nombre de rol que figura en la referencia de sesión de la configuración local. Eso no demuestra que ambos perfiles tengan permisos idénticos en toda situación: la identidad efectiva debe comprobarse en una sesión válida, y las políticas y controles del proyecto también influyen.

## ¿Terraform usa automáticamente `quizarena-lab`?

El provider AWS de `infra/environments/dev` toma la Región de la variable `aws_region`; Terraform obtiene credenciales mediante la cadena de credenciales estándar del SDK. Si se configura `AWS_PROFILE`, esa variable selecciona el perfil para el proceso. Antes de `plan` o `apply`, hay que revisar el perfil efectivo, la identidad y la Región asignada al proyecto AWS (`us-east-2` en la configuración/documentación actual).

## ¿Cómo confirmo qué identidad está activa?

Usa el método de identidad de solo lectura disponible en AWS MCP o en la consola AWS para revisar la identidad STS efectiva, junto con el proyecto y la Región seleccionada. No infieras la identidad a partir del nombre `AWS_PROFILE`. Esta revisión debe hacerse antes de operaciones que creen, cambien o eliminen recursos.

## ¿Por qué hay varios perfiles?

Los nombres separan contextos de trabajo y adaptan clientes distintos. Por ejemplo, DataGrip necesita consumir credenciales de forma compatible con `credential_process`, mientras que el laboratorio de Quiz Arena tiene un alias propio. Tener perfiles separados ayuda a evitar seleccionar el contexto equivocado, pero no constituye una barrera de seguridad: esa barrera depende de las credenciales, políticas IAM y controles del proyecto AWS.

## Precaución con perfiles de limpieza

`delivery-lab-cleanup` es solo un nombre descriptivo local. No garantiza que el perfil solo pueda borrar recursos de Delivery, ni que tenga una Región segura. Antes de cualquier limpieza, confirma identidad, proyecto, Región, alcance del plan y recursos afectados.
