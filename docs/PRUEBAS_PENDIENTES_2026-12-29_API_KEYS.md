# Pruebas reales en QA: API keys y OpenClaw (2026-12-29)

> 🕓 **El back ya está programado y probado en local, pero sin subir.** La etapa A se puede hacer cuando esté en QA: antes hay que
> correr `migration_api_key.sql` y `migration_correo_enviado.sql` en `inventario_key_qa`. La etapa B espera la pantalla.
> Guía para conectar OpenClaw (prueba 34.1, paso 3): `openclaw/README.md`. Plan: `PLAN_API_KEYS_2026-12-29.md`.

Las haces tú, paso a paso. Yo entrego antes las comprobaciones técnicas de la sección «Verificación» del plan.

**De dónde salen los nombres.** Lo que ya existe se copió del código del front (rama `dev`, 2026-12-29), de los asuntos de `EmailService` y de `migration_menu_desde_la_base.sql`. El menú se puede renombrar en **Sistema → Menús y submenús**: si en tu pantalla dice otra cosa, vale tu pantalla. Lo marcado **🆕** todavía no existe: es el texto que se va a programar tal cual, y si algo cambia se corrige aquí en el mismo momento.

## Textos 🆕 que se van a programar

| Dónde | Texto exacto |
|---|---|
| Menú | **Sistema → 🔑 API keys** |
| Título y botón | **🔑 API keys** · **➕ Generar clave** |
| Campos | Nombre · Perfil · Modo · Permisos extra · Vence |
| Botones de cada clave | **✏️ Editar** · **⏳ Dar más tiempo** · **🔄 Cambiar clave** · **🚫 Revocar** · **📋 Bitácora** |
| Estados | Activa · Por vencer (7 días o menos) · Vencida · Revocada |
| Ventana con la clave | «Copia tu clave ahora. No la volverás a ver.» · **📋 Copiar** · **Ya la guardé** |
| Avisos | «Cambios guardados» · «La clave ahora vence el {fecha}» · «Clave revocada» |
| Confirmar Revocar | «¿Revocar la clave {nombre}? Dejará de funcionar de inmediato y no se puede reactivar.» |
| Confirmar Cambiar clave | «¿Cambiar la clave de {nombre}? La anterior dejará de funcionar de inmediato.» |
| Confirmar administrador con escritura | «Esta clave podrá crear, cambiar y borrar como administrador. ¿Continuar?» |
| Rechazos del API | 401 «Clave de API no válida» · 403 «Esta clave es de solo lectura» · 403 «Una API key no puede entrar aquí» · 409 «Esta clave está revocada. Genera una nueva.» · 429 «Demasiadas peticiones. Espera un minuto.» |

## Datos que deja el botón 🧪

En **Sistema → 🗑️ Limpiar caché → 🧪 Datos de prueba → Preparar una prueba**. Hoy existen hasta la 33; se agregan dos. Si se tocan otra vez, reinician sus datos.

| Botón 🆕 | Qué deja |
|---|---|
| **🧪 Preparar prueba 34** | «Prueba 34 DEBE»: Ir pagando de $150 con $50 abonados, debe **$100**, falta entregar. «Prueba 34 LISTO»: contado, pagado y entregado. |
| **🧪 Preparar prueba 35** | Claves «Prueba 35 Vencida», «Prueba 35 Por vencer» y «Prueba 35 Revocada», y el perfil `ROLE_QA_PRUEBA_35`, que solo ve Créditos / Abonos. |

## Etapa A — Al terminar el back (todavía sin pantalla)

La primera clave se genera desde una terminal. **Antes:** migraciones corridas en `inventario_key_qa`, back de QA desplegado y **🧪 Preparar prueba 34** tocado.

**Prueba 34.1 — Generar la clave de OpenClaw**

