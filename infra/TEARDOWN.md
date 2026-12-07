# Plan de eliminación completa de Quiz Arena A03

Este runbook prepara la eliminación futura de los recursos AWS administrados por Quiz Arena en `us-east-2`. **No se ejecutó ningún destroy.** No elimina recursos ajenos al laboratorio.

## Estado y alcance

- El stack `infra/environments/dev` administra 21 recursos: budget de Quiz Arena, API Gateway, Lambda, roles/permisos y logs, distribución CloudFront, OAC, bucket frontend y sus configuraciones.
- El root `infra/bootstrap` administra 4 recursos del bucket remoto de estado: bucket, bloqueo público, versionado y cifrado. No forma parte del primer destroy; se conserva hasta que el stack dev haya desaparecido.
- `force_destroy = true` quedó aplicado en ambos buckets. Solo borra objetos cuando se destruye el bucket; en el bootstrap también borra versiones históricas del estado remoto. Los datos borrados no se recuperan. La opción debe seguir activa en el estado antes del destroy; el provider AWS requiere un apply exitoso después de configurarla. [Referencia del provider AWS](https://registry.terraform.io/providers/hashicorp/aws/6.64.0/docs/resources/s3_bucket).
- El bootstrap conserva `prevent_destroy = true` como protección. Para el borrado completo hay que quitar temporalmente esa protección en su root, después de borrar dev.
- Se generaron vistas previas binarias en `infra/environments/dev/destroy-review.tfplan` (21 eliminaciones) y `infra/bootstrap/destroy-review.tfplan` (4 eliminaciones), ambas ignoradas por Git y con permisos 600. La segunda se calculó retirando la protección solo durante la generación; `prevent_destroy` ya está restaurado en el código. Son fotos del estado actual, solo para revisión: regenera y revisa ambas justo antes de ejecutar el teardown.

## Etapa 1 — aplicación y recursos del laboratorio

Antes de ejecutar en el futuro, confirma que la Región sigue siendo `us-east-2`, que el perfil AWS apunta al proyecto correcto y que quieres perder el sitio, la API, sus logs y el budget de Quiz Arena. Conserva los respaldos locales cifrados del estado mientras verificas la eliminación.

Desde la raíz del repositorio:

```bash
export AWS_PROFILE=delivery-dev-datagrip
terraform -chdir=infra/environments/dev init -backend-config=backend.hcl
terraform -chdir=infra/environments/dev plan -destroy -input=false -out=destroy-review.tfplan
terraform -chdir=infra/environments/dev show destroy-review.tfplan
```

Revisa que el plan solo destruya los recursos enumerados arriba y no tenga altas ni cambios. La referencia de hoy es `0 to add, 0 to change, 21 to destroy`; un resultado distinto exige revisar el diff y el estado antes de continuar. Solo cuando decidas ejecutar el teardown:

```bash
terraform -chdir=infra/environments/dev apply destroy-review.tfplan
```

El bucket frontend se vacía durante su destrucción por `force_destroy`. CloudFront puede tardar varios minutos en deshabilitarse y eliminarse. Después comprueba con Terraform que el root dev ya no tiene recursos administrados y con AWS MCP que no quedan recursos de Quiz Arena. No borres aún el bootstrap si quieres guardar el estado remoto para diagnóstico.

## Etapa 2 — backend remoto de Terraform

Haz esta etapa solo si quieres eliminar también el bucket S3 que guarda el estado dev. El root bootstrap usa estado local, por lo que puede borrar su bucket remoto después de destruir dev.

1. Confirma que la etapa 1 terminó, el lock de Terraform se liberó y tienes el backup cifrado local del estado bootstrap.
2. En `infra/bootstrap/main.tf`, quita temporalmente el bloque `lifecycle { prevent_destroy = true }` de `aws_s3_bucket.state`. Mantén `force_destroy = true`.
3. Genera y revisa el plan:

   ```bash
   terraform -chdir=infra/bootstrap init
   terraform -chdir=infra/bootstrap plan -destroy -input=false -out=destroy-review.tfplan
   terraform -chdir=infra/bootstrap show destroy-review.tfplan
   ```

   El plan esperado es `0 to add, 0 to change, 4 to destroy`: bucket backend, bloqueo público, versionado y cifrado. `force_destroy` vaciará el bucket versionado, incluidos el estado remoto dev y sus versiones. Detente si el plan incluye recursos adicionales o si el backup local no está disponible.

4. Solo cuando quieras borrar el bucket remoto y aceptes perder sus versiones:

   ```bash
   terraform -chdir=infra/bootstrap apply destroy-review.tfplan
   ```

5. Verifica con AWS MCP que el bucket y sus recursos de configuración ya no existan. Restaura `prevent_destroy = true` en el código fuente y no ejecutes `terraform apply` en el root bootstrap salvo que quieras recrear el backend. Conserva el backup cifrado local hasta verificar la limpieza completa.

## Alcance que no cubre

Este plan no elimina recursos de otros proyectos ni el bucket de estado de ningún otro laboratorio. Tampoco borra los artefactos locales de `/tmp`, los respaldos cifrados bajo `~/.local/share/quizarena/` ni archivos ignorados del checkout; son datos locales y requieren una decisión aparte.
