package com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaPedida;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BorradorDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaSolicitada;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.RespuestaDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.SolicitudDePedido;

import java.time.Instant;
import java.util.Optional;

/**
 * Lo que el bot de WhatsApp hace con un pedido (reglas R16 a R21): validar lo que propone el modelo, mostrar el
 * resumen, esperar el «sí» del cliente y crear el Apartado. [Hexagonal: Driving Port] [Clean: Use Case Input]
 */
public interface PedidoPorWhatsappCasoUso {

    /**
     * Si hay un resumen esperando y el cliente contesta algo. «Sí» limpio escrito DESPUÉS de que el resumen salió → se
     * crea el pedido. Un «sí» escrito antes (o a la vez) de que el cliente pudiera leer el resumen se ignora sin
     * descartarlo. Un «sí» con pregunta («ok?») pide «responde solo SÍ». Cualquier otra cosa → el resumen se descarta y
     * se devuelve vacío (sigue el modelo).
     *
     * @param enviadoEn la hora que trae el mensaje del cliente (la de Meta); null = ahora
     */
    Optional<RespuestaDePedido> alResponder(long clienteId, String telefonoWhatsapp, String nombrePerfil,
                                            String mensajeDelCliente, Instant enviadoEn);

    /** El modelo propuso un pedido: se valida contra la base y se devuelve el resumen (o lo que falta). El resumen NO queda guardado todavía. */
    RespuestaDePedido proponer(long clienteId, String telefonoWhatsapp, SolicitudDePedido solicitud);

    /** El resumen salió de verdad hacia el cliente (estado ENVIADO): desde ahora puede confirmarlo. */
    void resumenEnviado(long clienteId, BorradorDePedido borrador, Instant enviadoEn);

    /**
     * Se llama con CADA mensaje del cliente, antes de cualquier otra cosa. Si pasaron 12 h o más desde su último movimiento, su compra
     * caducó: se borra todo y empieza de cero. Si regresa después de un rato (30 min o más) con artículos guardados, se REVALIDA su carrito
     * contra la base (existe, habilitado, stock, foto) y se recalculan los precios de campaña con la campaña de HOY; si algo cambió se le avisa
     * (el carrito no aparta stock). Vacío = no hay nada que avisar.
     */
    default Optional<RespuestaDePedido> alRetomar(long clienteId) {
        return Optional.empty();
    }

    /** ¿Hay un resumen vigente esperando el «sí» de este cliente? Es lo que el bot entiende por «está en medio de una venta» (R11). */
    boolean hayResumenEsperando(long clienteId);

    /**
     * ¿Está en medio de una venta? Sí cuando hay un resumen esperando su «sí» O ya confirmó al menos un artículo en su venta
     * en curso (R24). Es lo que deja seguir al bot aunque el cliente haya llegado al tope de mensajes del día (R11).
     */
    boolean hayVentaEnProgreso(long clienteId);

    /**
     * ¿Pregunta por un pedido que YA hizo y el bot no sabe contestarlo (saldo, entrega, cancelarlo)? Solo si de verdad tiene un pedido hecho (apartados
     * abiertos o el que acaba de crear) y NO va armando una compra: en medio de una compra sus preguntas siguen su camino. Por omisión, no.
     */
    default boolean preguntaPorUnPedidoYaHecho(long clienteId, String telefonoWhatsapp, String texto) {
        return false;
    }

    /** ¿Ya puede pedírsele sus datos? Solo si vio su carrito y lo aceptó, o si ya hay un resumen esperando su «sí» (R34). */
    boolean puedePedirDatos(long clienteId);

    /**
     * Reescribe los renglones de artículo DE LA CAMPAÑA VIGENTE de lo que redactó la IA (sin campaña no toca nada) con el nombre y el precio de la BASE, con la misma regla de precios del
     * carrito (tachado + campaña solo si ya cumplió la meta). Así la IA no puede mostrar un precio distinto al del resto del bot.
     */
    String unificarPrecios(long clienteId, String texto);

    /**
     * Si la IA redactó por su cuenta el resumen de lo que lleva el cliente («Llevas ahora: …», «¿Es todo?»), lo reemplaza por el del
     * SISTEMA (con piezas, precio de venta, descuento tachado, código de barras y total reales de la base). Si el texto no es un
     * resumen de carrito, o el cliente no lleva nada, devuelve el mismo texto.
     */
    String reemplazarCarritoDeLaIa(long clienteId, String texto);

