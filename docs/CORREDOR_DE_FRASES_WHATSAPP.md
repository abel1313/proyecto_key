# Corredor de frases del bot de WhatsApp

**Autorizado por el dueño el 2026-12-11** ("Autorizo el script"). Es un script de shell, no JUnit; no cambia el bot. Sirve de red de seguridad:
se corre **antes y después de cada cambio** al bot y cualquier frase que cambie de ✅ a ❌ avisa que el arreglo rompió algo.

- Script: `scripts/probar-frases-whatsapp.sh` · Frases: `scripts/frases-whatsapp.tsv` (id, mensajes separados por ` ;; `, lo que debe verse, `0`/`ia` tokens, lo que NO debe verse).
- Uso: `scripts/probar-frases-whatsapp.sh` (todas) o `scripts/probar-frases-whatsapp.sh "" Q-0` (las que traen ese texto en el id).
- Solo habla con el **simulador de QA**; la clave `WHATSAPP_SIMULADOR_CLAVE` sale del `.env` local y nunca se imprime.
- **Teléfonos:** el simulador solo acepta `5215500000NNN` (3 dígitos libres). El script rota 4 bloques de 80 números (100–419); repetir un bloque trae el estado de la corrida anterior (usa `BASE_TELEFONO=5215500000NNN` para otro). Los números 6xx–9xx ya se usaron a mano.
- Cada frase nueva que falle en QA se agrega aquí con su respuesta esperada (así crece el set, hoy 70).
- Costo: lo que cae a la IA gasta ≈13–21 mil tokens; las filas marcadas `ia` lo permiten, las `0` fallan si gastan.

## Línea base (2026-12-11, QA, código actual): 67 de 70 bien · 68,668 tokens
| Frase | Resultado |
|---|---|
| **F14a** «gracias» (tras agregar) | ❌ usa IA (13,483 tokens); responde bien pero gasta |
| **F14b** «jaja» | ❌ usa IA (20,900 tokens); además repite la presentación de Jade y la campaña |
| C4-06i «pues no» | ✅ tras corregir la expectativa del corredor: responde «Va, no agrego *BOLSA GUESS*» (sirve; mi regla era demasiado estricta) |
| Las otras 67 | ✅ (saludo, ¿Es este?, formas de «sí», cantidades, «pásame/mándame», fotos, color, C2, «algo de hombre», F15, carrito, F20) |

Los dos ❌ reales son el hallazgo **F14** (cortesías gastan IA); los demás tokens de la corrida (≈34 mil) son de las filas permitidas con IA (`ia`).
**Primera corrida inválida:** «0 de 70» por teléfonos fuera del rango del simulador (error del script, no del bot).

## Paso D (cortesías fijas) — programado en local, SIN subir
Filas F14a–F14f del corredor. Antes: F14a y F14b ❌ (13,483 y 20,900 tokens). **Después de subir:** repetir el corredor completo; debe quedar 74 de 74 sin gastar tokens en F14a–F14d y F14f, con F14e (cortesía + pregunta) todavía en la IA.

## Corrida del 2026-12-11 tarde (con el paso D y el «no» nuevo ya desplegados en QA)
- **Paso D ✅ en QA:** F14a (gracias), F14b (jaja), F14c, F14d y F14e en **0 tokens** (antes F14a 13,483 y F14b 20,900). «gracias, ¿y envían?» sigue a la respuesta de entregas; «Hola» + «muchas gracias» → «¡De nada!… ¿En qué te puedo ayudar?».
- **«No» nuevo ✅:** «quiero la bolsa guess» → «no» → «Va, *BOLSA GUESS* no la agregué 😊 / Claro 😊 cuéntame, ¿qué otro te gustaría?…».
- **63 de 74 en la corrida completa; 10 de los 11 ❌ eran estado viejo:** el bloque de teléfonos se repitió y los números traían «¿Es este?» de otra corrida. Repetidas con teléfonos nuevos: las 10 pasan. El script ahora no repite bloque en 35 min.
- **Único ❌ real: F14f** «Hola» → «jaja quiero la bolsa guess»: va a la IA (13.5 mil tokens) en lugar de «¿Es este?» del sistema. No la causa el paso D (no es cortesía sola); la fila ahora permite IA y exige que NO diga «De nada». Pendiente de decidir si «jaja» + pedido debe leerlo el sistema.

### Correcciones del mismo día (sin subir)
- Error mío del paso D: «hijo»/«hoja»/«hojo» pasaban por cortesía (regla de risa demasiado amplia). Corregido; fila nueva F14g.
- F14f («jaja quiero la bolsa guess») corregido en `BusquedaDeArticulos.extraer`; la fila vuelve a exigir «¿Es este?» con 0 tokens (fallará en QA hasta que se suba).
- «CARTERA NEGRO sin código» ya no se reproduce en QA (el artículo 5 trae `CLC-002` y se puede elegir y agregar); el nombre repetido con el mismo código es un dato del catálogo (dos variantes), no del bot.

