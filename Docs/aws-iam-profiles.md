# Perfiles, identidades IAM y permisos de Quiz Arena

**Fecha de revisión:** 2026-12-08
**Alcance:** configuración local, código Terraform/workflows, metadatos de estado y consultas IAM de solo lectura realizadas tras renovar la sesión AWS.

## Resumen ejecutivo

- En `~/.aws/config` aparecen seis perfiles: `default`, `zonadevec`, `delivery-dev`, `delivery-dev-datagrip`, `delivery-lab-cleanup` y `quizarena-lab`.
- `delivery-dev` y `quizarena-lab` tienen la misma referencia SSO cacheada: cuenta `761044160779`, rol asumido `AccountFullAccessRole` y sesión `b4a824a8-c081-70f5-1153-50769916ac10`. Esto prueba configuración equivalente observada en el archivo, no que la sesión siga vigente.
- `delivery-dev-datagrip` ejecuta `aws configure export-credentials --profile delivery-dev --format process`; deriva credenciales de `delivery-dev`, no declara otra identidad.
- Terraform usa el provider AWS con `var.aws_region` (por defecto `us-east-2`). El metadata local de `.terraform/terraform.tfstate` apunta al backend S3 `quizarena-tfstate-761044160779-us-east-2`, llave `quizarena/lab/terraform.tfstate`, región `us-east-2`; no fija un perfil. En las notas históricas del despliegue A03 se registra el uso de `delivery-dev-datagrip`. No se pudo verificar la identidad actual de Terraform.
- El único rol IAM de aplicación explícitamente implementado en el módulo es `quizarena-lab-lambda`. Tiene una política inline para DynamoDB y otra para escribir en su grupo CloudWatch Logs. El servicio Lambda lo asume.
- El rol GitHub OIDC `quizarena-lab-github-frontend` es opcional: Terraform lo crea solo si `github_oidc_provider_arn` no es null. Esa variable tiene default null. La configuración de workflow está presente, pero no se halló evidencia de que el rol/proveedor existan en AWS ni que el workflow haya corrido exitosamente.
- La sesión renovada confirma que no hay usuarios IAM (`list-users` devolvió una lista vacía) y que actualmente existen 18 roles IAM. El único rol Quiz Arena encontrado en AWS es `quizarena-lab-lambda`.
- El rol `quizarena-lab-lambda` existe desde `2026-12-07T19:26:36Z`, coincide con el recurso Terraform y tiene exactamente las dos políticas inline esperadas. El rol GitHub `quizarena-lab-github-frontend` no existe en IAM y `list-open-id-connect-providers` está vacío.
- CloudTrail confirma que `quizarena-lab-lambda` fue creado por Terraform bajo la sesión `AccountFullAccessRole`; también muestra que los cinco roles `cdk-hnb659fds-*` se crearon por CloudFormation bajo esa sesión. Estos cinco son roles de bootstrap CDK de la cuenta/Región, no roles de la aplicación Quiz Arena.

## Perfiles AWS locales

Se enumeraron secciones de `~/.aws/config` sin leer ni imprimir claves, tokens o access keys. La única sección de `~/.aws/credentials` era `default`; sus valores sensibles no se inspeccionaron.

| Perfil | Configuración comprobada | Identidad que puede afirmarse |
|---|---|---|
| `default` | Región `us-east-1`; hay una sección `default` en credentials | No determinable por configuración no secreta. `sts get-caller-identity` devolvió `InvalidClientTokenId`. |
| `zonadevec` | Región `us-east-1`; login session apunta a cuenta `761044160779`, rol `AccountFullAccessRole` | Configurada para esa sesión; el intento inicial antes de renovarla falló por expiración. |
| `delivery-dev` | Región `us-east-2`; mismo login session/ARN que `zonadevec` | STS verificado después de renovar: `AccountFullAccessRole`, cuenta `761044160779`. |
| `delivery-dev-datagrip` | Región `us-east-2`; `credential_process` exporta credenciales de `delivery-dev` | Hereda la identidad de `delivery-dev`; el primer intento falló antes de renovar. La llamada STS posterior se hizo explícitamente con `delivery-dev`. |
| `delivery-lab-cleanup` | Login session apunta a la misma cuenta/rol/sesión; no define región | Configurada con el mismo identificador de sesión; región puede venir del entorno/cliente. El intento inicial fue antes de renovar. |
| `quizarena-lab` | Región `us-east-2`; misma login session/ARN de `zonadevec` | Configurada con la misma sesión; STS se verificó con `delivery-dev` después de renovar, no llamando directamente este alias. |

