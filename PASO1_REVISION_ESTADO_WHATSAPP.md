# Paso 1 — Qué se guarda hoy y qué ve la IA (2026-12-03)

Revisión del código (sin cambios) para decidir el «foco de compra». Todo verificado leyendo el código; lo marcado «sin verificar» no se probó en QA.

## Qué guarda cada tabla
| Tabla | Guarda | Notas |
|---|---|---|
| `whatsapp_cliente` | La persona (por su número) y si necesita atención | — |
| `whatsapp_mensaje` | TODOS los mensajes: dirección (entrante/saliente), quién (bot, persona, sistema), tipo, texto (`contenido`), estado, fechas UTC | Ya es el historial completo; no hace falta tabla nueva |
| `whatsapp_estado_compra` | Estado por cliente y **clave** (`clave` VARCHAR(40), `valor` JSON, único `(cliente_id, clave)`, `actualizado_at`) | Hoy ya guarda `eleccionPendiente`, `confirmacionPendiente`, cantidad esperada, carrito mostrado, identidad, borrador… |
| `whatsapp_venta_en_curso` | Artículos confirmados y piezas | — |

## Hallazgos
1. **No hace falta migración para el foco de compra.** `EstadoPorCliente` ya guarda cualquier valor como JSON bajo una clave; una clave nueva solo crea una fila nueva. Cabe en `VARCHAR(40)`.
2. **No hay caducidad por clave.** El barrido (`EstadoDeCompraJdbcAdapter`, `DELETE … actualizado_at < ?`) quita solo lo que lleva días sin moverse. El foco debe llevar su propia hora y vencer en horas.
3. **La IA no ve los artículos que ofreció.** `RecibirMensajeWhatsappService.historialPara` (≈l.1152) reemplaza cualquier mensaje del bot con renglones de artículo/precio por «(el sistema le mostró artículos o su carrito con precios; no los repitas)». Además el historial es de 12 mensajes (`MAX_HISTORIAL`) y se corta en el último pedido creado. Confirma el hallazgo de Opus.
4. **La IA no sabe qué espera el sistema.** `PedidoPorWhatsappService.contextoParaElModelo` (≈l.1735) le da: venta en curso (artículos ya confirmados), fase (elegir / datos) e identidad. NO le da `eleccionPendiente`, `confirmacionPendiente` ni cantidad esperada. Por eso «sí» o «1» los interpretaba sola.
5. **Pendiente de verificar (QA):** respuesta cruda de la IA por turno y el catálogo exacto que recibe en las conversaciones P1/P3.

## Consecuencia para el diseño
El foco de compra = una clave nueva (p. ej. `focoDeCompra`) en `whatsapp_estado_compra` con: artículo (id), cantidad dicha, opciones numeradas mostradas (ids en orden), qué se espera y hora de creación (vence en horas). El sistema lo escribe al mostrar el artículo o las opciones; `contextoParaElModelo` lo agrega a lo que ve la IA. Sin migración.