### Corrida del 2026-12-11 (tarde, con las correcciones de risa/F14f ya desplegadas en QA)
- Corrida completa: **65 de 75**. Los 10 ❌: 8 por **502** (QA se redesplegó a mitad de la corrida) y 2 (C4-02g «tienes cross body» con 21 mil tokens de IA y CO-04 «el cross body es verde?» con la lista de azules) que ocurrieron durante ese redeploy.
- Repetidas con teléfonos nuevos, ya con QA estable: **las 12 filas pasan** (C1-0x, S-01, C4-02 a C4-02g, CO-04), todas en 0 tokens. C4-02g y CO-04 no se reprodujeron.
- **F14f ✅** («jaja quiero la bolsa guess» → «¿Es este?» en 0 tokens) y **F14g ✅** («hijo» no recibe «¡De nada!»). F14a–F14e siguen ✅.
- Aviso: no hay una corrida completa limpia de 75 de 75 de una sola vez; faltaría repetirla con QA estable (≈55–95 mil tokens según cuántas filas permiten IA).

### Corrida limpia del 2026-12-11 (QA estable)

75 de 75 bien, 0 mal, sin errores 502. Tokens del último turno sumados: 76,148. Solo usaron IA (por diseño): F14e, F14g, IA-01 y F8. Esto cierra el pendiente de "falta una corrida completa limpia".

### Corrida del 2026-12-11 (noche, QA con el commit 0233f1eb) — 83 de 83 ✅
Se agregaron las filas PE-02 a PE-09 (pedir una persona de seis formas, pedirla con carrito, «gracias» con pedido en curso y «quiero hacer un pedido»). El corredor admite 79 filas por corrida, así que se corrió en dos tandas: **74 de 74 ✅** (76,106 tokens del último turno, solo las 4 filas de IA por diseño) y **9 de 9 ✅** (PE-01 a PE-09; PE-09 usó la IA, 20,972 tokens).
Hallazgo: «quiero hacer un pedido» (sin nada pendiente) cae a la IA (≈ 21 mil tokens); lo contesta bien pero conviene una respuesta fija del sistema («¿Qué artículo quieres? Dime el nombre o el código de barras»).
**No cubierto por el corredor** (por la protección contra un «SÍ» demasiado rápido al resumen): el pedido completo con preguntas de postventa; se probó a mano (pedidos #241, #242 y #243).
**Los cambios locales sin subir** (correo/privacidad, «no, quiero cambiar otra cosa», «es todo» con piezas pendientes, «A nombre de», texto corto de «ya le avisé» y color «pero en azul») NO están en esta corrida: QA todavía no los tiene (comprobado: «pero en rojo» después de agregar sigue yendo a la IA).

### Corrida del 2026-12-11 (noche, QA con el commit d793eda9) — 85 de 85 ✅ (tras ajustar 2 expectativas)
Tandas: 74 filas base (73 ✅ al primer intento) + 11 (PE-01 a PE-09 y CL-01/CL-02). **CL-01 y CL-02 ✅** (el color «sí, pero en azul» y «pero en rojo» con la lista de azules a la vista, ya desplegado).
Los ❌ de la corrida no eran del bot:
- **PE-02 a PE-07:** era hora fuera del horario de atención y el bot contesta la otra versión del texto («Ahorita no hay una persona disponible…, ya le avisé al equipo»); la expectativa ahora acepta las dos.
- **C4-11a:** «3 piezas» de la bolsa guess: el stock de QA bajó a 2 porque los pedidos de prueba (#241 a #244) apartaron piezas, y el bot contesta bien «solo tengo 2 piezas»; la expectativa acepta eso. (La repetición con un teléfono nuevo dio ✅; el primer ❌ fue un bloque de teléfonos repetido.)
**Efecto de las pruebas manuales:** los pedidos #241, #242, #243 y #244 quedaron creados en QA como apartados de prueba (correos `…@example.com`) y restan stock de la BOLSA GUESS; conviene cancelarlos desde Sistema → Pedidos en QA si estorban.

### Corrida del 2026-12-11 (noche, QA con el commit ba6fe05f) — 93 de 93 ✅
Se agregaron las filas CN-01 a CN-08 (cambiar las piezas de lo ya agregado: «mejor cámbialo a 2», «mejor 2», «cámbialo a 1», «a 9» → «solo tengo», «a 0» → «quita», «déjalo en 1», con 2 artículos → «¿De cuál…?», «cambia la bolsa guess a 2»). **CN-01 a CN-08 ✅, 0 tokens.** Corrida completa en tres tandas con teléfonos 600, 700 y 760: **74 de 74** (76,925 tokens del último turno, solo las filas de IA por diseño), **18 de 19** (la que falló, CN-03, fue «sin JSON»: QA no respondió ese instante; repetida con un teléfono nuevo, ✅). F9 queda cerrado.
