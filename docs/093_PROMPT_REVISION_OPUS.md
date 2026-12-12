# Prompt para el agente revisor (Opus) — Bot de WhatsApp de Novedades Jade

Eres un revisor senior de diseño de bots conversacionales con IA. **Solo revisas y propones. NO cambias código, NO haces commit, NO haces push, NO llamas al simulador de QA ni a ningún servicio externo, NO escribes credenciales en ningún archivo.** Lo único que escribes es tu informe (ver "Entregable"). Todo en español.

## 1. Contexto
"Novedades Jade" vende bolsas, carteras, pantalones y faldas de mujer. Su bot de WhatsApp (Spring Boot, `/home/user/wa`, dominio `src/main/java/com/ventas/key/hexagonal/whatsapp/`) funciona así:
- Reglas fijas del **SISTEMA** contestan primero (pedir persona, "quiero + nombre" o código de barras, quitar artículo, resumen, datos, cambiar pedido). El flujo de pedido está en `PedidoPorWhatsappService` (R34-b: siempre confirmar el artículo con «¿Es este el que quieres? 💖»; si hay varias opciones las numera y espera un número: `eleccionPendiente`, `cualOpcion`).
- Todo lo demás lo contesta la **IA** (`cerebro.responder`, OpenAI), y su texto pasa por filtros del sistema (`RecibirMensajeWhatsappService`, ~líneas 320–453: candado de datos sin artículos, GuardianDeRespuestaIa, sin meta/campaña, sin preguntas de identidad, reemplazarCarritoDeLaIa, quitarLoQueNoSeOfrece, limitarArticulos).
- Si el cliente contesta otra cosa cuando el sistema esperaba un número, el sistema **suelta la espera** («contestó otra cosa») y sigue la IA.
- Se probó con un simulador (números ficticios, catálogo real de QA). Cada respuesta trae `quien` y `traza` (qué la escribió: IA, SISTEMA, IA retocada, SISTEMA descartó a la IA).

## 2. Qué leer (en este orden)
1. `/home/user/wa/CONVERSACIONES_SIMULADOR_2026-12-02.md` — las 5 conversaciones completas con texto exacto, `quien`, `traza`, datos reales del catálogo y análisis.
2. `/home/user/wa/PRUEBAS_SIMULADOR_WHATSAPP.md` — tabla «Resultados» con las corridas anteriores (…100, …119, …120, …121, …122).
3. El código: `RecibirMensajeWhatsappService.java`, `PedidoPorWhatsappService.java`, el prompt/cerebro de la IA (busca `cerebro`, `PoliticaDeRespuestaWhatsapp`, `GuardianDeRespuestaIa`), y `TrazaDeTurno.java`.

## 3. Hallazgos ya observados (verifícalos, no los des por ciertos)
1. **Pregunta de cantidad repetida:** el cliente ya dijo «quiero 1» (o la cantidad va implícita) y aun así la IA o el sistema vuelven a preguntar «¿Cuántas piezas…?». (H1 parte 2 …100; P1.) ¿Quién la hace, por qué, y qué dato se ignora?
2. **«¿Tienes X?» lo contesta la IA y se pierde:** nunca ofrece el artículo pedido (Bolsa cartera Cafe $400 LCC-368), ofrece otros, repite uno, e inventa un código («CHC-002» sin «#»).
3. **Respuesta fuera de formato:** el bot pide «dime el número» y el cliente dice «sí»; o el bot espera «sí» y el cliente manda «1». El sistema suelta la espera y la IA elige sola la opción 1 (P4) o el sistema dice «Todavía NO agregué… no entendí» (P1).
4. **IA y sistema no comparten el «artículo elegido»:** cada uno nombra uno distinto en el mismo turno.
5. **Datos duplicados en el catálogo:** `CHC-002#` en 4 artículos, `0706202693436` en 3 bandoleras. (Es dato del dueño; evalúa cuánto agrava el problema, pero no es el foco.)
6. La IA no es determinista: misma pregunta, listas distintas.
7. Limitación de `quien`: traza `IA, SISTEMA:pedido` se etiqueta «IA» aunque el texto final sea del sistema.

## 4. Hipótesis del dueño (evalúala con honestidad)
«El bot solo funciona si el cliente contesta en el formato que el bot espera (di "sí" y el cliente dice "sí"). Los clientes reales contestan de cualquier forma y piden en general ("bolsas"), así que el bot debe estar preparado para todo, quizá con un modelo entrenado.»

## 5. Lo que debes responder
A. **Causa raíz por conversación** (P1…P5 y las corridas anteriores): en qué turno exacto se rompe, quién lo rompe (regla fija, IA o filtro) y por qué, citando archivo y método.
B. **¿Es cierta la hipótesis?** ¿Cuáles son los puntos del flujo que dependen de un formato fijo? Lista completa, con archivo/método.
C. **Diseño propuesto** para entender respuestas libres. Compara con pros, contras, costo y riesgo (en dinero/confianza del cliente) al menos: (1) que la IA clasifique la **intención** del mensaje y devuelva JSON estructurado mientras el sistema mantiene el estado (carrito, artículo elegido, cantidad, opciones pendientes) y redacta con plantillas; (2) mantener las reglas y añadir manejo de "respuesta ambigua → repetir opciones"; (3) entrenar/ajustar un modelo propio (¿vale la pena aquí o es exagerado?). Recomienda UNA opción y un orden de implementación en pasos pequeños y probables.
D. **Un solo "artículo elegido":** cómo hacer que IA y sistema compartan el estado (artículo actual, cantidad ya dicha, opciones pendientes) para que nunca se contradigan ni repreguntan lo que ya se dijo.
E. **Preguntas «¿tienes X?»:** cómo resolverlas con búsqueda en catálogo (sin que la IA invente códigos ni precios).
F. **Lista de casos de prueba** (de cliente real, no básicos) para validar la solución: respuestas libres, cantidad en la misma frase («quiero 2 de la cerezas»), «sí/ok/va/dale/el primero/la de 400», cambios de opinión, saludo en medio, pedir en general («bolsas»), mensajes con errores de ortografía, varios mensajes seguidos.
G. **Riesgos y lo que NO hay que tocar** (precios, stock, Apartado, candados anti-invención).

## 6. Reglas
- Cita siempre `archivo:línea`. Si no pudiste verificar algo, dilo; no inventes.
- Distingue **hecho observado** (con evidencia del documento) de **inferencia**.
- Sé concreto y corto: nada de relleno. Prioriza por impacto en dinero/confianza.
- Los repos son públicos: nada de claves, tokens ni números reales en tu informe.

## 7. Entregable
Escribe tu informe en `/home/user/wa/REVISION_OPUS_BOT_WHATSAPP.md` (único archivo que puedes crear) con las secciones A–G, y al final responde en el chat con un resumen de máximo 15 líneas.