    /**
     * E10 t8-t9 (2026-12-08): con un «¿Es este?» de N piezas esperando, la IA no puede ofrecer OTRA cantidad («¿te aparto 5?»): el «sí»
     * lo resuelve el sistema con N. Se quita esa oferta y se recuerda lo pendiente. Sin confirmación con cantidad, devuelve el mismo texto.
     */
    default String sinCantidadesOfrecidasPorLaIa(long clienteId, String texto) {
        return texto;
    }

    /**
     * La IA escribió «anoté tu correo / tu número…» pero el sistema no guardó nada (los datos del pedido los guarda solo la máquina de datos):
     * se quita esa oración y se retoma la pregunta del dato que falta. Sin datos del pedido en curso, devuelve el mismo texto.
     */
    default String sinAnotacionesFalsasDeLaIa(long clienteId, String texto) {
        return texto;
    }

    /** El precio de campaña que se le muestra a ESTE cliente en ese artículo (solo si ya cumplió la meta y es más bajo); null si no aplica. */
    Double precioDeCampanaVisible(long clienteId, int articuloId);

    /** Los artículos (ids) de su venta en curso, para mandarle sus fotos. */
    java.util.List<Integer> articulosEnLaVenta(long clienteId);

    /**
     * El artículo del que el cliente pide la foto: el que nombró (código o nombre de lo que el bot le mostró), el que se le está confirmando,
     * o el único que se le mostró. Vacío si no se sabe cuál (entonces se le pregunta).
     */
    /** «¿la bolsa guess es azul?», «¿de qué color es…?»: el sistema comprueba con los datos del artículo (vacío si no sabe de cuál habla). */
    /**
     * «Mejor cámbialo a 3», «mejor 3», «déjalo en 3», «cambia la bolsa guess a 3»: cambia el total de piezas de algo que YA está en el carrito, con
     * la misma validación de stock que al agregar. Vacío si no es eso o si hay algo pendiente (esas compuertas contestan antes). Por omisión, vacío.
     */
    default java.util.Optional<RespuestaDePedido> alCambiarLaCantidad(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    default java.util.Optional<RespuestaDePedido> alPreguntarElColor(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /** «busco algo de hombre»: no dice qué busca; el sistema sugiere tipos que sí hay (vacío si el mensaje dice qué quiere). */
    default java.util.Optional<RespuestaDePedido> alBuscarParaAlguien(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    java.util.List<Integer> articulosParaFoto(long clienteId, String texto, java.util.List<String> textosDelBot);

    /** Lo que lleva y «¿Quieres algo más?»; vacío si no lleva nada. */
    java.util.Optional<RespuestaDePedido> preguntarSiQuiereAlgoMas(long clienteId);

    /** R73: ¿ese lugar, como lo escribió el cliente, es una de las zonas a las que se lleva? (el local no cuenta). Por omisión, no. */
    default boolean esZonaDeEntrega(String lugar) {
        return false;
    }

    /** El cliente confirmó un artículo: se valida contra la base y se guarda en su venta en curso (R24). NO descuenta stock. */
    RespuestaDePedido agregarArticulo(long clienteId, LineaSolicitada articulo);

    /**
     * La IA escribió {@code ##ARTICULO##}: NO se agrega directo. El sistema valida el artículo contra la base y le pregunta al cliente «¿Es este?»
     * (decisión del dueño 2026-12-02: todo artículo pasa por la confirmación del sistema antes de entrar al carrito).
     */
    default RespuestaDePedido confirmarArticuloDeLaIa(long clienteId, LineaSolicitada articulo) {
        return agregarArticulo(clienteId, articulo);
    }

    /**
     * O2 (2026-12-03): igual que {@link #confirmarArticuloDeLaIa(long, LineaSolicitada)}, pero revisando lo que escribió el cliente: la
     * cantidad que puso la IA no vale si el cliente dijo un precio («a $10»), «ya» o una cantidad que no sirve («0», «-3», «un montón»).
     */
    default RespuestaDePedido confirmarArticuloDeLaIa(long clienteId, LineaSolicitada articulo, String textoDelCliente) {
        return confirmarArticuloDeLaIa(clienteId, articulo);
    }

    /** El cliente quiere empezar de nuevo: se borra su venta en curso (R24). */
    RespuestaDePedido vaciarVenta(long clienteId);

    /**
     * O2 (2026-12-03): «cancela todo», «ya no quiero comprar». Con una compra en curso se vacía (nunca se pide número de pedido); sin compra en
     * curso ni pedido hecho, se dice que no hay nada que cancelar. Vacío si el mensaje no es eso o habla de un pedido ya hecho (lo atiende la IA).
     */
    default java.util.Optional<RespuestaDePedido> alCancelarLaCompra(long clienteId, String telefonoWhatsapp, String texto) {
        return java.util.Optional.empty();
    }

    /**
     * O2 (2026-12-03): «sí», «me falta algo» como respuesta a «¿Quieres algo más?» ({@code seLePregunto}): se le pregunta qué más quiere,
     * no se toma como «es todo». Vacío si no aplica.
     */
    default java.util.Optional<RespuestaDePedido> alQuererAlgoMas(long clienteId, String texto, boolean seLePregunto) {
        return java.util.Optional.empty();
    }

    /**
     * E04 (2026-12-08): «sí»/«ok»/«dale» suelto que no contesta nada ({@code ultimoDelBot} no pregunta algo de sí/no) y sin NADA pendiente en
     * la compra (confirmación, elección, piezas, oferta de stock, quitar, resumen, identidad, datos): texto fijo «¿Qué te gustaría llevar?»,
     * sin la IA (que inventaba «¿cuántas piezas deseas apartar?»). Vacío si no aplica.
     */
    default java.util.Optional<RespuestaDePedido> alAfirmarSinNadaPendiente(long clienteId, String texto, String ultimoDelBot) {
        return java.util.Optional.empty();
    }

    /**
     * E04 (2026-12-08): «no»/«nel»/«claro que no»/«para nada»/«mmm»/«ajá»/«sí pero no» suelto, sin pregunta de sí/no del bot, sin NADA
     * pendiente (mismo criterio que {@link #alAfirmarSinNadaPendiente}) y sin artículos en la venta en curso: texto fijo «Está bien 😊 …»,
     * sin la IA (que se despedía). Vacío si no aplica.
     */
    default java.util.Optional<RespuestaDePedido> alNegarSinNadaPendiente(long clienteId, String texto, String ultimoDelBot) {
        return java.util.Optional.empty();
    }

    /**
     * El cliente escribió un código de barras (o contesta cuántas piezas de uno que ya dio): lo resuelve el SISTEMA con reglas fijas, sin la IA.
     * Con código y cantidad lo agrega; con código y sin cantidad pregunta las piezas; vacío si el mensaje no trae nada de esto.
     */
    java.util.Optional<RespuestaDePedido> alRecibirCodigoDeBarras(long clienteId, String texto);

    /**
     * El cliente pregunta cómo pagar o pide los datos para transferir / dar un anticipo («pásame la clabe», «¿cómo te pago?», «quiero dar un
     * anticipo»): el SISTEMA le da los datos bancarios configurados. Solo así se muestran; el mensaje del pedido ya no los trae.
     * Vacío si el mensaje no lo pide o no hay datos configurados.
     */
    java.util.Optional<RespuestaDePedido> alPedirDatosParaPagar(long clienteId, String texto);

    /**
     * O2 (2026-12-03): igual, pero los datos bancarios solo salen si el cliente YA tiene un pedido hecho por aquí; sin pedido se le explica cómo
     * es el pago (Apartado / Ir pagando) sin mandar los datos.
     */
    default java.util.Optional<RespuestaDePedido> alPedirDatosParaPagar(long clienteId, String telefonoWhatsapp, String texto) {
        return alPedirDatosParaPagar(clienteId, texto);
    }

    /**
     * R35: la identidad (quién hace el pedido y quién lo recibe) la pregunta el SISTEMA con pasos fijos, antes que la IA. Arranca solo
     * con artículos en la venta en curso y después del «sí» al carrito; mientras espera una respuesta, la atiende aquí. Vacío = este
     * mensaje no es de la identidad (o el cliente se fue a otra cosa) y sigue el flujo normal.
     */
    default java.util.Optional<RespuestaDePedido> alDarSuIdentidad(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /** Igual que {@link #alDarSuIdentidad(long, String)} pero con el número de WhatsApp (para armar el resumen si ya estaban todos los datos). */
    default java.util.Optional<RespuestaDePedido> alDarSuIdentidad(long clienteId, String telefonoWhatsapp, String texto) {
        return alDarSuIdentidad(clienteId, texto);
    }

    /**
     * Fase C: lugar de entrega, forma de pago, teléfono, correo, nota y aviso de privacidad los pregunta el SISTEMA con pasos fijos,
     * después de la identidad y del «sí» al carrito; cambiar un dato en cualquier momento regresa al resumen. Vacío = este mensaje
     * no es de los datos (o el cliente se fue a otra cosa) y sigue el flujo normal.
     */
    default java.util.Optional<RespuestaDePedido> alDarSusDatos(long clienteId, String telefonoWhatsapp, String texto) {
        return java.util.Optional.empty();
    }

    /** Fase C, candado: quita de lo que redactó la IA las preguntas de lugar, forma de pago, teléfono, correo, nota o privacidad. */
    default String sinPreguntasDeDatos(long clienteId, String texto) {
        return texto;
    }

    /** R35, candado: si la identidad ya la lleva el sistema, quita de lo que redactó la IA las preguntas de nombre, apellidos o quién recibe. */
    default String sinPreguntasDeIdentidad(long clienteId, String texto) {
        return texto;
    }

    /** Último candado: quita de lo que redactó la IA las líneas con el código de barras de un artículo que hoy no se ofrece. */
    String quitarLoQueNoSeOfrece(String texto);

    /** B2/B3: ¿ya se calculó la meta de este cliente con su carrito (lo aceptó) y la cumplió? Antes de eso todo es precio de venta. */
    default boolean cumplioLaMetaConSuCarrito(long clienteId) {
        return false;
    }

    /**
     * Fase D: «¿ya cumplí la meta?», «¿ya tengo el descuento?», «¿cuánto llevo?»: contesta el SISTEMA solo «sí» o «no» (sin montos: son datos
     * sensibles y van en su correo y ticket). Calcula la meta con lo ya pagado + su carrito y, desde ahí, los precios de campaña se le muestran.
     * Vacío si no hay campaña vigente o el mensaje no es de eso (sigue el flujo normal).
     */
    default java.util.Optional<RespuestaDePedido> alPreguntarPorSuMeta(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /**
     * Fase E: «quiero 2 hotweels» (con errores de dedo): el SISTEMA busca el artículo por nombre entre lo que se ofrece. Uno solo → «¿es este?»;
     * de 2 a 3 → lista numerada; ninguno o muchos (es una categoría, como «bolsas») → vacío y sigue la IA.
     */
    default RespuestaDePedido alQuererVer(long clienteId, BusquedaPedida busqueda) {
        return null;
    }

    /**
     * R71: igual, con lo que escribió el cliente. «¿Tienes juguetes para un niño?»: se enseña lo de JUGUETES, sin lo que diga «niña», aunque la IA
     * haya puesto otra palabra o ninguna.
     */
    default RespuestaDePedido alQuererVer(long clienteId, BusquedaPedida busqueda, String textoDelCliente) {
        return alQuererVer(clienteId, busqueda);
    }

    /**
     * R71: «me interesan los jeans» y «¿tienes juguetes para un niño de 5 años?»: el sistema enseña la lista sin la IA. Vacío si el mensaje dice otra
     * cosa, si no hay nada de eso o si hay una pregunta esperando respuesta (entonces sigue lo de siempre).
     */
    default java.util.Optional<RespuestaDePedido> alQuererVerUnTipo(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /** «Ver más» / «otros» después de una lista que armó el sistema: la página siguiente. Vacío si no hay una búsqueda reciente. */
    /**
     * F13: si la IA escribió ella una lista de artículos (3 o más renglones con precio y código), el sistema busca esos códigos en el catálogo y
     * la rehace con los datos reales (nombre, precio, código) y con elección por número. Vacío si no es una lista o no se reconoce ningún artículo.
     */
    default java.util.Optional<RespuestaDePedido> listaDelSistemaEnLugarDeLaDeLaIa(long clienteId, String textoDeLaIa) {
        return java.util.Optional.empty();
    }

    /**
     * «Quiero la bolsa guess azul»: pidió un artículo CON un color. El sistema busca el artículo sin el color y comprueba si lo tiene: si no, se
     * lo dice y le muestra los que sí; si sí, sigue con su «¿Es este?». Vacío si no pidió color, o si no es un solo artículo claro.
     */
    default java.util.Optional<RespuestaDePedido> alPedirConUnColor(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    default java.util.Optional<RespuestaDePedido> alPedirVerMas(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /** Las categorías reales del catálogo, para que la IA traduzca «algo para niños» a «JUGUETES». */
    default java.util.List<String> categoriasParaLaIa() {
        return java.util.List.of();
    }

    default java.util.Optional<RespuestaDePedido> alBuscarArticuloPorNombre(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /**
     * 2026-12-09 (flujo guiado, A): «quiero cien cecy» y el sistema no encontró nada con ese nombre ni en descripciones ni en categorías:
     * pregunta él «¿Estás buscando *cecy*?» (o «No entendí bien lo que buscas» si son letras sin sentido). Vacío si no hay UNA palabra
     * candidata clara: sigue la IA como antes.
     */
    default java.util.Optional<RespuestaDePedido> alNoEncontrarloPorNombre(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /**
     * 2026-12-09 (flujo guiado, A): la respuesta a «¿Estás buscando *X*?» (sí → busca X; si no hay, «No tengo X… ¿te los muestro?»;
     * no → «¿qué buscas entonces?») y a «¿Quieres que te los muestre?» (sí → lista real del catálogo). {@code ultimoDelBot}: lo último
     * que le escribió el bot (o null). Vacío si no viene a cuento.
     */
    default java.util.Optional<RespuestaDePedido> alResponderSiBuscaEso(long clienteId, String texto, String ultimoDelBot) {
        return java.util.Optional.empty();
    }

    /** R2-B (ajuste): «el 2» justo después de «¿qué otro te gustaría?» (tras decir «no» a todos los de una lista que se le enseñó de uno en uno). */
    default java.util.Optional<RespuestaDePedido> alElegirDeLaRondaTerminada(long clienteId, String texto, String ultimoDelBot) {
        return java.util.Optional.empty();
    }

    /**
     * QA 2026-12-10: el cliente pidió por nombre algo que el bot acababa de mostrar («quiero 1 carro de niño») y el sistema lo resuelve por su
     * código de barras sin pasar por la búsqueda por nombre: aquí se guardan las piezas que dijo, para que tras sus «no» y un «el 3» de la lista
     * se le proponga con esas piezas. No contesta nada.
     */
    default void recordarPiezasQueDijo(long clienteId, String texto) {
    }

    /**
     * R77 (2026-12-26): «si compro 12 piezas, ¿me das mayoreo?»: dijo cuántas y no de cuál artículo. El sistema guarda las 12 para revisarlas en
     * cuanto lo diga. Si ya las había dicho y ahora cambia la cantidad («mejor 5»), guarda la nueva. No contesta nada.
     */
    default void recordarPiezasSinArticulo(long clienteId, String texto) {
    }

    /** R77: dio las gracias o dijo que no: las piezas que dijo sin artículo ya no se usan en lo que pida después. */
    default void olvidarPiezasSinArticulo(long clienteId) {
    }

    /** R77: las piezas que dijo y que el sistema todavía no revisa con el stock, con lo que pidió (vacío si no ha dicho de cuál); null si no hay. */
    default com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.Termino piezasPorRevisar(long clienteId) {
        return null;
    }

    /**
     * R77: ya dijo cuántas y ahora solo dice el artículo («de la bolsa guess»): el sistema lo busca y revisa si alcanzan esas piezas. Vacío si no
     * había dicho piezas sin artículo, si no nombra uno o si no está en la tienda (sigue la IA).
     */
    default java.util.Optional<RespuestaDePedido> alDecirDeCualArticulo(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /** R2-B (ajuste 3): «el 2» tras «¿qué otro te gustaría?» elige el 2 de la última lista numerada que el sistema le mandó ({@code listaDelSistema}). */
    default java.util.Optional<RespuestaDePedido> alElegirDeLaListaNumerada(long clienteId, String texto, String ultimoDelBot, String listaDelSistema) {
        return java.util.Optional.empty();
    }

    /**
     * QA 2026-12-10: «el 3» justo después de la lista de la campaña (viñetas, sin números) que armó el sistema ({@code ultimoDelBot}) elige el 3.º
     * renglón de ESA lista, con su «¿Es este?» normal. Vacío si lo último del bot no fue esa lista, hay algo pendiente o el número no cae en ella.
     */
    default java.util.Optional<RespuestaDePedido> alElegirDeLaListaDeCampana(long clienteId, String texto, String ultimoDelBot) {
        return java.util.Optional.empty();
    }

    /**
     * 2026-12-09 (flujo guiado, D): «quiero ese carro» cuando se le enseñaron 2 o 3 que coinciden: el sistema no escoge uno, se los
     * propone uno por uno («¿Quieres el 1…?», si dice que no, el siguiente). {@code codigos}: los códigos de barras de los que coinciden.
     */
    default java.util.Optional<RespuestaDePedido> ofrecerUnoPorUno(long clienteId, String texto, java.util.List<String> codigos) {
        return java.util.Optional.empty();
    }

    /**
     * Ronda 2 (R2-B, 2026-12-10): «quiero ese carro» y la última lista que vio se le presentó como carros ({@code deLaLista}: TODOS sus
     * artículos, en el orden en que se le mostraron; ver {@code LecturaDeCompra.listaQueSenala}). 1 → «¿Es este?»; 2 o 3 → se le proponen
     * de uno en uno en ese orden. Vacío si no aplica (sigue lo de siempre).
     */
    default java.util.Optional<RespuestaDePedido> ofrecerDeLaLista(long clienteId, String texto,
                                                                  java.util.List<com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaDeCompra.EnLaLista> deLaLista) {
        return java.util.Optional.empty();
    }

    /** Fase E: quiere cambiar un pedido que ya se confirmó (ya no se modifica por aquí; se le ofrece pasar con un administrador). */
    default java.util.Optional<RespuestaDePedido> alQuererCambiarUnPedidoConfirmado(long clienteId, String telefonoWhatsapp, String texto) {
        return java.util.Optional.empty();
    }

    /** «Quita la bolsa roja» (o su código de barras): el sistema lo quita si reconoce UN solo artículo del carrito; vacío si no está claro cuál. */
    default java.util.Optional<RespuestaDePedido> alQuitarArticulo(long clienteId, String texto) {
        return java.util.Optional.empty();
    }

    /**
     * O3 (2026-12-04): igual, y además «quita 2» (unas piezas), la respuesta a «¿De cuál quieres quitar 2?» y el «sí» a «¿Quitamos 2 de…?».
     * {@code ultimoTextoDelBot}: lo último que le escribió el bot (o null si no se leyó).
     */
    default java.util.Optional<RespuestaDePedido> alQuitarArticulo(long clienteId, String texto, String ultimoTextoDelBot) {
        return alQuitarArticulo(clienteId, texto);
    }

    /** El cliente confirmó quitar ese artículo de su venta en curso. */
    RespuestaDePedido quitarArticulo(long clienteId, int articuloId);

    /** O3: quita SOLO {@code piezas} de ese artículo (si son todas o más, el artículo completo, y se le dice). */
    default RespuestaDePedido quitarPiezas(long clienteId, int articuloId, int piezas) {
        return quitarArticulo(clienteId, articuloId);
    }

    /** O3: ¿el sistema ya está esperando el «sí» o las piezas de ESE artículo? (para no volver a proponerlo). */
    default boolean yaEsperaRespuestaDe(long clienteId, int articuloId) {
        return false;
    }

    /** «Es todo»: sus productos con nombre, precio y código de barras, para que confirme que están bien. */
    RespuestaDePedido resumenDelCarrito(long clienteId);

    /** Igual que {@link #contextoParaElModelo(String)} pero con lo que ya lleva en su venta en curso. */
    default String contextoParaElModelo(long clienteId, String telefonoWhatsapp) {
        return contextoParaElModelo(telefonoWhatsapp);
    }

    /** Se descarta el resumen pendiente (el bot se pausó, una persona tomó la conversación…). */
    void descartar(long clienteId);

    /** El cliente quiere cancelar un pedido: se anota el número y se avisa; el bot no cancela. */
    RespuestaDePedido solicitarCancelacion(String telefonoWhatsapp, String nombrePerfil, Integer numeroDePedido);

    /**
     * O2 (2026-12-03): igual, pero si no dio número y no tiene ningún pedido hecho por aquí, NO se le pide el número: se vacía su compra en
     * curso (o se le dice que no hay nada que cancelar).
     */
    default RespuestaDePedido solicitarCancelacion(long clienteId, String telefonoWhatsapp, String nombrePerfil, Integer numeroDePedido) {
        return solicitarCancelacion(telefonoWhatsapp, nombrePerfil, numeroDePedido);
    }

    /** El pedido llegó mal escrito en la marca: se le pide al cliente que repita los datos. */
    RespuestaDePedido marcaIlegible();

    /** Texto fijo para un «sí» que llegó cuando ya no hay resumen (venció o se perdió): nunca se deja al modelo decir que quedó hecho. */
    RespuestaDePedido resumenVencido();

    /** Texto fijo para el modelo: los datos del pedido los pide el sistema (R39); ya no lleva el número ni datos de pedidos anteriores (2026-12-23). */
    String contextoParaElModelo(String telefonoWhatsapp);
}
