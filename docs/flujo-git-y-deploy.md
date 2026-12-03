# Flujo Git, ramas y deploy (GitHub Actions)

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

> ⚠️ POR VALIDAR (2026-12-03): el dueño indica que la regla «main no tiene RabbitMQ configurado» **ya no es cierta** (RabbitMQ ya está configurado en `main`). Revisar los YML de cada rama antes de confiar en el resto de esta sección.

## Flujo Git — cómo hacer los merges

### Orden de ramas
```
dev → qa → main/master
```
El código siempre sube de izquierda a derecha. Nunca al revés en el flujo normal.

### Flujo del día a día
```
1. Desarrollas en dev
2. Pruebas OK  →  merge dev → qa
3. QA aprueba  →  merge qa → main
```

### Comandos
```bash
# dev → qa
git checkout qa && git pull origin qa
git merge dev --no-ff -m "Merge dev → qa: descripción"
git push origin qa

# qa → main
git checkout main && git pull origin main
git merge qa --no-ff -m "Merge qa → main: descripción"
git push origin main
```

### Excepción — hotfix directo en main
Si se arregla algo en main que dev y qa necesitan:
```bash
# Bajar a dev
git checkout dev && git merge main --no-ff && git push origin dev

# Bajar a qa
git checkout qa && git merge main --no-ff && git push origin qa
```

### Regla importante
`main` no tiene RabbitMQ configurado — los YMLs de cada rama son independientes.
El merge solo mueve código Java, nunca sobreescribe los YMLs del ambiente destino.

### Feature que no va a llegar a main junto con el resto → rama propia (feature branch)

**Por qué existe esta regla:** el 2026-08-21 hubo que llevar `qa` a `main` con una excepción (todo
menos el módulo de redes sociales, bloqueado por credenciales de prod sin definir y App Review de
Meta sin aprobar). Como redes sociales se había desarrollado directo en `dev` mezclado commit a
commit con todo lo demás durante semanas, promoverlo a `main` significó revisar a mano archivo por
archivo qué sacar de un merge de 164 archivos — lento y con riesgo de error. Para que esto no se
repita:

**Regla:** si una feature tiene una razón conocida por la que NO va a poder subir a `main` junto
con el resto en el próximo ciclo (depende de credenciales que faltan, de una aprobación externa
pendiente, de una decisión de negocio sin cerrar, etc.), se desarrolla en su propia rama
(`feature/nombre-corto`, creada desde `dev`), **no directo en `dev`**. Solo se mergea esa rama a
`dev` (y de ahí sigue el flujo normal a `qa`/`main`) cuando ya se sabe que va a poder subir junto
con todo lo demás. Mientras siga bloqueada, se prueba en la rama propia (o se levanta un ambiente
aparte si hace falta probarla desplegada) sin contaminar `dev`/`qa`.

Si una feature bloqueada **ya** se mezcló en `dev`/`qa` antes de saber que iba a bloquear (como
pasó con redes sociales), no hay que deshacer el historial — simplemente el día que toque promover
a `main` se hace la exclusión a mano una vez (como el 2026-08-21) y, desde ahí en adelante, esa
feature específica se sigue tratando en su propia rama hasta que se resuelva.

**Consecuencia práctica para cambios chicos que SÍ van directo a `main`** (como agregar dos campos
a un endpoint que ya existe): si en ese momento `dev`/`qa` cargan por delante una feature bloqueada
que `main` no tiene (caso redes sociales hoy), promoverlos a `main` **no puede ser un
`git merge qa` normal** — eso traería de vuelta la feature bloqueada. Hay que promoverlos con
`git cherry-pick` de los commits puntuales del cambio chico directo a `main`, no con merge del
branch completo, hasta que la feature bloqueada se resuelva y vuelva a quedar todo parejo.

### Mapeo rama → base de datos

| Rama | Base de datos |
|---|---|
| `dev` | `inventario_key_qa` |
| `qa` | `inventario_key_qa` |
| `main` / `master` | `inventario_key` (sin sufijo) |

`dev` y `qa` apuntan a la misma BD (`inventario_key_qa`). **Aclaración del dueño (2026-11-11): `dev` no tiene base propia; la única base de pruebas es la de QA** (las migraciones se corren ahí). `main` apunta a la BD de producción (`inventario_key`).


## Deployment automático — CI/CD en GitHub Actions

### Workflows configurados

| Rama | Workflow | Deploy a | Docker tags |
|---|---|---|---|
| `main` | `producto-actions.yml` | **Producción** (default) | `latest`, `v<run_number>` |
| `qa` | `producto-actions-qa.yml` | **QA** | `qa` |

### Cómo funciona el deployment

1. **Push a rama → GitHub Actions se dispara automáticamente**
   - Push a `main` → dispara `producto-actions.yml`
   - Push a `qa` → dispara `producto-actions-qa.yml`

2. **Cada workflow:**
   - Checkout del código
   - Build de imagen Docker
   - Push a Docker Hub con etiquetas específicas
   - Deploy automático via SSH + kubectl:
     - Prod: `kubectl rollout restart deployment proyecto-key-deployment -n default`
     - QA: `kubectl rollout restart deployment proyecto-key-deployment -n qa`

3. **Resultado:** El container se reinicia con la imagen nueva en ~1-2 minutos después del push

### Nota para hotfixes

Cuando hagas un hotfix directo en `main` (ej. producción está rota):
- El push a `main` dispara `producto-actions.yml` automáticamente
- **No esperes a que bajemos a `dev`/`qa` después** — el deploy a prod es inmediato
- Luego el hotfix se baja a `qa` y `dev` con los merges normales (`main → qa → dev`)


