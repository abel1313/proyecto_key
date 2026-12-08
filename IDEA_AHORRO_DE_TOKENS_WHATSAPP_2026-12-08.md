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
