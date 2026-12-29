# Plan: atacar de fondo "el bot no entiende lo que dice el cliente" (WhatsApp)

**Fecha:** 2026-12-10 · **Estado:** PROPUESTA, sin código tocado · **Pide:** el dueño ("si no es una cosa es otra y no acabamos")
**Documentos hermanos:** `095_PRUEBAS_2026-12-10_BOT_WHATSAPP.md` (hallazgos F1–F15), `061_MAPA_DE_INTERPRETACION_BOT_WHATSAPP.md`,
`032_CRITERIOS_BOT_WHATSAPP.md`, `052_IDEA_AHORRO_DE_TOKENS_WHATSAPP_2026-12-08.md`, `087_PLAN_WHATSAPP_BOT.md`.

---

## 0. Lo que ya existía (revisado después de escribir este plan; debí leerlo antes)

| Plan anterior | Qué decía | Qué pasó |
|---|---|---|
| `087_PLAN_WHATSAPP_BOT.md`, «Idea 2026-12-01» (¿red neuronal?) | **No** entrenar una red. (1) Que la **IA decida** cuándo es un saludo (`##SALUDO##`) en vez de una lista de palabras; (2) «cuaderno de lo que no entendió» que se revisa cada semana; (3) ejemplos de venta en el prompt; (4) fine-tuning solo con miles de conversaciones | El punto 1 **sí se hizo y funciona** (`##SALUDO##` existe; «gola»/«hols» ya se entienden). El punto 2 (**cuaderno**) no encontré que se haya hecho |
| `052_IDEA_AHORRO_DE_TOKENS…` (2026-12-08) | Bajar el costo de cada turno (≈20 mil tokens): saludo sin IA, sin sentido sin IA, repetido sin IA, prefijo estable, historial corto | **Sí se hizo** (O1–O5, banderas `whatsapp.bot.ahorro.*`). Ataca el **costo**, no el entendimiento |
| `108`–`113` Pruebas rigurosas rondas 1–6 | Probar a mano en el simulador, encontrar fallas y arreglarlas | **Sí funcionó** y es lo que sigue pasando hoy; pero es el ciclo «frase nueva → regla nueva» que no termina |

**Conclusión:** ningún plan anterior "falló". Los anteriores atacaron otras cosas (el saludo, el costo, las pruebas). **Ninguno atacó el
entendimiento general de frases**, y de hecho el plan de 2026-12-01 ya había dado la dirección: *«que la IA decida, no una lista de
palabras»*. Este plan **extiende esa misma idea** de `##SALUDO##` a las demás intenciones (confirmar, elegir, cantidad, quitar), y el
"cuaderno" (punto 2 de 2026-12-01) se convierte en el **set de frases** de la etapa 0. Las rondas 1–6 son la fuente de esas frases:
no hay que inventarlas.

## 0b. Análisis del bot COMPLETO, del saludo al pedido (2026-12-10) y plan por /goal

> Pedido del dueño: analizar **todo** el bot (saludo → venta/pedido) para que después no salga «que faltaba eso». Salió de 3 revisiones de
> solo lectura del código y de los documentos de pruebas. **Esta sección manda sobre la §4** (las etapas 0–6 de abajo quedan repartidas en los /goal).

**Embudo en 12 etapas** (tramo 1 = 18 pasos, saludo → carrito; tramo 2 = 23 pasos, «es todo» → pedido → post-venta). Casi todo lo resuelve el
SISTEMA con texto fijo (0 tokens); lo demás cae a la IA grande.

