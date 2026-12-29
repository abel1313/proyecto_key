# API keys — detalle del back (2026-12-29)

> ✅ **Programado (2026-12-29), probado en local.** Plan general: `PLAN_API_KEYS_2026-12-29.md`. Las reglas R1 a R10 están ahí.
> Cuando esté programado, el contrato vigente será el de `018_CAMBIOS_FRONT.md`.

## 1. Cómo entra una petición con clave

```
OpenClaw ── X-API-Key: nj_… ──▶ ApiKeyFilter ──▶ SecurityConfig (reglas de siempre) ──▶ endpoint
```

`ApiKeyFilter` revisa en este orden y se detiene en el primer rechazo:

1. ¿Existe una clave con ese SHA-256, sin revocar, sin vencer y con quien la creó habilitado y administrador? Si no: **401**.
2. ¿Pasó de 60 peticiones en el minuto? **429**.
3. ¿La ruta está prohibida para toda clave (R5)? **403**.
4. ¿Es de solo lectura y la petición modifica algo que no está en sus permisos extra (R3, R4)? **403**.
5. Pone la identidad y los permisos del perfil. `SecurityConfig` decide el resto, igual que con una persona.

Sin el header `X-API-Key` el filtro no hace nada: el login y el JWT siguen igual.

## 2. Endpoints

Base: `/mis-productos`. Todos piden sesión de administrador (`Authorization: Bearer …`); con una API key contestan 403.
Las respuestas usan el envoltorio de siempre: `{ mensaje, code, data, lista }`.

| Método y ruta | Para qué | Respuesta |
|---|---|---|
| `GET /v1/api-keys` | Lista de claves, la más nueva primero | 200, en `lista` |
| `POST /v1/api-keys` | Generar | 201, en `data`, **con la clave completa** |
| `PUT /v1/api-keys/{id}` | Editar nombre, perfil, modo y permisos extra | 200, en `data` |
| `PUT /v1/api-keys/{id}/vigencia` | Dar más tiempo | 200, en `data` |
| `POST /v1/api-keys/{id}/cambiar-clave` | Cambiar la clave por otra | 200, en `data`, **con la clave completa** |
| `PUT /v1/api-keys/{id}/revocar` | Revocar | 200, en `data` |
| `GET /v1/api-keys/{id}/bitacora?pagina=0&tamano=20` | Movimientos, lo más nuevo primero | 200, en `data` |

### Generar

```json
{
  "nombre": "OpenClaw QA",
  "perfil": "ROLE_ADMIN",
  "modo": "SOLO_LECTURA",
  "permisosExtra": ["CHAT_TIENDA"],
  "vigencia": "DIAS_90",
  "fecha": null
}
```

Respuesta 201:

```json
{
  "mensaje": "Copia tu clave ahora. No la volverás a ver.",
  "code": 201,
  "data": {
    "id": 1,
    "nombre": "OpenClaw QA",
    "clave": "nj_EJEMPLO_NO_ES_UNA_CLAVE_REAL",
    "ultimos4": "REAL",
    "perfil": "ROLE_ADMIN",
    "modo": "SOLO_LECTURA",
    "permisosExtra": ["CHAT_TIENDA"],
    "estado": "ACTIVA",
    "vence": "2027-03-29T23:59:59",
    "ultimoUso": null,
    "creada": "2026-12-29T13:00:00",
    "creadaPor": "usuario.administrador"
  }
}
```

En las demás respuestas `clave` viene en `null`.

| Campo | Valores |
|---|---|
| `nombre` | Obligatorio, de 3 a 60 caracteres, sin código (`TextoSinCodigo`), sin repetirse entre las no revocadas |
| `perfil` | Nombre de un perfil que exista en Gestión de roles |
| `modo` | `SOLO_LECTURA` (si no se manda) · `LECTURA_Y_ESCRITURA` |
| `permisosExtra` | `CHAT_TIENDA` · `CONTESTAR_WHATSAPP`. Solo cuentan en solo lectura |
| `vigencia` | `DIAS_30` · `DIAS_90` (si no se manda) · `ANIO_1` · `FECHA` · `NUNCA` |
| `fecha` | `AAAA-MM-DD`, obligatoria solo con `FECHA`; tiene que ser futura |
| `estado` (salida) | `ACTIVA` · `POR_VENCER` (7 días o menos) · `VENCIDA` · `REVOCADA` |

La clave sirve hasta las 23:59:59 del día en que vence, hora de México.

### Editar

`{ "nombre", "perfil", "modo", "permisosExtra" }`. No cambia la clave ni el vencimiento. Aplica en la siguiente petición.

### Dar más tiempo

`{ "vigencia": "DIAS_30" }` o `{ "vigencia": "FECHA", "fecha": "2027-06-30" }`