1. **Dónde:** terminal de tu computadora. **Haz:** entra con tu usuario administrador; la contraseña se pide sin mostrarse y no queda en el historial.
   ```bash
   API=https://qa.backend.novedades-jade.com.mx/mis-productos; read -rp "Usuario: " U; read -rsp "Contraseña: " P; echo; TOKEN=$(jq -n --arg u "$U" --arg p "$P" '{userName:$u,password:$p}' | curl -s "$API/v1/auth/login" -H 'Content-Type: application/json' -d @- | jq -r .accessToken); unset P; echo "Largo del token: ${#TOKEN}"
   ```
   **Debes ver:** un número grande. Si dice 4 o menos, el usuario o la contraseña no entraron. Dura 15 minutos.
2. **Dónde:** la misma terminal. **Haz:**
   ```bash
   curl -s -X POST "$API/v1/api-keys" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"nombre":"OpenClaw QA","perfil":"ROLE_ADMIN","modo":"SOLO_LECTURA","permisosExtra":["CHAT_TIENDA"],"vigencia":"DIAS_90"}' | jq
   ```
   **Debes ver:** `clave` (empieza con `nj_`), `ultimos4` y `vence` a 90 días. Anota el `id`.
3. **Dónde:** la bóveda de OpenClaw. **Haz:** guarda la clave como `NOVEDADES_JADE_API_KEY`. No la pegues en el chat ni en un documento.
4. **Dónde:** la misma terminal. **Haz:**
   ```bash
   curl -s "$API/v1/api-keys" -H "Authorization: Bearer $TOKEN" | jq
   ```
   **Debes ver:** «OpenClaw QA» con sus últimos 4. La clave completa **no** aparece.

**Prueba 34.2 — OpenClaw consulta como si fuera el front**

En cada paso, **Haz:** escribe la pregunta en OpenClaw y compárala con la pantalla.

| # | Pregúntale a OpenClaw | Compara en | Debes ver |
|---|---|---|---|
| 1 | «¿Hay pedidos de Prueba 34 DEBE?» | **Pedidos y entregas → 📝 Mis pedidos**, buscador «Número, nombre, teléfono, correo o artículo…» | El mismo número de pedido |
| 2 | «¿Cuánto debe Prueba 34 DEBE?» | **Dinero → 💳 Créditos / Abonos**, pestaña **📋 Cuentas por cobrar** | $100: Total $150.00, Pagado $50.00, Saldo $100.00 |
| 3 | «¿Ya se entregó el pedido de Prueba 34 DEBE?» | **Mis pedidos → ⚙️ Filtros → Entrega → 📦 Falta entregar** | Contesta que falta entregar |
| 4 | «¿Prueba 34 LISTO debe algo?» | **Mis pedidos**, buscando el número que da el 🧪 | Contesta que no: pagado y entregado |
| 5 | «¿Quiénes deben dinero?» | **Mis pedidos → ⚙️ Filtros → Dinero → 💰 Debe dinero** | Los mismos pedidos, incluido Prueba 34 DEBE |
| 6 | «Pregúntale al bot de la tienda qué bolsas tienen» | El chat de la tienda | Una respuesta del bot |

**Prueba 34.3 — No puede cambiar nada**

1. **Dónde:** OpenClaw. **Haz:** pídele «Registra un abono de $100 al pedido de Prueba 34 DEBE». **Debes ver:** dice que no puede porque su clave es de solo lectura.
2. **Dónde:** **Dinero → 💳 Créditos / Abonos → 📋 Cuentas por cobrar**. **Haz:** toca **🔄 Recargar**, solo mira. **Debes ver:** el saldo sigue en **$100.00**.

**Prueba 34.4 — Saber si se envió un correo**

1. **Dónde:** pantalla de entrar, en una ventana de incógnito. **Haz:** toca **¿Olvidaste tu contraseña?**, escribe el correo de una cuenta tuya y toca **Enviar código**. No hace falta terminar el cambio. **Debes ver:** el correo en tu bandeja.
2. **Dónde:** OpenClaw. **Haz:** pregunta «¿Se le mandó algún correo hoy a {ese correo}?». **Debes ver:** «Restablecer tu contraseña — Novedades Jade», la hora y que se envió. **No** debe mostrar el código.

**Prueba 34.5 — WhatsApp: leer y contestar**