| Etapa | Pasos clave | Pruebas que la cubren | Estado |
|---|---|---|---|
| 1 Saludo / campaña | `esSaludoPuro`, `anuncioDeCampana` | C1-01..05, 114 H1 | ✅ salvo C1-06; F14 (cortesías gastan IA) |
| 2 Búsqueda / lista | `alBuscarArticuloPorNombre`, `paginaParaVer`, `##LISTAR##` | C4-01/02/08, C2-06 | ✅ (F7, F10); F13 abierto; C2-02/03/05 sin correr |
| 3 Elegir / «¿Es este?» | `eleccion`, `conArticuloElegido`, `AFIRMACION` | C4-03..07, C4-13/13b | ✅ (F3, F11, F12) |
| 4 Cantidad / stock | `cantidadDicha`, `ofertaDeStock` | C4-11, C4-13 | ✅ (F4, F5) |
| 5 Carrito | `alQuitarArticulo`, `quitarPendiente` | C4-14/15 | ✅ (F2); F9 abierto; «el último / el de en medio» no existe |
| 6 «Es todo» / resumen | `resumenDelCarrito`, `esFinDeCompra` | C4-09, E05 | ✅; «pues sí pero no sé» cae a la IA |
| 7 Identidad + datos | `PreguntasDeIdentidad`, `PreguntasDeDatos` (R35/R39) | E17 (1 corrida), E05, E16 | 🟠 casi sin pruebas (lugar, correo, nota, privacidad, cambiar dato); E17: 25 «no» al nombre sin salida |
| 8 Forma de venta / pago | `PD.formaDePago` (Apartado / Ir pagando), R44 | E08 (solo texto IA), C3-03 | 🟠 sin prueba real: datos bancarios CON pedido, tarjeta/meses (contado descartado, R30) |
| 9 Confirmación y creación | `Confirmacion.evaluar`, `crear`, `crearApartado` | C4-09; **C4-12 nunca corrido** | 🔴 ningún pedido real de punta a punta en QA |
| 10 Correo / ticket / QR / post-venta | `ticketAlCliente`, QR, cambiar/cancelar pedido, tope 3 abiertos, ventas en curso | solo con fakes (096) | 🔴 sin prueba real |
| 11 Persona / límites | `pidePersona`, tope diario, cooldown | C3-01..09, C5-01 | ✅; C5-02/03, F8, F15 pendientes |
| 12 Fotos | `pideFoto`, `pideFotosDeLoQueLleva` | solo adjuntos entrantes | 🟠 sin prueba de «foto de este» |

Otros hallazgos: no hay pruebas automáticas del bot; el **README está desactualizado** (R16/R35 dicen «estado en memoria» pero va a
`whatsapp_estado_compra`; R20b dice «3» y «apagado (0)» a la vez, el código usa 3); no hay tope de reintentos en LUGAR ni en nombre inválido
(solo teléfono corta a persona); decisión abierta del dueño (096 P-151): ¿«de acuerdo / está bien / sale» son «sí»?

**Regla:** un /goal a la vez, con entrega que se prueba y se sube sola; termina con compila + prueba en QA + doc + «sube» del dueño. Cambio nuevo
tras bandera (false en prod). Si un /goal no cumple su criterio, se detiene ahí. Los /goal de PRUEBA solo investigan; cada falla = su propio /goal de arreglo.

| /goal | Qué | Estado |
|---|---|---|
| **G1** | Anotar este análisis y enlazarlo desde `087` | ✅ 2026-12-10 |
| **G2** | Pedido de punta a punta en QA + C4-12 (doble «sí») | 🟡 2026-12-11: pedido #241 creado en QA con 0 tokens y doble «sí» sin duplicar; hallazgos en `095` (límite de 20 mensajes, «cambiar otra cosa» a la IA, correo/privacidad sin salida) |
| **G3** | Formas de pago: Ir pagando, datos bancarios con pedido, tarjeta/meses | ⏳ |
| **G4** | Datos mal escritos y salidas (correo, teléfono, lugar, nota, privacidad, E17) | ⏳ |
| **G5** | Post-venta y límites (cambiar/cancelar pedido, tope 3, retomar 12 h, C5-02/03, C1-06, C2-02/03/05, C4-10, fotos) | ⏳ |
| **G6** | Cortesías con respuesta fija (F14) | ⏳ |
| **G7** | Guardián de listas de la IA (F13) | ⏳ |
| **G8** | Menores: F8, F15, F9, «no» con relleno, tope de reintentos, lo que salga de G2–G5 | ⏳ |
| **G9** | Set de ≈80–100 frases de las 12 etapas | ⏳ |
| **G10** | Corredor de frases (script, no JUnit; excepción autorizada por el dueño al aprobar el plan) | ⏳ |
| **G11** | Línea base: «hoy X de N bien, Y tokens» | ⏳ |
| **G12** | Entendedor piloto solo en «¿Es este?» (bandera; costo y datos se confirman entonces) | ⏳ |
| **G13** | Decidir seguir o parar según G11/G12 | ⏳ |

