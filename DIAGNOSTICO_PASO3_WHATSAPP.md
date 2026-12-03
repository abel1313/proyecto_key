# Diagnóstico del Paso 3 — bot de WhatsApp (intención en JSON y validación en el sistema)

> **Qué es este documento.** Lectura del código de la rama `feature/whatsapp-cloud-api` (50968df7)
> para ubicar exactamente qué falta del Paso 3, después de cruzar el bot con investigación sobre
> bots de pedidos con LLM (tracking de estado, salida estructurada, referencias ambiguas).
>
> **Qué NO es.** No es resultado de QA: no se ejecutó el simulador, no se hicieron llamadas al
> modelo, no se probó nada contra la base. Todo lo de aquí sale de leer el código.
>
> **Estado del repo al escribirlo.** No se modificó código; este es el único archivo nuevo.

---

## 1. Corrección a la primera impresión

Al revisar el bot desde fuera parecía que "no había nada estructurado". El código dice lo
contrario. Tres cosas que conviene dejar asentadas porque cambian el tamaño del Paso 3:

| Parecía | Realidad en el código |
|---|---|
| El catálogo no tiene identificadores, por eso la IA "pierde el #" | **No.** El prompt de WhatsApp entrega cada artículo con su `[ref N]` y el modelo debe escribir esa ref en la marca |
| No hay salida estructurada: es texto libre | **Hay un protocolo propio**: el modelo emite JSON dentro de marcas (`##ARTICULO{...}##`, `##PEDIDO{...}##`, `##QUITAR{"ref":123}##`, `##FOTO{"ref":123}##`, `##CANCELAR[123]##`…) y `InterpreteDeMarcas` lo parsea |
| "Todo junto" es imposible con el contrato actual | **No.** `InterpreteDeMarcas.leerArticulos()` devuelve una **lista**: acepta varias marcas, una marca con lista `[{…},{…}]` y objetos seguidos `{…},{…}` |

Lo que sí se confirma: en `ChatbotBase` (líneas ~607-610) la llamada al modelo va con
`temperature 0.7`, `max_tokens 500` y **sin** `response_format` en ninguna clase del paquete
`chatbot`.

## 2. Lo que ya está construido

Es más de lo que el plan sugiere, y conviene no rehacerlo:

- **Estado persistido por clave.** Tabla `whatsapp_estado_compra` (`cliente_id`, `clave`, `valor`
  JSON, `actualizado_at`), con `EstadoPorCliente<V>` como fachada tipada. Sobrevive a reinicios.
- **"Qué espera el sistema" ya existe**, como banderas separadas: `confirmacionPendiente`,
  `eleccionPendiente`, `articuloEsperandoCantidad`, `carritoMostrado`, y las fases de identidad y
  datos.
- **Desambiguación por código duplicado (R34).** `leerOpcionesPorCodigo(codigo)` devuelve la lista;
  si hay más de una se pregunta cuál, con `seOfrece()` y comparación de precios.
- **Elección por nombre.** `eleccionPorNombre` compara las palabras que **no** comparten todas las
  opciones: distingue "la rosa" de "la negra" sin leer números.
- **Candado contra ref equivocada.** `LineaSolicitada.coincideCon(nombreReal)`.
- **La IA no agrega al carrito.** El sistema valida contra la base y pregunta "¿Es este?".
- **Guardián de la prosa.** `GuardianDeRespuestaIa` impide que la IA afirme que agregó algo o que
  hable de la meta de campaña.

## 3. Los tres huecos reales

### Hueco A — `coincideCon` es demasiado permisivo (el más caro)

```java
// LineaSolicitada.coincideCon(nombreReal)
// "basta con que compartan una palabra de 3 letras o más"
for (String d : dichas) for (String r : reales)
    if (d.equals(r) || d.contains(r) || r.contains(d)) return true;
```

Con el catálogo real esto falla justo donde duele: **"Bolsa cereza mano" y "Bolsa cereza crossbody"
comparten "bolsa" y "cereza"**, así que una ref equivocada entre esas dos **pasa el candado**. Y si
el modelo omite `nombre`, `dichas.isEmpty()` devuelve `true`: se acepta sin comparar nada.

Es el error clásico: el modelo devuelve la descripción correcta con el renglón vecino, y en una
lista larga eso cambia el precio sin que nadie lo note.

**Arreglo propuesto**, todo en dominio puro:

1. Reutilizar la lógica de `eleccionPorNombre`: comparar solo las palabras **distinguibles** (las
   que no comparten todas las opciones), no cualquier palabra.
2. Cuando la ref y el nombre no coincidan, **no rechazar: re-resolver la ref desde el nombre**
   buscándolo en el catálogo que vio el modelo. El nombre gana al número; si el nombre no está en
   el catálogo, ahí sí se descarta.
3. Si no haya `nombre`, no aceptar a ciegas: confirmar explícitamente o descartar.

### Hueco B — se decide a temperatura 0.7 y sin esquema

`temperature 0.7` está bien para conversar y mal para decidir: la misma frase puede producir marcas
distintas en dos corridas. Y `max_tokens 500` es justo el límite donde una respuesta con varios
`##ARTICULO##` más texto puede cortarse a media marca — y una marca rota se **ignora en silencio**,
así que el síntoma que ve el dueño es "el bot no me entendió", no un error.