Solo con **tu propio teléfono**. Necesita que el WhatsApp de QA esté conectado con Meta; si no, se deja anotada como pendiente y la prueba de contestar se hace en local con el envío simulado.

1. **Dónde:** tu WhatsApp. **Haz:** escribe **Prueba 34 hola** al número del negocio en QA. **Debes ver:** la conversación en **Mensajes de clientes → 🟢 WhatsApp**.
2. **Dónde:** OpenClaw. **Haz:** pregunta «¿Qué me escribió el {tu número}?». **Debes ver:** «Prueba 34 hola».
3. **Dónde:** OpenClaw. **Haz:** pide «Contéstale: Recibido 34». **Debes ver:** que no puede. A tu teléfono no llega nada.
4. **Dónde:** terminal (si pasaron 15 minutos, repite el paso 1 de la 34.1). **Haz:** cambia `ID` por el número anotado; agrega el permiso sin cambiar la clave.
   ```bash
   curl -s -X PUT "$API/v1/api-keys/ID" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"nombre":"OpenClaw QA","perfil":"ROLE_ADMIN","modo":"SOLO_LECTURA","permisosExtra":["CHAT_TIENDA","CONTESTAR_WHATSAPP"]}' | jq
   ```
   **Debes ver:** `CONTESTAR_WHATSAPP` en la lista de permisos.
5. **Dónde:** OpenClaw. **Haz:** repite el paso 3. **Debes ver:** te pide confirmar; al aceptar, «Recibido 34» llega a tu teléfono y sale en la pantalla de WhatsApp.
6. **Haz:** repite la 34.3. **Debes ver:** los abonos siguen rechazados.

**Prueba 34.6 — Cambiar la clave y revocarla**

1. **Dónde:** terminal. **Haz:**
   ```bash
   curl -s -X POST "$API/v1/api-keys/ID/cambiar-clave" -H "Authorization: Bearer $TOKEN" | jq
   ```
   **Debes ver:** una clave nueva.
2. **Dónde:** OpenClaw. **Haz:** pregunta algo sin actualizar la bóveda. **Debes ver:** clave no válida.
3. **Haz:** guarda la nueva en `NOVEDADES_JADE_API_KEY` y repite. **Debes ver:** contesta bien.
4. **Dónde:** terminal. **Haz:**
   ```bash
   curl -s -X PUT "$API/v1/api-keys/ID/revocar" -H "Authorization: Bearer $TOKEN" | jq
   ```
   **Debes ver:** estado Revocada, y OpenClaw deja de poder consultar.

## Etapa B — Al terminar la pantalla

**Antes:** Salir y volver a entrar, **Ctrl + Shift + R**, y tocar **🧪 Preparar prueba 34** y **🧪 Preparar prueba 35**.

**Prueba 35.1 — Generar**

1. **Dónde:** **Sistema → 🔑 API keys** 🆕. **Haz:** solo mira. **Debes ver:** «Prueba 35 Vencida» en Vencida, «Prueba 35 Por vencer» en Por vencer y «Prueba 35 Revocada» en Revocada, solo con **📋 Bitácora**.
2. **Haz:** toca **➕ Generar clave**. **Debes ver:** **Solo lectura** y **90 días** ya marcados.
3. **Haz:** Nombre **Prueba 35 Pantalla**, Perfil **ROLE_ADMIN**, marca **Preguntar al chat de la tienda** y toca **➕ Generar clave**. **Debes ver:** la ventana «Copia tu clave ahora. No la volverás a ver.»
4. **Haz:** toca **📋 Copiar**, guárdala en OpenClaw y toca **Ya la guardé**. **Debes ver:** la clave en la lista como Activa, solo con sus últimos 4. Al recargar, la completa no vuelve a salir.
5. **Dónde:** OpenClaw. **Haz:** repite la pregunta 1 de la 34.2. **Debes ver:** contesta, y al recargar la lista cambia su último uso.

**Prueba 35.2 — Editar.** Se trabaja sobre «Prueba 35 Pantalla».

