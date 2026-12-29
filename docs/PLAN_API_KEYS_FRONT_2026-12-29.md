# API keys — detalle del front (2026-12-29)

> 🕓 **Propuesta, sin programar.** Se hace **después** del back, cuando el dueño lo pida.
> Plan general: `PLAN_API_KEYS_2026-12-29.md`. Endpoints: `PLAN_API_KEYS_BACK_2026-12-29.md`.
> Repositorio: `producto_venta_online`.

## 1. Dónde queda

- Menú: **Sistema → 🔑 API keys**. Sale solo de la base al correr `migration_api_key.sql`; no se toca el HTML del menú.
- Ruta: `admin/api-keys`, con `AuthGuard` y `PantallaGuard`. Solo la usa el administrador.

## 2. La pantalla

```
🔑 API keys                                        [➕ Generar clave]
Claves para que otras aplicaciones entren sin usuario ni contraseña

┌──────────────────────────────────────────────────────────────┐
│ OpenClaw QA                                        ● Activa  │
│ Termina en 7Kp2 · ROLE_ADMIN · Solo lectura                  │
│ Permisos extra: Preguntar al chat de la tienda               │
│ Vence: 29 mar 2027 · Último uso: hoy 13:05                   │
│ [✏️ Editar] [⏳ Dar más tiempo] [🔄 Cambiar clave]            │
│ [🚫 Revocar] [📋 Bitácora]                                   │
└──────────────────────────────────────────────────────────────┘
```

- Estados: **Activa**, **Por vencer** (7 días o menos), **Vencida**, **Revocada**.
- Una clave revocada solo deja **📋 Bitácora**.
- Sin claves: «Todavía no hay claves. Genera la primera para conectar otra aplicación.»

## 3. Qué hace cada botón

| Botón | Qué abre | Llama a | Al terminar |
|---|---|---|---|
| **➕ Generar clave** | Formulario | `POST /v1/api-keys` | Ventana con la clave |
| **✏️ Editar** | El mismo formulario, sin Vence | `PUT /v1/api-keys/{id}` | «Cambios guardados» |
| **⏳ Dar más tiempo** | Vencimiento actual, opciones y cómo quedaría | `PUT /v1/api-keys/{id}/vigencia` | «La clave ahora vence el {fecha}» |
| **🔄 Cambiar clave** | Confirmación | `POST /v1/api-keys/{id}/cambiar-clave` | Ventana con la clave |
| **🚫 Revocar** | Confirmación | `PUT /v1/api-keys/{id}/revocar` | «Clave revocada» |
| **📋 Bitácora** | Movimientos con fecha y quién | `GET /v1/api-keys/{id}/bitacora` | — |

La lista se carga con `GET /v1/api-keys`, y los perfiles del formulario, de los de Gestión de roles.

## 4. Formulario

| Campo | Cómo es | Al abrir |
|---|---|---|
| **Nombre** | Texto, de 3 a 60 caracteres | Vacío |
| **Perfil** | Lista con los perfiles de Gestión de roles | Sin elegir |
| **Modo** | **Solo lectura** / **Lectura y escritura** | Solo lectura |
| **Permisos extra** | ☐ Preguntar al chat de la tienda ☐ Contestar WhatsApp. Solo se ven en Solo lectura | Sin marcar |
| **Vence** | 30 días / 90 días / 1 año / Elegir fecha / Nunca | 90 días |

- **Elegir fecha** no deja escoger hoy ni días pasados.
- Con `ROLE_ADMIN` y **Lectura y escritura** pregunta: «Esta clave podrá crear, cambiar y borrar como administrador. ¿Continuar?»

## 5. Ventana con la clave

«Copia tu clave ahora. No la volverás a ver.», la clave, **📋 Copiar** y **Ya la guardé**.

- Solo se cierra con **Ya la guardé**, no tocando afuera.
- La clave no se guarda en el navegador ni se escribe en la consola; al cerrar se borra de la memoria de la pantalla.

## 6. Confirmaciones

- Cambiar clave: «¿Cambiar la clave de {nombre}? La anterior dejará de funcionar de inmediato.»
- Revocar: «¿Revocar la clave {nombre}? Dejará de funcionar de inmediato y no se puede reactivar.»

Los rechazos del back se muestran con su `mensaje` tal cual.

## 7. Diseño

Skills `diseno-componentes`, `cards` y `revision-colores`: tarjetas del ancho único, colores de Personalización, de día y de noche, y usable en el celular.

La consulta de correos enviados no lleva pantalla en esta entrega; la usa OpenClaw.