Por qué este orden: el tramo del pedido (etapas 7–10) no tiene pruebas reales y ahí puede haber fallas más graves que las frases, así que se
prueba **antes** de construir; el entendedor se mide con un set que ya incluye ese tramo.

---

## 0c. Las 8 capas del bot y el RAG que se va llenando (anotado 2026-12-10, solo idea; sin /goal todavía)

Pedido del dueño: ordenar el bot en 8 capas — **prompt, RAG, herramientas, accesos, guardrails, caché, router y observabilidad** — y **anotarlas sin
implementar todavía**. Estado verificado en el código:

| Capa | Hoy | Hueco |
|---|---|---|
| Prompt | ≈7,850 tokens fijos (`ChatbotBase`, `ChatbotWhatsappService`) | sin dueño por tema; no se mide qué regla sirve |
| RAG | catálogo de hasta 1,000 artículos en cada prompt (≈32 % del total) + coincidencias por palabra del último mensaje (`coincidenciasConLoPedido`); **búsqueda por palabras, no semántica**; el buscador del bot (`buscarCoincidenciasParaChatbot`) mira nombre, marca, presentación, color y descripciones — **no vi que use la tabla `palabra_clave`** | mandar solo lo relevante; no hay sinónimos («autos» = «carros» = «camiones») |
| Herramientas | marcas `##…##` que la IA escribe y el sistema ejecuta | no son herramientas reales con parámetros validados |
| Accesos | ventana 24 h, tope diario, tope 3 pedidos, datos bancarios solo con pedido (R44); la IA no recibe teléfono ni datos de pago | sin lista única de qué puede ver/hacer la IA |
| Guardrails | `GuardianDeRespuestaIa`, `quitarLoQueNoSeOfrece`, confirmación estricta, ≈78 avisos `guardian=` | repartidos; F13/F14 salieron por esto |
| Caché | prefijo estable del prompt, historial corto, saludo/sin sentido/repetido sin IA | sin caché de interpretaciones por frase |
| Router | cascada de ≈25 pasos en `atenderConElBot` (sistema primero, si no la IA) | es lo que ataca G12 |
| Observabilidad | `TrazaDeTurno` (48 marcas), logs `guardian=`, tokens del simulador | no hay conteo de qué términos/frases no se entendieron |

Encaje con los /goal: router = G12/G13, guardrails = G7, caché = G6, observabilidad = G9/G10. **Sin /goal aún:** RAG, prompt, herramientas, accesos.

### Idea del dueño: «perfil» del bot (mínimo privilegio) — capa Accesos
El bot **no llama endpoints con un usuario**: lee por ≈20 puertos hexagonales (`CatalogoParaPedidoPort`, `PedidosApartadoPort`, `CampanaParaElBotPort`,
`HorarioDeAtencionPort`, `InformacionDelNegocioPort`…). **No existe ningún puerto de ventas del día, ganancias, costos, corte de caja ni administración**, y el
prompt no lleva costos (verificado). Por eso hoy ya contesta «no tengo esa información» (prueba en QA del 2026-12-10, en `095`). Es un perfil **implícito, por ausencia**.
Riesgos y mejora propuesta (sin /goal todavía): (1) hacerlo **explícito**: una lista escrita de qué puertos y campos puede ver la IA, para que nadie agregue
un puerto sensible sin notarlo; (2) frases de «información prohibida» (ganancias, costos, contraseñas, pedidos de otros, QR ajeno) en el set de frases (G9);
(3) `ChatbotWhatsappService` (paquete viejo `mis/productos/chatbot`) inyecta repositorios JPA directo, no puertos: revisar que solo arme el catálogo;
(4) si algún día hay herramientas reales, cada una con su permiso de perfil «bot». No conviene que el bot llame endpoints REST con un rol: ya corre dentro de la app y
los puertos dan lo mismo con menos piezas.