- Vigente: los días se suman a su vencimiento actual.
- Vencida: se suman a hoy, y vuelve a servir.
- Sin vencimiento («nunca»): los días se cuentan desde hoy.

### Rechazos

| Código | Cuándo | `mensaje` |
|---|---|---|
| 400 | Falta un dato o no vale | Dice cuál. Ej. «La fecha de vencimiento tiene que ser futura» |
| 401 | Clave inventada, vencida, revocada o de alguien que ya no es administrador | «Clave de API no válida» |
| 403 | Solo lectura intentando cambiar algo | «Esta clave es de solo lectura» |
| 403 | Ruta prohibida para toda clave | «Una API key no puede entrar aquí» |
| 403 | Su perfil no tiene esa pantalla | «No tiene permisos para acceder a este recurso» (el de hoy) |
| 404 | La clave que se quiere administrar no existe | «No existe esa clave» |
| 409 | Cambiar algo en una revocada | «Esta clave está revocada. Genera una nueva.» |
| 409 | Nombre repetido | «Ya hay una clave con ese nombre» |
| 429 | Más de 60 peticiones en un minuto | «Demasiadas peticiones. Espera un minuto.» |

Eliminar en Gestión de roles un perfil que usa una clave se rechaza (409) con un mensaje que dice cuál clave lo usa.
Otros 400 al generar: «El nombre tiene que llevar de 3 a 60 letras» y «Elige un perfil que exista en Gestión de roles».

## 3. Correos enviados

`GET /v1/correos-enviados`, solo administrador (también con API key de perfil administrador).

| Parámetro | Qué hace |
|---|---|
| `buscar` | Correo o asunto, mínimo 3 letras |
| `desde`, `hasta` | `AAAA-MM-DD`, los dos incluidos |
| `resultado` | `ENVIADO` · `FALLO` |
| `pagina`, `tamano` | Desde 0; de 1 a 50 (20 si no se manda) |

Cada correo trae `fecha`, `destinatario`, `asunto`, `resultado` y `error`. Nunca el contenido.

## 4. Tablas

**`api_key`** (entidad `ApiKeyFila`)

| Columna | Tipo | Nota |
|---|---|---|
| `id` | INT, llave | |
| `nombre` | VARCHAR(60) | |
| `clave_sha256` | CHAR(64), única | Nunca la clave |
| `ultimos4` | CHAR(4) | Para reconocerla |
| `rol_id` | INT → `roles` | Perfil |
| `modo` | VARCHAR(20) | |
| `permisos_extra` | VARCHAR(100) | Separados por coma |
| `vence` | DATETIME, NULL | NULL = nunca |
| `ultimo_uso` | DATETIME, NULL | A lo más una escritura por minuto |
| `creada`, `creada_por` | DATETIME, INT → `usuario_modificacion` | |
| `revocada`, `revocada_por` | DATETIME, INT, NULL | La fila no se borra |

**`api_key_bitacora`** (entidad `ApiKeyBitacoraFila`): `id`, `api_key_id`, `fecha`, `movimiento` (`GENERADA`, `EDITADA`, `MAS_TIEMPO`, `CLAVE_CAMBIADA`, `REVOCADA`, `MODIFICO`, `RECHAZADA`), `usuario_id` (NULL si fue la clave), `metodo`, `ruta`, `codigo_http`.

**`correo_enviado`** (entidad `CorreoEnviadoFila`): `id`, `fecha`, `destinatario`, `asunto`, `resultado`, `error` (VARCHAR 255). Índices por `fecha` y por `destinatario`.

Migraciones: `migration_api_key.sql` (dos tablas y la pantalla `admin/api-keys`) y `migration_correo_enviado.sql`. Van **antes** que el back y se pueden correr dos veces.

## 5. Dónde vive el código

- `hexagonal/apikey/` y `hexagonal/correoenviado/`, cada uno con su README.
- Se tocan: `SecurityConfig`, `JwtAuthenticationFilter` (solo se saca a un método lo que arma los permisos), `EmailService`, `ChatNotificacionServiceImpl`, `RolesServiceImpl` y `hexagonal/datosprueba`.

## 6. Seguridad

- La clave son 32 bytes al azar: no se puede adivinar, y con el SHA-256 guardado nadie la recupera.
- No se escribe en logs, ni en la bitácora, ni en mensajes de error.
- La API key nunca sale hacia el micro de imágenes ni hacia otro servicio.
- El límite por minuto se cuenta en la memoria de cada servidor, igual que el del login.
- **Riesgo que queda:** una clave de administrador en solo lectura puede **ver** datos de todos los clientes. Si se filtra, se revoca o se cambia; por eso lleva vencimiento.
