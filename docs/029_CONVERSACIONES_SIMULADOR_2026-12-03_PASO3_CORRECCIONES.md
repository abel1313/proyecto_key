# Pruebas del simulador — corrección de los huecos 1, 2 y 3 (2026-12-03)

Back en QA con el commit `5d4ba746`. Teléfonos inventados `5215500000171`–`178`, catálogo real de QA. Completas en el scratchpad de la sesión
(`res_5215500000171.json` … `178.json`).

## Resultado

| # | Hueco | Caso | Resultado |
|---|---|---|---|
| R1 | 1 | «¿Tienes la Bolsa cartera Cafe?» → 2 opciones → «es todo» (carrito vacío) | ✅ El SISTEMA repitió las opciones y la elección siguió viva; «2» → «¿Es este?» de la opción 2. Ya no contesta la IA ni escoge la 1 sola. |
| R5 | 1 | «quiero 2 hotweels» → «hola buenas» → «es todo» → «2» | ✅ Las dos veces repite opciones; «2» elige HOT WHEELS AZUL y **conserva la cantidad 2** («2 × $60 = $120»). |
| R2 | 2 | «quiero la bolsa cerezas blanca» → «2» durante «¿Es este?» | ✅ Actualizó la cantidad y volvió a preguntar «2 × $550 = $1,100» sin agregar. |
| R4 | 2 | «CHC-002#» → «la segunda» → «3» | ✅ «3 × $250 = $750» de CARTERA CAFE. |
| R6 | — | «quiero 1» tras 4 opciones → «la 3» → «sí» → «1» → «es todo» | ✅ Flujo completo: pregunta de ambigüedad, elige la 3, agrega 1 × CARTERA TALLA BOLSA CAFE ($250), resumen con total. |
| R3b | 3 | «quiero 1 hot wheels azul y 1 bolsa cerezas blanca» → «sí» → «sí» → «es todo» → «sí» | ✅ «Veo que pides 2 artículos…», confirma el primero, lo agrega, sigue «Sigamos con el otro…», agrega el segundo; carrito con los dos, total $610; pasó a pedir datos. Todo `SISTEMA`. |
| R3 / R3c | 3 | «…y 1 bolsa cartera cafe» (hay varias carteras café) | ✅ por diseño: una parte es dudosa → NO usa la cola y sigue la IA (no inventó: pidió confirmar cada una con código y precio reales). La IA fue torpe («voy a registrar tus artículos…») pero no agregó nada sin el sistema. |

## Observaciones

- En R2, R4 y R5 el «sí» final contestó «De momento no contamos con esa cantidad»: es el **stock real de QA** (hay 1 pieza de esos artículos), no un fallo del bot; el bot sigue preguntando cuántas piezas y no agrega de más.
- Con «es todo» mientras espera una **cantidad** (R1, R2, R4) contesta la IA «Todavía no llevas ningún artículo»: correcto, sin riesgo, pero podría ser una respuesta del sistema (no corregido).
- Sin datos inventados, sin artículos agregados sin confirmación y precios de tabla en todas las conversaciones.

## Pendiente

- Caducidad de 30 min (no probada: requiere esperar el rato real).
- Verificar en los logs de QA: temperatura 0.1 en turnos con espera, y «ref … corregida por nombre» cuando ocurra.