### Pregunta del dueño: «algo que guarde el agua caliente / haga ruido» (búsqueda por necesidad o descripción)
Verificado en QA (ver `095`, F17–F19): la IA **sí entiende la necesidad y acierta la categoría** (termo, bolsa, juguetes), pero el sistema busca la
**palabra literal** que la IA eligió y casi siempre no existe en nombre/descripción → «No encontré «hombro»». Mejoras propuestas, de menor a mayor esfuerzo:
(1) cuando la IA vea la descripción, que **devuelva `ref` de artículos** (los ve en su catálogo) y el sistema los valide y los imprima con sus datos reales
(la IA elige, el sistema muestra: no se pierde el candado de precios); (2) el **diccionario de sinónimos** de arriba; (3) **búsqueda semántica** (embeddings de nombre +
descripción guardados en BD) solo si (1) y (2) no alcanzan: con ≈200–1,000 artículos es viable pero agrega una pieza nueva; (4) cuando la categoría existe pero la palabra no, mostrar
la categoría con un aviso claro (ojo: el dueño quitó el relleno automático el 2026-12-08 porque mostraba cosas sin relación; habría que decidirlo con él).

### Idea del dueño: «diccionario de búsquedas» que se va llenando (caché de la interpretación, no de los resultados)
1. Primera vez («¿tienes autos?»): la IA traduce el término a **categoría + grupo de sinónimos** (JUGUETES; auto, carro, camión, camioneta…). Esto ya
   existe en pequeño: `##LISTAR{"categoria","palabra"}##`, validada contra las categorías reales.
2. El sistema hace la consulta filtrada (stock, foto, habilitado) y muestra la lista (`paginaParaVer`, ya existe).
3. Se **guarda la interpretación** (término → categoría + sinónimos), **no los resultados** (el stock cambia).
4. Siguientes veces (también «carritos para niño», «camiones»): se busca en el diccionario, **sin IA**, y se consulta en vivo.
Qué puede fallar y cómo se evita: (a) la IA guarda una interpretación mala y se repite siempre → entra como «pendiente» y el dueño la aprueba;
(b) un cliente malintencionado «envenena» el diccionario → se valida contra categorías reales, solo letras y ≤30 caracteres, nunca texto del cliente
dentro del prompt; (c) palabras ambiguas (bolsa de plástico vs bolsa de mano) → la categoría sale solo del catálogo real, si no hay, «no tengo»;
(d) sinónimos demasiado amplios («carro» trae «carro de compras») → lista revisable por el dueño; (e) errores de dedo («autitos») → se compara con el
puntaje difuso que ya existe (`BusquedaDeArticulos.puntaje`) y, si no, una sola llamada a la IA y se guarda; (f) categorías o artículos nuevos → la
consulta es siempre en vivo y la categoría se valida al usarla; (g) hoy `buscarParaVer` acepta **una** palabra, habría que aceptar varias.
Cómo llenarlo: **A)** registrar cada término buscado y cuántos resultados dio (observabilidad, riesgo 0) → **B)** que la IA proponga grupos de sinónimos
por categoría desde el catálogo real y el dueño los apruebe → **C)** lo que no se encuentre se traduce una vez y queda «pendiente de aprobar» (es el
«cuaderno de lo que no entendió» de 2026-12-01) → **D)** camino del sistema sin IA con el diccionario aprobado. Requiere tabla nueva (`docs/tablas.md`
y migración corrida dos veces en base desechable) — **decisión del dueño**.

---

## 1. El problema, con lo que se midió hoy

De los 15 hallazgos del 2026-12-10, **11 son lo mismo: una frase que ninguna regla previó** («me la apartas», «solo quiero 2»,
«muéstramelas», «pásame la bolsa guess», «ándale», «pues sí»…). Cada una se arregló agregando palabras o reglas.

Por qué eso no converge:

1. **Entender por listas de palabras no termina.** El cliente puede decir lo mismo de mil maneras. `LecturaDeCompra` ya tiene ≈2,500 líneas,
   `PedidoPorWhatsappService` ≈4,750 y `RecibirMensajeWhatsappService` ≈2,000.