### ¿`delivery-dev-datagrip` y `quizarena-lab` son la misma identidad?

La configuración observada indica que sí: el primero obtiene credenciales desde `delivery-dev`, y `delivery-dev` y `quizarena-lab` contienen el mismo `login_session` de `AccountFullAccessRole` en la cuenta `761044160779`. Tras renovar `delivery-dev`, STS confirmó ese ARN; no se consultó cada alias por separado. Los perfiles son nombres/configuraciones locales; no crean por sí mismos usuarios o roles AWS.

El perfil `delivery-dev-datagrip` probablemente se creó para que DataGrip obtuviera credenciales exportables a través de `credential_process`; es una inferencia del nombre y del comando configurado, no evidencia sobre la fecha o autor de creación.

## Identidades IAM y procedencia

### Lo que muestra Terraform

- `infra/modules/backend/main.tf` declara `aws_iam_role.lambda`, llamado `quizarena-lab-lambda`, con principal de servicio `lambda.amazonaws.com` y acción `sts:AssumeRole`.
- En ese mismo archivo se declaran políticas inline `write-own-logs` y `quizarena-data`.
- `infra/environments/dev/oidc.tf` declara condicionalmente el rol `quizarena-lab-github-frontend` y su política inline `publish-only`.
- No aparece ningún recurso `aws_iam_user` ni declaración de usuario humano en Terraform.
- No aparece la creación del proveedor OIDC en este repositorio: el ARN del proveedor se describe como existente y se recibe como variable.

Que Terraform declare un recurso no demuestra por sí solo que se creó exitosamente ni cuándo. En este caso, la consulta CloudTrail de abajo aporta evidencia de creación para `quizarena-lab-lambda`; no se encontró ningún otro rol de la aplicación Quiz Arena.

### Inventario vivo y creación previa

Tras renovar sesión, `iam list-users` devolvió `Users: []`. La consulta `iam list-roles` devolvió 18 roles, listados más abajo. No se debe inferir acceso Root a partir de estos perfiles: STS confirmó una sesión de rol asumido, no Root.

La fecha de creación sola no identifica al creador, pero CloudTrail conserva evidencia directa de los eventos `CreateRole` dentro de su ventana consultable. `quizarena-lab-lambda` coincide con `aws_iam_role.lambda`, y CloudTrail registra Terraform 1.12.2 / AWS provider 6.64.0 bajo la sesión `AccountFullAccessRole`. Es evidencia concluyente de que ese rol de Quiz Arena fue creado por Terraform.

Los cinco roles `cdk-hnb659fds-*` se crearon el 1 de noviembre de 2026 mediante CloudFormation, usando la misma sesión `AccountFullAccessRole`. Son roles de bootstrap CDK para esa cuenta y Región; no forman parte del stack Terraform de Quiz Arena ni de sus permisos Lambda. El evento CloudTrail demuestra qué principal autorizó la operación y qué servicio ejecutó `CreateRole`, pero no identifica a una persona física detrás de la sesión.

Los roles de path `/managed/` fueron creados por el servicio de administración de la cuenta (CloudTrail: `account.amazonaws.com` y sesión `ManagedAccountAdmin`). Los de path `/aws-service-role/` son service-linked roles de servicios AWS. Estos sí son administrados por AWS. Los roles con prefijo CDK no son roles AWS genéricos, aunque sean compartidos a nivel de cuenta para despliegues.

### Roles IAM actuales consultados en AWS

Cuenta `761044160779`; consulta global IAM realizada con `delivery-dev` el 2026-12-08. IAM es un servicio global, así que la lista no se limita a `us-east-2`.

