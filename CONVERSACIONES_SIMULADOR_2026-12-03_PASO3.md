# Pruebas del simulador — después del Paso 3 (2026-12-03)

Back en QA con el commit `93461d3d` (qa) — Paso 3: el nombre gana a la «ref» equivocada, temperatura 0.1 cuando el sistema espera, 800 tokens,
«quiero 1» ambiguo se pregunta, lo esperado caduca a 30 min. Teléfonos inventados `5215500000161`–`168`, catálogo real de QA.
Las conversaciones completas están en el scratchpad de la sesión (`res_5215500000161.json` … `168.json`); aquí va el resumen por caso.

## Resultado

| # | Caso | Resultado | Qué pasó |
|---|---|---|---|
| Q1 | P1 repetida: «¿Tienes X?» + «quiero 1» + «es todo» | ⚠️ | «quiero 1» tras 2 opciones → el SISTEMA preguntó «¿opción 1 o 1 pieza?» (**regla nueva funciona**). Pero el siguiente «es todo» soltó la elección y contestó la IA: «Todavía no llevas ningún artículo»; el «sí» posterior lo contestó la IA repitiendo las opciones (no agregó nada). No hay dato inventado ni artículo agregado por error. |
| Q2 | Código con 4 opciones: «quiero 1», «la 1», «2», «es todo» | ✅ / ⚠️ | «quiero 1» → pregunta de ambigüedad ✅; «la 1» → «¿Es este?» ✅. Luego «2» (cantidad) con la confirmación esperando → «no entendí… escribe sí o no» (no agrega nada, correcto), y «es todo» repite lo mismo: la confirmación sigue viva sin atrapar. Mejorable: «2» ahí podría leerse como cantidad. |
| Q3 | Dos artículos en un turno («2 de la cerezas blanca y 1 de la cartera cafe») | ⚠️ | Contestó la IA y atendió el primero («¿Es esta: Bolsa de cerezas blanca…?»); luego el sistema mostró «2 × $550 = $1,100» con ¿Es este? (cantidad conservada ✅, precio de tabla ✅). **El segundo artículo (cartera café) se quedó en la conversación, no entró a ninguna lista del sistema.** El guion de la prueba terminó en «es todo» sin contestar la confirmación (error del guion, no del bot). |
| Q4 | «la segunda» tras 4 opciones | ✅ | Eligió la opción 2 (CARTERA CAFE) y pidió «¿Es este?». El «1» siguiente (que yo mandé como cantidad) recibió «no entendí… sí o no»: correcto, no agregó. |
| Q5 | Fuera de catálogo («bolsa de cerezas verde fluorescente») | ✅ | Dijo que no la tiene, sugirió la blanca real ($550, YDBL112). Sin inventar. |
| Q6 | Respuesta no numérica a opciones («sí», «ese», «cualquiera») | ⚠️ | «sí» y «ese» → el sistema repitió las 4 opciones (✅). Al tercero («cualquiera») ya no repite (límite de 2) y la IA eligió sola «CARTERA CARNE» (opción 1), pero el sistema la pasó por «¿Es este?» antes de agregar (✅ no entra sin confirmar). |
| Q7 | Typo + saludo a medio flujo («quiero 2 hotweels», «sí», «hola buenas», «es todo») | ⚠️ | «hotweels» → el sistema encontró HOT WHEELS AMARILLO/AZUL ✅ y conservó la cantidad 2 ✅. «sí» y «hola buenas» → repite opciones ✅. «es todo» soltó la elección y la IA escogió el AMARILLO (opción 1) por su cuenta; el sistema la pasó por «¿Es este? 2 × $60 = $120» (no se agregó). |
| Q8 | «bolsa cerezas blanca», «2», «sí», «es todo» | ⚠️ | «2» sobre la confirmación → «no entendí» (la cantidad dicha en ese momento se perdió); «sí» → pregunta ¿cuántas piezas?; «es todo» → «Todavía no llevas ningún artículo». Correcto en lo que no hizo; sin agregar nada de más. |

## Lo que se comprobó del Paso 3

- ✅ **«quiero 1» ambiguo** (Q1, Q2): el sistema pregunta una cosa a la vez y no adivina.
- ✅ **Nombre/«ref»** no se pudo forzar desde el simulador (no se puede obligar a la IA a equivocarse de ref); queda para revisar en logs de QA («ref … corregida por nombre»).
- ✅ **Temperatura 0.1**: no se puede ver desde la respuesta; pendiente confirmar en logs que el turno con «LO QUE EL SISTEMA ESTÁ ESPERANDO» salió con 0.1.
- ⏳ **Caducidad de 30 min**: no probada (hay que esperar el rato real).
- Sin datos inventados, sin artículos agregados sin confirmación, precios de tabla en todas.

## Huecos nuevos encontrados (no se corrigieron)

1. **«es todo» con una ELECCIÓN pendiente y carrito vacío suelta la elección** (Q1, Q7): la IA contesta y a veces escoge la opción 1 por su cuenta. Es el mismo hueco que ya se cerró para la CONFIRMACIÓN (re-preguntar sin perder la espera); falta cerrarlo para la elección.
2. **Una cantidad dicha mientras hay una confirmación «¿Es este?»** («2») no se toma como cantidad: se pide sí/no y la cantidad se pierde (Q2, Q4, Q8).
3. **Varios artículos en un mismo mensaje** (Q3): solo se atiende el primero; el segundo no queda en una lista del sistema.
4. «cualquiera» tras 2 repeticiones deja que la IA elija (luego el sistema confirma): aceptable, pero conviene decidirlo con el dueño.