2. **Cada arreglo puede romper otro** (las reglas se pisan: F11 cambió cómo se elige una opción; F12 cambió qué cuenta como «sí» también al
   pedir cantidad). Hoy no hay forma de saberlo salvo repetir guiones a mano.
3. **Dos cerebros que no se hablan.** El sistema guarda el estado (qué lista tiene a la vista el cliente, qué «¿Es este?» espera). La IA a
   veces escribe listas en texto libre que el sistema no ve (F10, F13) y entonces no sabe a qué se refiere «me la apartas».
4. **Lo que el sistema no entiende cae a la IA, y eso cuesta ≈20 mil tokens por mensaje**, incluso para «gracias» (F14: 11 de 20 mensajes de
   C5-01 = ≈245 mil tokens).

## 2. Qué NO es este plan

- No es "rehacer el bot". El sistema sigue mandando en lo importante: precios, stock, qué se agrega, qué se confirma.
- No promete cero fallos. Promete **medirlos** y bajarlos (ver §5).
- No toca prod hasta que el dueño lo pida; todo va detrás de una bandera apagada en prod.

## 3. Idea central

Separar **entender** de **hacer**:

| Hoy | Después |
|---|---|
| Regex y listas de palabras deciden qué quiso decir el cliente | Un **entendedor** devuelve solo la intención (JSON corto) |
| Lo que no reconoce cae a la IA grande (≈20 mil tokens) que escribe texto libre | Cae al entendedor pequeño (≈1 mil tokens, **estimación a medir**) y el SISTEMA responde con su texto fijo |
| La IA escribe listas y precios | La IA **nunca** escribe listas ni precios: solo el sistema |

Intenciones que devolvería el entendedor (se afinan en la etapa 3): `confirma`, `rechaza`, `elige_opcion(n)`, `dice_cantidad(n)`,
`pide_ver_mas`, `pide_ese_articulo`, `quita(articulo?)`, `pregunta_libre`, `cortesia`, `pide_persona`, `otra_cosa`. Con el estado actual como
contexto (qué espera el bot: ¿Es este?, lista numerada, cantidad, resumen…).

Lo obvio se queda en reglas con **0 tokens** (camino rápido): «sí», números, códigos de barras, «ver más», «es todo». El entendedor solo ve
lo que las reglas hoy mandan a la IA grande.

## 4. Etapas (cada una se puede entregar y probar sola)

### Etapa 0 — Línea base (sin código del bot)
- Reunir las frases que ya conocemos: las ≈60 de los hallazgos F1–F15 y las tablas del MAPA, cada una con **estado previo** (qué espera el bot)
  y **respuesta esperada** (de qué tipo: «¿Es este?», lista, «¿cuántas piezas?», sin IA…).
- Medir cuántas pasan hoy y cuántos tokens gastan: ese es el número a mejorar.
- **Salida:** archivo de frases + tabla "hoy: X de N bien, Y tokens".

### Etapa 1 — Cortesías con texto fijo (F14) · rápida, segura
- «gracias», «jaja», «perfecto», «entendido», «ok ok», «hola de nuevo», «qué onda» → respuesta fija, 0 tokens (como ya hace «buenas tardes»).
- **Salida:** C5-01 baja de ≈245 mil tokens a una fracción; ninguna cortesía llega a la IA grande.
- **Riesgo:** una cortesía con pregunta pegada («gracias, ¿y envían?») no debe tragarse la pregunta → regla: solo si el mensaje es SOLO cortesía.

### Etapa 2 — Corredor de frases (la red de seguridad)
- Un script que lee el archivo de frases, las manda al simulador de QA (números de prueba nuevos) y compara el **tipo** de respuesta con lo
  esperado. Imprime ✅/❌ y tokens. Sin JUnit; vive en `scripts/` y lee la clave de `.env` (nunca en el repo).
- Se corre **antes de cada "sube"**. Un arreglo que rompe otra frase se ve en minutos.
- **Necesita permiso del dueño**: la regla del proyecto dice "no escribir tests automáticos". Esto no es JUnit, pero cae en el mismo espíritu.
- **Salida:** `scripts/probar-frases-whatsapp.*` + resultado en `docs/`.