| Rol | Clasificación por path/nombre | Creación reportada |
|---|---|---|
| `AccountFullAccessRole` | Rol administrado del proyecto (`/managed/`); rol de sesión humana confirmado por STS | 2026-10-24 06:03:51 UTC |
| `AWSManagedAccountManagementAccessRole` | Rol administrado del proyecto (`/managed/`) | 2026-10-24 06:03:51 UTC |
| `AWSManagedAdvancedFeaturesActivationRole` | Rol administrado del proyecto (`/managed/`) | 2026-10-24 06:03:51 UTC |
| `AWSServiceRoleForAPIGateway` | Service-linked role de API Gateway | 2026-11-01 18:08:11 UTC |
| `AWSServiceRoleForAwsUserNotifications` | Service-linked role de AWS User Notifications | 2026-11-01 01:08:49 UTC |
| `AWSServiceRoleForBudgetsSpendLimitMember` | Service-linked role de Budgets spend limits | 2026-10-24 06:03:51 UTC |
| `AWSServiceRoleForIAMRoleManager` | Service-linked role de IAM Role Manager | 2026-10-24 06:03:51 UTC |
| `AWSServiceRoleForNotificationsContactAssociations` | Service-linked role de notificaciones/contact associations | 2026-11-18 16:54:16 UTC |
| `AWSServiceRoleForOrganizations` | Service-linked role de Organizations | 2026-10-24 06:03:51 UTC |
| `AWSServiceRoleForResourceExplorer` | Service-linked role de Resource Explorer | 2026-11-01 18:19:04 UTC |
| `AWSServiceRoleForSupport` | Service-linked role de Support | 2026-10-24 06:03:31 UTC |
| `AWSServiceRoleForTrustedAdvisor` | Service-linked role de Trusted Advisor | 2026-10-24 06:03:31 UTC |
| `cdk-hnb659fds-cfn-exec-role-761044160779-us-east-2` | Bootstrap CDK de cuenta/Región; creado por CloudFormation bajo `AccountFullAccessRole` | 2026-11-01 18:06:32 UTC |
| `cdk-hnb659fds-deploy-role-761044160779-us-east-2` | Bootstrap CDK de cuenta/Región; creado por CloudFormation bajo `AccountFullAccessRole` | 2026-11-01 18:06:51 UTC |
| `cdk-hnb659fds-file-publishing-role-761044160779-us-east-2` | Bootstrap CDK de cuenta/Región; creado por CloudFormation bajo `AccountFullAccessRole` | 2026-11-01 18:06:32 UTC |
| `cdk-hnb659fds-image-publishing-role-761044160779-us-east-2` | Bootstrap CDK de cuenta/Región; creado por CloudFormation bajo `AccountFullAccessRole` | 2026-11-01 18:06:32 UTC |
| `cdk-hnb659fds-lookup-role-761044160779-us-east-2` | Bootstrap CDK de cuenta/Región; creado por CloudFormation bajo `AccountFullAccessRole` | 2026-11-01 18:06:32 UTC |
| `quizarena-lab-lambda` | Rol de ejecución Lambda de Quiz Arena; coincide con Terraform | 2026-12-07 19:26:36 UTC |

No existe `quizarena-lab-github-frontend` (`iam get-role` devolvió `NoSuchEntity`) y la cuenta no tiene proveedores OIDC IAM (`list-open-id-connect-providers` devolvió una lista vacía). Por tanto, la integración OIDC está en código pero aún no está creada en AWS.

### Evidencia de creación en CloudTrail

Se consultó Event History para `CreateRole`, `CreateServiceLinkedRole` y `CreateOpenIDConnectProvider` en `us-east-1` y `us-east-2`, en la ventana disponible de 90 días. Los eventos IAM aparecieron en `us-east-1`.

| Fecha UTC | Rol/recurso | Principal que autorizó | Servicio/cliente observado | Conclusión |
|---|---|---|---|---|
| 2026-12-07 19:26:36 | `quizarena-lab-lambda` | Sesión asumida `AccountFullAccessRole` | Terraform 1.12.2, provider AWS 6.64.0 | Rol de Quiz Arena creado por Terraform. |
| 2026-11-01 18:06:32–18:06:51 | Los cinco roles `cdk-hnb659fds-*` listados arriba | Sesión asumida `AccountFullAccessRole` | CloudFormation | Bootstrap CDK; no pertenece al stack Quiz Arena. |
| 2026-11-01 18:08:11–18:08:12 | `delivery-dev-WorkerFunctionServiceRole...` y `delivery-dev-ApiFunctionServiceRole...` | Rol `cdk-hnb659fds-cfn-exec-role-...` asumido por CloudFormation | CloudFormation | Roles de funciones de la aplicación `delivery-dev`, no Quiz Arena; ambos se eliminaron el 2026-12-07. No están en el inventario actual. |
| 2026-10-24 06:03:51 | Tres roles `/managed/` | Sesión `ManagedAccountAdmin` | `account.amazonaws.com` | Creados automáticamente al configurar/administrar la cuenta, no por el proyecto Quiz Arena. |

