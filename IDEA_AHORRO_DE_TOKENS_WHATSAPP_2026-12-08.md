# Idea: ahorrar tokens del bot de WhatsApp (2026-12-08)

Estado: **idea documentada, NO implementada.** Se retoma después de validar en dev y qa lo que ya está subido.

## Problema
Cada vez que contesta la IA se le manda todo de nuevo: reglas, campaña, categorías/catálogo e historial.
Un «Hola» suelto cuesta ≈ 20 mil tokens (≈ 19,893 medido en el simulador con una sola conversación).
Lo que resuelve el sistema con texto fijo (códigos, resumen, captura de datos, confirmaciones) cuesta 0.
Un turno con dos llamadas a la IA sube más (el dueño vio 36,599 en «quiero una cecy»; no se revisó cuántas llamadas hubo en ese turno).
Con 3 conversaciones en paralelo el simulador suma los tokens de las 3: solo son confiables las corridas de una conversación.

## Lo que propuso el dueño
- No mandar toda la conversación en cada mensaje.
- Guardar en la base tres cosas: lo que dijo el cliente, lo que dijo la IA y el estado de la conversación.
- Mandarle a la IA solo el paso en el que va (ej.: si quiere juguetes, solo los juguetes; si ya va a concretar la venta, solo lo de cerrar la venta).
- Pregunta del dueño: ¿se logra entrenando una red neuronal, o sin ella?

## Respuesta / recomendación
**Sin red neuronal.**
- Entrenarla pide miles de conversaciones etiquetadas (hoy hay pocas), cuesta mantenerla, sus errores son difíciles de explicar y no reduce lo que se le manda a la IA.
- Lo que el dueño describe ya está a medias: el estado vive en `whatsapp_estado_compra` y los mensajes en `whatsapp_mensaje`. Falta recortar lo que se manda a la IA según el paso.

## Cómo se haría (pasos pequeños, uno por vez)
0. **Medir sin cambiar nada** de dónde salen los ≈ 20 mil tokens: reglas, campaña, catálogo/categorías o historial. (No se ha medido: sin esto se recortaría a ciegas.)
1. Mandar solo lo del paso actual (juguetes → solo juguetes; cierre → carrito y reglas de cierre).
2. En vez de la conversación completa: resumen corto del estado + los últimos 3–4 mensajes.
3. Revisar y activar la memoria de prompt (prompt caching) de Anthropic para la parte fija: probablemente el mayor ahorro con menos cambio. No se ha revisado si ya está activa.
4. Más texto fijo sin IA (ej.: un «hola» solo, ahorra ≈ 20 mil tokens por saludo).

## Riesgo
Los candados de precio, stock, Apartado y anti-invención dependen de que la IA vea el catálogo. Si se le manda menos puede inventar o olvidar. Cada recorte se prueba en el simulador (conversaciones de una en una para medir tokens) antes de subirlo, y esos candados no se tocan sin orden del dueño.

## Decisiones
- Decidido: nada de red neuronal por ahora.
- Pendiente (dueño): empezar por el paso 0 (medir) y elegir qué recortar primero.
- El dueño valida primero lo ya subido en dev y qa; después sigue esta idea.

## Medición (O1) — tokens que se gastan por turno
Se mide con `scripts/medir-tokens-whatsapp.sh [URL_BASE] [ETIQUETA]` contra el simulador de QA: una conversación por guion, teléfonos ficticios, solo lee. Hay que repetirlo con la misma etiqueta de guion después de cada objetivo (O2, O3…) para comparar.