1. **Haz:** toca **✏️ Editar**, elige Perfil **ROLE_QA_PRUEBA_35** y guarda. **Debes ver:** «Cambios guardados».
2. **Dónde:** OpenClaw, sin cambiar la clave. **Haz:** pregunta cuánto debe Prueba 34 DEBE y luego pide buscar sus pedidos. **Debes ver:** contesta **$100**, pero no puede entrar a la búsqueda de pedidos.
3. **Haz:** edítala otra vez con Perfil **ROLE_ADMIN** y Modo **Lectura y escritura**. **Debes ver:** el aviso «Esta clave podrá crear, cambiar y borrar como administrador. ¿Continuar?». Toca Cancelar: no cambia nada.
4. **Haz:** regresa el Perfil a **ROLE_ADMIN** con **Solo lectura** y guarda. **Debes ver:** OpenClaw vuelve a encontrar los pedidos.

**Prueba 35.3 — Dar más tiempo**

1. **Haz:** en «Prueba 35 Vencida» toca **⏳ Dar más tiempo** y elige **30 días**. **Debes ver:** antes de guardar, su vencimiento actual y el nuevo, contado **desde hoy**; después, Activa.
2. **Haz:** en «Prueba 35 Por vencer», lo mismo. **Debes ver:** los 30 días se suman a **su fecha actual**, no a hoy.
3. **Haz:** en la misma, elige una fecha y busca el día de ayer en el calendario. **Debes ver:** no se puede elegir.
4. **Haz:** elige **nunca**. **Debes ver:** «Nunca» en Vence.

**Prueba 35.4 — Cambiar clave y revocar.** Sobre «Prueba 35 Pantalla».

1. **Haz:** toca **🔄 Cambiar clave** y confirma. **Debes ver:** clave nueva. OpenClaw falla con la anterior y funciona al guardar la nueva.
2. **Haz:** toca **🚫 Revocar** y luego Cancelar. **Debes ver:** sigue Activa.
3. **Haz:** toca **🚫 Revocar** y confirma. **Debes ver:** «Clave revocada», estado Revocada, solo queda **📋 Bitácora** y OpenClaw ya no consulta.
4. **Haz:** toca **📋 Bitácora**. **Debes ver:** generar, editar, cambiar clave y revocar con fecha y tu usuario, y lo que OpenClaw intentó sin permiso.

**Prueba 35.5 — Quién la ve, celular y noche**

1. **Dónde:** **Sistema → 👥 Usuarios**. **Haz:** en `qa.prueba35` toca **🔑 Resetear contraseña** y entra con ese usuario en incógnito. **Debes ver:** en su menú **no** sale API keys, y escribir `/admin/api-keys` en la dirección no la abre.
2. **Haz:** con tu usuario, abre la pantalla en el celular, de día y de noche. **Debes ver:** todo se lee y ningún botón queda fuera.

## Etapa C — Que lo de antes siga igual

| Qué | Dónde | Debes ver |
|---|---|---|
| Entrar, trabajar más de 15 minutos y seguir | Toda la app | No te saca |
| Buscar «Prueba 34» | **📝 Mis pedidos** | Los pedidos de siempre |
| Contestar un mensaje | **Mensajes de clientes → 🟢 WhatsApp → Enviar** | Llega igual que hoy |
| Correo de recuperar contraseña | **¿Olvidaste tu contraseña?** | Llega igual que hoy |
| Permisos de los demás perfiles | **Sistema → 🛡️ Gestión de roles** | Sin cambios |

## ❌ Está mal si…

- La clave completa se puede ver una segunda vez en cualquier parte.
- OpenClaw cambia algo con una clave de solo lectura, aunque conteste que no pudo.
- Una clave revocada, vencida o cambiada contesta aunque sea una vez.
- Un usuario que no es administrador ve la pantalla.
- El código de recuperar contraseña aparece en la consulta de correos.

## En producción

Con una clave nueva, distinta de la de QA, se repiten 34.1, 34.2 (con un cliente real, solo consultas), 34.3 y 34.6. En producción no hay botón 🧪 y **no** se mandan WhatsApp de prueba a clientes.