No apareció evento exitoso `CreateOpenIDConnectProvider`. CloudTrail mostró un intento de `CreateServiceLinkedRole` de API Gateway el 2026-12-07 con `InvalidInputException`; ese intento no creó otro rol.

## Roles y permisos de Quiz Arena

### Rol de ejecución de Lambda: `quizarena-lab-lambda`

Lambda configura `role = aws_iam_role.lambda.arn`. Su trust policy permite que el servicio `lambda.amazonaws.com` lo asuma mediante `sts:AssumeRole`.

| Política inline | Acciones | Recursos autorizados por HCL |
|---|---|---|
| `write-own-logs` | `logs:CreateLogStream`, `logs:PutLogEvents` | ARN del grupo `/aws/lambda/quizarena-lab` seguido de `:*`. El grupo tiene retención de siete días y se crea en el mismo módulo. |
| `quizarena-data` | `dynamodb:GetItem`, `PutItem`, `UpdateItem`, `DeleteItem` | Tabla de intentos y tabla de leaderboard. |
| `quizarena-data` | `dynamodb:GetItem` | Tabla de catálogo. |
| `quizarena-data` | `dynamodb:Query` | Tabla de intentos, tabla de catálogo e índice `ranking` de leaderboard. |

El backend de API Gateway invoca Lambda mediante permiso de recurso `lambda:InvokeFunction` limitado al ARN de ejecución de esta API y rutas `/api/*`; este permiso de recurso no es una política de identidad IAM del rol.

**Evaluación de mínimo privilegio:** el patrón es razonablemente acotado por acción, tabla e índice. No usa `Resource: "*"` en estas políticas. Para los logs, Terraform limita a un grupo concreto. La revisión es estática: no incluye permisos heredados, SCP/RCP, boundary, session policy, estado efectivo ni evaluación de IAM Access Analyzer; por ello no certifica el permiso efectivo ni que cada acción sea estrictamente necesaria.

### GitHub Actions mediante OIDC

El workflow `.github/workflows/publish-frontend.yml` solicita `id-token: write` y usa `aws-actions/configure-aws-credentials@v4` con el ARN almacenado en `vars.AWS_FRONTEND_ROLE_ARN`, Región `us-east-2`. GitHub emite un token OIDC; la acción intercambia ese token con AWS STS usando `AssumeRoleWithWebIdentity` y recibe credenciales temporales del rol.

La trust policy definida en `infra/environments/dev/oidc.tf` exige:

- Audience (`aud`) igual a `sts.amazonaws.com`.
- Subject (`sub`) igual a `repo:hernanludena/quizarena:environment:aws-lab`.
- Proveedor federado cuyo ARN llega por variable.

La política `publish-only` permite listar/consultar ubicación del bucket frontend, subir/leer solo `assets/*` e `index.html`, e invalidar solo la distribución CloudFront indicada. El workflow limita la ejecución a `main`, usa Environment `aws-lab`, exige un run CI exitoso del mismo SHA y no borra objetos.

**Estado actual AWS:** HCL y workflow presentes, pero IAM confirma que el rol y proveedor OIDC no existen. La variable por defecto es `null`, así que el rol condicional no se crea con valores por defecto. No se verificó el valor de variables de GitHub ni ejecuciones del workflow. La política definida parece limitada al objetivo de publicación si el bucket y distribución reales coinciden; no está aplicada.

### Identidad que ejecuta Terraform

El bloque provider no fija `profile`, `assume_role` ni credenciales; toma la identidad que AWS SDK/CLI resuelve en el entorno de ejecución. Las notas del despliegue A03 señalan que se usó `delivery-dev-datagrip`, cuyo proceso obtiene credenciales de `delivery-dev`. El backend Terraform tampoco fija perfil en su metadata local. Por tanto:

- **Evidencia histórica:** Terraform se ejecutó con `delivery-dev-datagrip` en A03.
- **Configuración local actual:** ese perfil delega en `delivery-dev`, perfil que apunta a `AccountFullAccessRole` en la cuenta `761044160779`.
- **No verificado:** identidad que usaría Terraform ahora; requeriría reautenticar y consultar `aws sts get-caller-identity --profile delivery-dev-datagrip`.

## Glosario para desarrolladores junior

| Término | Explicación sencilla | Ejemplo en este proyecto |
|---|---|---|
| Root User | Identidad propietaria inicial de una cuenta AWS, con control amplio. No es un rol ni un perfil CLI. Conviene reservarla para tareas que la requieran. | No hay evidencia de que Terraform o estos perfiles usen Root. |
| IAM User | Identidad IAM de larga duración que puede tener contraseña o claves. | Terraform no declara usuarios IAM; la existencia en la cuenta no se pudo consultar. |
| IAM Role | Identidad asumible temporalmente por un servicio o usuario federado; sus permisos provienen de políticas. | Lambda asume `quizarena-lab-lambda`; GitHub está diseñado para asumir el rol frontend por OIDC. |
| IAM Policy | Documento con reglas de `Allow`/`Deny`, acciones y recursos, adjunto a una identidad o recurso. | `quizarena-data`, `write-own-logs` y `publish-only`. |
| AWS Profile | Alias local del cliente AWS que determina configuración como Región, fuente de credenciales y, opcionalmente, rol/SSO. No es una identidad AWS. | `quizarena-lab` y `delivery-dev-datagrip`. |
| ARN | Nombre global estructurado para identificar un recurso AWS, con partición, servicio, Región/cuenta cuando aplique y recurso. | ARN de rol, tabla DynamoDB y distribución. |
| STS | Security Token Service: servicio que entrega credenciales temporales al asumir un rol. | `AssumeRole` para Lambda; `AssumeRoleWithWebIdentity` para GitHub. |
| OIDC | Protocolo de identidad federada donde un proveedor emite tokens verificables para otra plataforma. | GitHub Actions presenta un token OIDC a STS; no necesita guardar access keys AWS permanentes. |

## Diagrama de relaciones verificadas en código/configuración

```mermaid
flowchart LR
  PC[Computadora local]
  P1[Perfil delivery-dev]
  P2[Perfil delivery-dev-datagrip]
  P3[Perfil quizarena-lab]
  SSO[Sesión SSO cacheada\nAccountFullAccessRole]
  TF[Terraform]
  AWS[AWS IAM / STS]
  GH[GitHub Actions\nEnvironment aws-lab]
  OIDC[Token OIDC de GitHub]
  GR[Rol quizarena-lab-github-frontend\ncondicional en Terraform]
  L[Lambda quizarena-lab]
  LR[Rol quizarena-lab-lambda]
  DDB[(DynamoDB\nattempts / leaderboard / catalog)]
  CW[CloudWatch Logs]

  PC --> P1
  PC --> P2
  PC --> P3
  P2 -->|credential_process usa| P1
  P1 -->|misma sesión configurada| SSO
  P3 -->|misma sesión configurada| SSO
  P2 -->|históricamente usada| TF
  TF -->|provider AWS: recursos| AWS
  GH --> OIDC
  OIDC -->|AssumeRoleWithWebIdentity vía STS| GR
  GR -->|publica objetos e invalida CDN| AWS
  AWS -->|asume rol de ejecución| LR
  L --> LR
  LR -->|acciones limitadas por HCL| DDB
  LR -->|escribe en grupo propio| CW
```

El enlace de Terraform con la sesión está respaldado por notas históricas; no representa una consulta exitosa de la sesión actual. La existencia real del rol GitHub es condicional y no se verificó en AWS.

## Comandos de consulta usados y resultados