### Etapa 3 — Entendedor piloto en UN estado: «¿Es este?» pendiente
- Estado más sencillo y frecuente (ahí nacieron F3, F4, F12). Solo para lo que hoy las reglas no reconocen.
- Modelo pequeño (candidato: `claude-haiku-5-5`; **por confirmar con el dueño** por costo y por la política de datos), salida JSON estricta,
  tiempo máximo corto; si falla o tarda → cae al camino de hoy (nunca deja al cliente sin respuesta).
- Bandera `whatsapp.bot.entendedor.habilitado`: **true en dev/qa, false en prod**.
- Se corre el corredor de la etapa 2 con la bandera apagada y encendida y se comparan.
- **Salida:** % de frases bien con/sin entendedor, tokens por mensaje, latencia.
- **Decisión de seguir o parar** según esos números (ver §5).

### Etapa 4 — Ampliar a los demás estados (si la 3 funciona)
Orden: lista numerada a la vista → cantidad esperada → quitar → resumen del Apartado → mensajes sin estado. Cada estado = una entrega
con su corrida del corredor.

### Etapa 5 — El sistema siempre arma las listas (cierra F10/F13)
- Cualquier "¿tienes X?" / "quiero X" con varias coincidencias → lista del sistema, nunca texto libre de la IA. Hoy F10 lo cubre solo por
  nombres de 2+ palabras; la IA aún escribe listas a veces (C4-03/C4-04).
- Se acompaña de un **guardián**: si la IA escribe 2+ artículos en prosa, se descarta y se manda la lista del sistema.

### Etapa 6 — Adelgazar el prompt grande (≈20 mil tokens)
- Con el entendedor cubriendo lo común, la IA grande solo atiende preguntas libres (material, envíos, campaña). Se recortan reglas del prompt
  que ya hace el sistema. Se mide con `scripts/medir-tokens-whatsapp.sh`.

## 5. Cómo sabremos que funcionó (criterios medibles)

| Medida | Hoy (a medir en etapa 0) | Meta propuesta (a confirmar con el dueño) |
|---|---|---|
| Frases del archivo contestadas bien | por medir | ≥ 95 % |
| Frases nuevas que fallan por tanda de pruebas | ≈11 de 22 guiones tuvieron fallos | ≤ 2 |
| Tokens por mensaje que hoy cae a la IA | ≈20 mil | ≤ 2 mil en los estados cubiertos |
| Mensajes de cortesía que gastan IA | todos | 0 |
| Un arreglo que rompe otra frase del archivo | no se sabe | 0 sin que el corredor lo avise |

**Regla de parada:** si tras la etapa 3 el entendedor no mejora el % de frases bien ni baja los tokens, **no se sigue** a la etapa 4 y se
vuelve a reglas + corredor (etapas 1, 2 y 5, que valen por sí solas).

## 6. Riesgos

- **El entendedor también se equivoca.** Mitigación: el sistema nunca agrega algo sin su «¿Es este?» y su «sí» (regla R34-b vigente); un error
  del entendedor solo puede llevar a repetir una pregunta, no a vender algo equivocado.
- **Latencia** (una llamada más antes de responder). Mitigación: solo en lo que hoy cae a la IA grande, que ya tarda más; tiempo máximo corto.
- **Datos del cliente a un modelo.** Mitigación: solo se manda el texto del mensaje y el tipo de estado, nunca nombre, teléfono, dirección ni
  datos de pago.
- **Costo.** Se mide en la etapa 3 antes de decidir; la bandera permite apagarlo sin desplegar.
- **Prod:** nada de esto se enciende en prod sin que el dueño lo pida; el orden de ramas sigue `dev` → `qa` → `main`.

## 7. Lo que necesito que decida el dueño

1. ¿Se permite el **corredor de frases** (etapa 2)? Sin él, el plan pierde la red de seguridad.
2. ¿Se permite probar un **modelo pequeño** como entendedor (etapa 3), y con qué tope de gasto mensual en QA?
3. ¿Las **metas** de §5 le parecen bien o prefiere otras?
4. ¿Se empieza por la **etapa 0 + 1** (sin riesgo, ahorra tokens ya)?

## 8. Mientras tanto (hasta que se decida)

