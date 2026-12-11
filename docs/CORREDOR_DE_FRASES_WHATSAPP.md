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