### Línea base — QA tal como estaba el 2026-12-08 (sin las mejoras de esta rama)
| Guion | Paso | Mensaje | Quién respondió | Llamadas IA | Entrada | Salida | Total |
|---|---|---|---|---|---|---|---|
| saludo | 1 | Hola | IA | 1 | 19,731 | 17 | 19,748 |
| sin-sentido | 1 | asdfgh | IA | 1 | 19,642 | 28 | 19,670 |
| sin-sentido | 2 | asdfgh (repetido) | IA | 1 | 19,680 | 28 | 19,708 |
| repetido | 1 | quiero juguetes | Sistema tras consultar a la IA | 1 | 17,910 | 32 | 17,942 |
| repetido | 2 | quiero juguetes (repetido) | Sistema tras consultar a la IA | 1 | 18,050 | 30 | 18,080 |
| compra | 1 | quiero una cecy | Sistema | 0 | 0 | 0 | 0 |
| compra | 2 | sí | Sistema | 0 | 0 | 0 | 0 |
| compra | 3 | es todo | Sistema | 0 | 0 | 0 | 0 |

**Lectura:** confirma lo que decía el dueño. Un saludo, un mensaje sin sentido y un mensaje repetido gastan cada uno ≈ 18–20 mil tokens, y lo que resuelve el sistema (artículo encontrado, «sí», «es todo») gasta 0. El «sí acepto» y los datos quedan por medir a mano (el guion automático llega hasta «es todo»).

### Con esta versión (rama `feature/ahorro-tokens-whatsapp`, O1)
Pendiente: hay que desplegar la rama en QA para que el simulador devuelva el desglose por sección (`PROMPT:` en `traza`) y `enMemoria`. O1 solo mide, no cambia respuestas: el total debe salir igual que arriba. Cuando se corra, pegar aquí la tabla (`scripts/medir-tokens-whatsapp.sh "" con-O1`) y el desglose de «Hola» para ver qué sección pesa más (reglas, catálogo, historial…).

### Después de cada objetivo
Repetir el script y anotar una columna nueva por objetivo (O2 saludo, O3 sin sentido, O4 repetido, O5 datos). Meta: saludo, sin-sentido y repetido en 0.

### O2 — Saludo puro sin IA (2026-12-09)
Hecho en la rama `feature/ahorro-tokens-whatsapp` (bandera `whatsapp.bot.ahorro.saludo-fijo`, regla R46). Pendiente medir en QA con `scripts/medir-tokens-whatsapp.sh "" con-O2`: el guion «saludo» debe pasar de 19,748 tokens y 1 llamada a 0 y 0.

### Desglose medido en QA con O1 (2026-12-09): ¿de dónde salen los ≈ 17,700 tokens de un «Hola»?
Línea `PROMPT:` de la traza, ≈ tokens (caracteres / 3.5), primer mensaje de una conversación nueva:
| Sección | ≈ tokens | % |
|---|---|---|
| Catálogo (201 artículos) | 5,647 | 32 % |
| Reglas de pedido + contexto | 3,954 | 22 % |
| Reglas generales (`promptBase`) | 3,903 | 22 % |
| Campaña | 2,641 | 15 % |
| Datos del negocio | 711 | 4 % |
| Cómo «ver» artículos | 435 | 2 % |
| Horario | 275 | 2 % |
| Primer mensaje | 158 | 1 % |
| **Total** | **17,725** | |
Lo fijo (reglas + pedido) pesa ≈ 7,850 y es el prefijo candidato a «memoria de prompt»; el catálogo y la campaña (≈ 8,300) cambian por turno. Con el saludo sin IA (O2) este turno baja a 0.

### O3 — Mensaje sin sentido sin IA (2026-12-09)
Hecho en la rama `feature/ahorro-tokens-whatsapp` (bandera `whatsapp.bot.ahorro.sin-sentido-fijo`, regla R47). Línea base QA: «asdfgh» ≈ 19,670 tokens, 1 llamada. Pendiente medir con `scripts/medir-tokens-whatsapp.sh "" con-O3`: el guion «sin-sentido» debe dar 0 y 0 (el guion manda 2 mensajes; un tercero bloquea el teléfono de prueba por el anti-abuso).