Dos caminos:

| | Qué se hace | Ventaja | Costo |
|---|---|---|---|
| **A. Temperatura dinámica** | `0` cuando hay algo esperando (`eleccionPendiente`, `confirmacionPendiente`) y `0.7` cuando el cliente solo navega | Un cambio en `ChatbotBase`, sin tocar contratos | La prosa de los turnos de decisión queda más seca |
| **B. Clasificador aparte** | Puerto nuevo (`ClasificadorDeIntencionPort`) con `response_format: json_schema`, `temperature 0`, modelo barato; el cerebro actual sigue redactando | Separa decidir de conversar; sin riesgo de truncar; no toca `ChatbotBase` ni los otros tres canales | Una llamada más por turno (latencia y costo) |

Recomendación: **A primero** (barato y mide el efecto), **B** si la prosa a 0 no gusta. Si se va a
B, el esquema debe salir de un `record` de Java y **no tener campos de precio, stock ni total**: si
no existen en el esquema, el modelo no puede inventarlos.

### Hueco C — "quiero 1" después de opciones es precedencia, no lenguaje

En `PedidoPorWhatsappService`, `eleccionPendiente` se atiende **antes** (líneas ~1049-1056) que
`articuloEsperandoCantidad` (línea ~1102). Y `ELIGE_NUMERO` acepta los prefijos
`quiero|dame|me llevo|la|el|opcion…`, así que **"quiero 1" entra como opción 1**.

El comentario de `eleccionPorNombre` dice lo contrario de lo que hace el pipeline: *"No lee números
(ahí el «1» es la cantidad)"*.

**Regla propuesta**, chica y segura: si el número cabe como opción **y** además hay una cantidad
plausible en juego, no elegir: preguntar en una línea ("¿la opción 1, o 1 pieza?"). Si dice solo
"1" sin verbo de querer, es la opción; si dice "quiero 1 de…", es cantidad.

## 4. Lo único que falta verificar (y cómo)

No se sabe todavía si un mensaje como **"quiero 2 de la de cerezas y 1 del otro"** muere en las
reglas fijas (antes de la IA) o llega al modelo. El protocolo soporta la lista; falta ver el camino.

Se resuelve con **una** corrida al simulador y leer la traza:

- si el turno sale como `SISTEMA` sin `IA`, el corte está en las reglas fijas;
- si sale `IA (descartada…)`, está en el parseo o en `coincideCon`.

## 5. Orden de ataque (del más barato al más caro)

1. **Endurecer `coincideCon`** y re-resolver la ref por nombre. Dominio puro, sin infraestructura, y
   ataca el error más caro (precio equivocado).
2. **Temperatura dinámica** en el turno de decisión.
3. **Revisar `max_tokens`** para que una marca no se corte a media escritura.
4. **Regla de desambiguación para "quiero 1"**.
5. **Caducidad de los estados**, usando el `actualizado_at` que ya existe (no hace falta migración).
6. Solo si hace falta: clasificador aparte (camino B).

## 6. Casos de prueba para el Paso 5

| Caso | Entrada | Esperado |
|---|---|---|
| Ref equivocada entre hermanas | `ref` de "Bolsa cereza crossbody" con `nombre` "Bolsa cereza mano" | re-resuelve a mano, o descarta; nunca cobra la otra |
| Varios en un turno | "2 de la de cerezas y 1 del otro" | dos líneas en la venta en curso |
| Referencia ordinal | "el primero" / "la segunda" | la opción correcta |
| Atributo | "la rosa" | la que se distingue, no la primera |
| Ambigüedad del 1 | "quiero 1" con dos opciones | pregunta en vez de elegir |
| Código duplicado | un código con tres artículos | los tres con sus atributos y pregunta cuál |
| Marca sin nombre | `##ARTICULO{"ref":5,"cantidad":1}##` | confirmación explícita, no silencio |
| Marca truncada | respuesta cortada a media marca | se detecta, no se ignora en silencio |
| Fuera de catálogo | "la de cerezas" sin cerezas | dice que no hay, no inventa |
| Estado caducado | respuesta 40 minutos después | reinicia el flujo sin perder el carrito |

## 7. Fuentes de la investigación cruzada

- `nachixxs/whatsapp-order-agent` — slots fijos, historial propio con marcas `[dato_faltante: X]`,
  una sola acción por turno y el código redactando la respuesta.
- `Shan091/sales_agent` — "el LLM nunca decide un monto": precio de tabla, nombre ambiguo se
  descarta, guardrail que recalcula el pedido y rechaza discrepancias.
- "Don't let the LLM write the price" — esquema **sin campo de precio**, el modelo repite nombre
  junto al índice y el servidor **corrige el índice por el nombre**.
- Spring AI, *Output Converters* — `.entity(Record.class)`; el converter es *best-effort*, hay que
  validar aparte.
- arXiv 2509.16107 — los LLM tienden a comprometerse con una interpretación en vez de pedir
  aclaración: la ambigüedad se resuelve en código.