| Comando/consulta | Resultado |
|---|---|
| Lectura estructurada de nombres y campos no secretos de `~/.aws/config` y nombres de secciones en `~/.aws/credentials` | Seis perfiles; valores de credenciales no leídos ni mostrados. |
| `aws sts get-caller-identity --profile <perfil>` para cada uno de los seis perfiles (intentos iniciales) | `default`: `InvalidClientTokenId`; los otros cinco: sesión expirada/reautenticación requerida. Esos intentos fueron anteriores al login exitoso descrito abajo. |
| `aws login --profile delivery-dev` | Renovó la sesión usando autenticación de consola. CLI informó que actualizó el perfil con credenciales para `AccountFullAccessRole`. No se mostraron secretos. |
| `aws sts get-caller-identity --profile delivery-dev --region us-east-2` | Cuenta `761044160779`; ARN `arn:aws:sts::761044160779:assumed-role/AccountFullAccessRole/b4a824a8-c081-70f5-1153-50769916ac10`. |
| `aws iam list-users --profile delivery-dev` | `Users: []`. No hay IAM Users en esta cuenta. |
| `aws iam list-roles --profile delivery-dev` | 18 roles; nombres y fechas de creación en la tabla anterior. |
| `aws iam get-role` y `list-role-policies` para `quizarena-lab-lambda` | Trust de `lambda.amazonaws.com`; dos políticas inline; sin managed policies adjuntas ni permissions boundary. |
| `aws iam get-role-policy` para ambas políticas Lambda | Política DynamoDB autoriza solo tablas attempts, leaderboard, catálogo y el índice `ranking`; política Logs autoriza solo el grupo `/aws/lambda/quizarena-lab`. |
| `aws iam list-open-id-connect-providers` | Lista vacía. |
| `aws iam get-role --role-name quizarena-lab-github-frontend` | `NoSuchEntity`; el rol OIDC no existe actualmente. |
| `cloudtrail LookupEvents` por `CreateRole`, `CreateServiceLinkedRole`, `CreateOpenIDConnectProvider` (us-east-1/us-east-2; últimos 90 días) | Atribuyó creación Terraform del rol Quiz Arena; creación CloudFormation de roles CDK y delivery-dev; roles administrados por AWS; sin proveedor OIDC creado. |
| `cloudtrail LookupEvents` por `DeleteRole` y `DeleteServiceLinkedRole` (us-east-1/us-east-2; últimos 90 días) | Confirmó eliminación de los dos roles de función `delivery-dev` el 2026-12-07; no hay eliminación de roles CDK o del rol Lambda en el período. |
| `python3` sobre metadata `infra/environments/dev/.terraform/terraform.tfstate` | Backend S3 `quizarena-tfstate-761044160779-us-east-2`, llave `quizarena/lab/terraform.tfstate`, Región `us-east-2`; el metadata no asigna un perfil. |
| `rg` sobre módulos, workflows y documentación Terraform | Localizó rol Lambda y sus políticas, rol OIDC opcional, workflow GitHub y evidencia histórica. |
| `rg --files | rg -i '\.html$|\.htm$'` | Solo `apps/web/index.html`, que es el frontend, no documentación HTML consolidada. |

No se ejecutaron `apply`, `destroy`, ni operaciones AWS de escritura. Las lecturas IAM se ejecutaron luego de la renovación de sesión.

## Hechos, inferencias y pendientes

**Hechos verificados localmente y en AWS:** archivos de configuración no secretos, HCL, workflows, metadatos locales de backend, identidad STS, lista IAM de usuarios/roles, trust/políticas del rol Lambda y ausencia del rol/proveedor OIDC.

**Inferencias explícitas:** el nombre `delivery-dev-datagrip` y su `credential_process` sugieren uso desde DataGrip; los archivos no dicen cuándo ni quién creó el perfil. La equivalencia se basa en delegación a `delivery-dev` y una referencia idéntica de sesión en `delivery-dev`/`quizarena-lab`; STS se confirmó usando `delivery-dev`.

**Limitación restante:** CloudTrail Event History solo permitió afirmar eventos de los últimos 90 días. Para roles anteriores a esa ventana, el autor requeriría logs históricos de un trail almacenado en S3 u otra fuente de auditoría. La revisión actual identificó principal/servicio que ejecutó la llamada, pero no la persona física que inició cada sesión.

## Fuentes del repositorio

- `infra/environments/dev/main.tf`
- `infra/environments/dev/oidc.tf`
- `infra/modules/backend/main.tf`
- `infra/modules/database/main.tf` y `catalog.tf`
- `.github/workflows/publish-frontend.yml`
- `infra/README.md` (evidencia histórica A02/A03)