### O4 — Mensaje repetido sin IA (2026-12-09)
Hecho en la rama `feature/ahorro-tokens-whatsapp` (bandera `whatsapp.bot.ahorro.repetido-fijo`, regla R48). Línea base QA: «quiero juguetes» repetido ≈ 18,050 tokens, 1 llamada. Candado: el texto reenviado se revalida con el catálogo de ahora (artículos a la venta y precios); si algo cambió contesta la IA. Pendiente medir con `scripts/medir-tokens-whatsapp.sh "" con-O4`: el 2.º «quiero juguetes» del guion «repetido» debe dar 0 y 0 (el 1.º sigue gastando: es la primera vez).

### Medición con O2 + O3 + O4 desplegados en QA (2026-12-09)
`scripts/medir-tokens-whatsapp.sh "" con-O4` (una conversación a la vez, teléfonos ficticios):

| Turno | Antes (línea base) | Ahora |
|---|---|---|
| «Hola» | 19,748 tokens, 1 llamada | **0 tokens, 0 llamadas** (SISTEMA) |
| «asdfgh» | ≈ 19,700, 1 llamada | **0 tokens, 0 llamadas** (el 2.º seguido cae en el cooldown anti-abuso de 45 s, sin IA) |
| «quiero juguetes» (1.ª vez) | ≈ 18,000 | 18,375 (igual: es la primera vez, sí necesita IA) |
| «quiero juguetes» repetido | ≈ 18,000 | **0 tokens, 0 llamadas** |
| «quiero una cecy» → «sí» → «es todo» | 0 | 0 |

### O5 — Captura de datos por el sistema (2026-12-09): ya cuesta 0, se cierra sin código
Recorrido completo en el simulador de QA (cecy → sí → es todo → sí → quién pide/recibe → nombre → apellidos → lugar → forma de pago → teléfono → correo): **cada paso 0 tokens y 0 llamadas**, incluidas las respuestas que el sistema no entiende (repite la pregunta con texto fijo: nombre con símbolos, correo inválido, forma de pago fuera de opciones). Solo llega a la IA lo que sale del guion del paso (p. ej. una pregunta suelta mientras el sistema espera «sí» al resumen: 1 llamada ≈ 20,000 tokens), y eso es correcto: ahí hay que entender lo que el cliente quiere. No se tocó código.
Pendiente de medir a mano: el último tramo (nota, aviso de privacidad «sí acepto» y confirmación final del resumen).


### Fase 2 — Prefijo estable (2026-12-09)
Hecho en la rama `feature/ahorro-tokens-whatsapp` (bandera `whatsapp.bot.ahorro.prompt-estable`, regla R49). Solo reordena los mensajes `system`: reglas, reglas de pedido, «ver artículos» y datos del negocio primero; catálogo, horario, estado del pedido, campaña y primer mensaje al final. No baja `entrada`; baja el costo porque `enMemoria` debe subir desde el 2.º mensaje que llegue a la IA. Pendiente de medir en QA tras desplegar: `enMemoria` > 0 y mismas respuestas que con la bandera apagada.

#### Medición del prefijo estable en QA (2026-12-09, bandera encendida)
Cinco mensajes seguidos a la IA con teléfonos distintos: 1.º «quiero juguetes» entrada 18,093, en memoria 0 (arranque en frío) · «tienen bolsas para dama» 13,913 con 8,192 en memoria · «a qué hora abren» 20,054 con 8,192 · «cuánto cuesta el envío a Toluca» 20,057 con **16,512** en memoria (82 %). La memoria se comparte entre clientes porque el inicio del prompt ya es igual. Lo que no cambia el conteo de entrada cambia el costo: los tokens en memoria cuestan la mitad en `gpt-4o-mini`. Pendiente: comparar las respuestas con la bandera apagada (requiere cambiar la variable en QA).

### Fase 2 — Historial corto (2026-12-09)
Hecho en la rama (bandera `whatsapp.bot.ahorro.historial-max`, 6 en dev/qa, 0 = apagado en prod; regla R50). A la IA van los últimos 6 turnos; la categoría y los artículos del catálogo se siguen calculando con los 12. Pendiente de medir en QA: la columna «sinMemoria» baja en conversaciones largas y «el azul» sigue entendiéndose.
