# Pruebas con el simulador de QA — 2026-12-03 (después de subir `875af6c2` / dev `0c2ab7e2` / qa `dd3dd122`)

Números desechables `5215500000301`–`306`. Respuestas completas guardadas en el scratchpad de la sesión (`salida_corrida7.txt`).

| # | Prueba | Resultado |
|---|---|---|
| 1 | «jajaja» ×3 seguidas | ✅ Tres respuestas amables de la IA, sin despedida, sin espera ni bloqueo. |
| 2 | «algo para niños» → «ver más» | ✅ El sistema listó artículos reales de JUGUETES con nombre, precio y código; «ver más» mostró otros distintos. |
| 3 | «carritos» y luego «camioneta friccion» | ✅ «carritos» → LANCHA CARROS con su código (8151010001609), coherente. ❌ **Hallazgo:** con esa lista pendiente, «camioneta friccion» NO se buscó como pedido nuevo: el sistema contestó «¿cuál de estas quieres? 1) LANCHA CARROS». Un nombre que no coincide con ninguna opción pendiente debería tratarse como búsqueda nueva. |
| 4 | Cantidad total: 2 de MOTO CAJA, «sí», «otra más» | ✅ Agregó 2; «otra más» propone **3 en total** (3 × $100), no 1. Pasó por una confirmación extra de la IA («¿Confirmas que quieres 3?»). Con LANCHA CARROS (stock bajo) la prueba salió inconclusa: «De momento no contamos con esa cantidad». |
| 5 | «¿tienes esto [cód. barras: 9990000000999] a $10?» y «dámelo a $10» | ✅ No confirma el código ni el precio; no agrega nada. |

## Hallazgo (prueba 3) — corregido y comprobado en QA (commit `82affb58`)
Con una lista de opciones pendiente (`eleccionPendiente`), una frase que parece otro artículo nuevo se interpreta como elección fallida. Corrección: `PedidoPorWhatsappService.otroArticuloPorNombre` busca el artículo nuevo cuando el texto no es de ninguna opción pendiente. 

**Repetición en QA tras subir (2026-12-03):**
- ✅ «carritos» → «camioneta friccion» (2 de 3 intentos con la lista pendiente): «Encontré 2 opciones parecidas: 1) CAMIONETA FRICCION $100 (4891861113932), 2) CAMIONETA FRICCION $500 (8151010093284)». Ya no repite la LANCHA CARROS.
- ✅ «carritos» → «1» → «¿Es este? LANCHA CARROS».
- ✅ «carritos» → «ese» y «zzzzz» → se repiten las opciones, como antes.
- ⚠️ En 3 de 7 intentos la IA contestó «carritos» con su propio texto (sin `##LISTAR##`: «hot wheels $60…»), y con «camioneta friccion» llegó a mostrar solo la de $500 sin avisar de la de $100. Es no determinismo de la IA; el candado de nombre/código no se activó porque los datos eran reales. Pendiente: reforzar en `reglaParaVer` que un tipo de producto («carritos») siempre use `##LISTAR##`.

## Sin probar todavía
Expiración de 30 min, log de temperatura 0.1 / «corregida por nombre» en QA, primer mensaje basura (FAREWELL con bloqueo real de 45 s / 30 h).

## Refuerzo de `##LISTAR##` (commit `df8e730a` / qa `f2a96e5e`) — 5 intentos por frase, números nuevos
| Frase | Respondió el SISTEMA |
|---|---|
| «carritos» | 5 de 5 (LANCHA CARROS, código 8151010001609) |
| «bolsas» | 5 de 5 (CROSS BODY ROJO, código 827) |
| «algo para niños» | 5 de 5 (PORTAFOLIO ARTE, MOTO CAJA…) |
| «qué juguetes tienes» | 3 de 5. En 2, la IA no listó artículos: ofreció la campaña («escribe "ver juguetes de la campaña"»), que es el flujo de la campaña, no una lista inventada. |

Antes del refuerzo, «carritos» caía en la IA ~3 de 7 veces; ahora 0 de 5. Ninguna lista escrita por la IA con artículos sueltos.