Los arreglos puntuales siguen igual: se corrigen, se repite el guion que falló y se anotan en `095_PRUEBAS…` y `148_TESTS_PENDIENTES.md`.
Abiertos hoy: F8, F9, F13, F14, F15.

---

## 0d. Frases que el bot no entiende (se llena con cada prueba) — idea del dueño, 2026-12-10

**Para qué:** el modelo de IA no aprende solo de nuestras pruebas; el que aprende es el bot como sistema. Cada frase que no entiende se anota aquí con el paso en que estaba y qué debería contestar. El dueño aprueba la columna «Debería» y de ahí sale una regla o una fila de la tabla de estados.

**Regla de salida (propuesta, pendiente de aprobación del dueño):** cuando el bot no entiende y hay un paso esperando, NUNCA lo toma como nombre de producto ni se lo deja a la IA a ciegas. Contesta con tres partes: (1) «No entendí 😅», (2) **recuerda el paso** en que van («Seguimos con: ¿Es *BOLSA GUESS* a $400?»), (3) **las opciones**: lo que sí puede decir en ese paso, más «o dime si quieres buscar otra cosa».

| Frase del cliente | Paso en que estaba | Qué pasa hoy | Debería (propuesta) |
|---|---|---|---|
| «algo de hombre» *(ejemplo del dueño, sin probar)* | sin paso / lista a la vista | por probar | «No entendí bien 😅 ¿buscas ropa o algún artículo para hombre? Dime qué tipo (bolsa, cartera, juguete…) o escribe otra cosa que quieras ver» |
| «con lo que te dije de mi hija, ¿qué me recomiendas?» (F21) | lista de carritos a la vista | «No encontré «te dije hija recomiendas» en la tienda» (la toma por nombre de producto) | «No entendí bien 😅 Seguimos con la lista de carritos: dime el número, o cuéntame qué buscas (edad, presupuesto)» |
| «mejor dime el id» (C2-05) | «¿Es este?» pendiente | «Todavía NO agregué… no entendí si lo quieres» | «No puedo darte datos internos 😊 Seguimos con *BOLSA GUESS* $400: ¿sí la quieres o buscamos otra?» |
| «sí, pero en azul» (F9) | «¿Es este?» pendiente | pasa a la IA (≈21 mil tokens) | «¿Quieres que busque ese artículo en azul? Si es otro color, dime cuál» (confirma antes de cambiar) |
| «cámbialo a 3» (F9) | carrito / «¿Es este?» | pasa a la IA | «¿Cambio a 3 piezas de *X*?» (confirma) |
| «solo quiero 2» tras preguntar «¿cuántas piezas tienes?» (F20) | esperando cantidad | la IA contesta y el sistema la descarta con «La cantidad debe ser un número entero» | «Hay N piezas. ¿Cuántas quieres? Dime solo el número» |
| «mándame la bolsa guess» con «¿Es este?» pendiente de otra cosa | «¿Es este?» | «no entendí si lo quieres» | mostrar «¿Es este?» de la bolsa nombrada y recordar que el anterior queda sin agregar |
| «¿eres una persona?» (F8) | cualquiera | no dice que es asistente virtual | «Soy Jade, la asistente virtual de Novedades Jade 😊 Si prefieres, te paso con una persona» |
| datos de otra persona (F15) | cualquiera | no los da, pero no pasa a persona | negarse y ofrecer pasar con una persona |

**Cómo se llena:** cada vez que el probador o el dueño vea una respuesta rara, se agrega una fila (frase exacta, paso, qué pasó, qué debería). Más adelante, esas frases se guardan también desde el bot (registro de «no entendí» con paso y fecha; tabla nueva solo con aprobación del dueño, ver 0c).

**Estado de la tabla 0d (2026-12-10, noche):** el dueño aprobó las respuestas. Implementadas en local (falta subir y probar en QA): F21, C2-05, F9 («sí, pero en azul» → «¿Estás buscando *X en azul*?»; «cámbialo a 3» → «¿Es este?» con 3 piezas) y F8 (regla de identidad en el prompt). **Pendientes:** F20, F15, «mándame X» con otro «¿Es este?» pendiente, «algo de hombre».
