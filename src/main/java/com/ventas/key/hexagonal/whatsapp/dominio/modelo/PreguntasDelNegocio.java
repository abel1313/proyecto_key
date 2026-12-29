package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Preguntas del negocio que el SISTEMA sabe contestar siempre igual (R67 a R70, R72, R73 y R78). Java puro: sin Spring ni base.
 *
 * <p>La IA tenía el dato en sus reglas y aun así unas veces lo decía y otras pasaba la pregunta a una persona. Solo cuenta cuando el mensaje
 * ENTERO es esa pregunta («¿están abiertos ahorita?»); si dice algo más («¿abren el sábado y tienen bolsas?», «¿cuánto sería de abono de la bolsa
 * guess?») no es de aquí y sigue la IA.</p>
 */
public final class PreguntasDelNegocio {

    /** Qué preguntó. */
    public enum Tema {
        /** «¿Están abiertos ahorita?», «¿ya cerraron?»: la hora de hoy contra el horario del negocio. */
        ABIERTO_AHORA,
        /** «¿Abren el 1 de enero?», «¿a qué hora abren mañana?»: el horario de ese día ({@link PreguntaPorUnDia}). */
        ABIERTO_UN_DIA,
        /** «¿Cuánto tiempo me guardan el apartado?» */
        CUANTO_SE_GUARDA_EL_APARTADO,
        /** «En Ir pagando, ¿cuánto tengo que dar de abono?» */
        CUANTO_SE_ABONA,
        /** «¿Cada cuándo tengo que abonar?» */
        CADA_CUANDO_SE_ABONA,
        /** «¿Dan garantía?», «¿puedo cambiarlo si no me queda?»: el bot no da esa información, la da una persona. */
        GARANTIA_O_CAMBIOS,
        /** «¿Me haces un descuento en la bolsa guess?»: solo lo ve una persona. */
        DESCUENTO,
        /** «¿Cuánto cobran por llevarlo a Tejupilco?»: el bot no tiene ese costo; {@link #lugarDeLaEntrega} dice a dónde. */
        COSTO_DE_ENTREGA,
        /** «¿Hacen factura?»: no se factura, y eso ya es la respuesta; no la ve una persona. */
        FACTURA,
        /** «Ya tengo mi QR de la campaña, ¿cómo lo uso?»: lo valida una persona. */
        USAR_EL_QR;

        /** El bot no tiene la respuesta: siempre sale el aviso de «eso lo revisa y te lo confirma una persona» y a una persona le llega. */
        public boolean loVeUnaPersona() {
            return this == GARANTIA_O_CAMBIOS || this == DESCUENTO || this == COSTO_DE_ENTREGA || this == USAR_EL_QR;
        }
    }

    private PreguntasDelNegocio() {
    }

    // ─────────────── lo que rodea a la pregunta y no la cambia ───────────────

    private static final String ANTES = "(?:(?:hola|holi|buenas|buenos dias|buen dia|buenas tardes|buenas noches|oye|oiga|oigan|disculpa|disculpe|disculpen|perdon|una pregunta"
            + "|pregunta|una duda|tengo una duda|y|e|pero|entonces|ok|okay|bueno|si|aja|ah|dime|me puedes decir|me podrias decir|me dices|quisiera saber|quiero saber"
            + "|queria saber|sabes|sabes si|quiero saber si|quisiera saber si|me puedes decir si|me podrias decir si|por favor|porfa) ){0,22}";   // R75: con tope, un mensaje de miles de «y y y» no desborda la memoria
    private static final String DESPUES = "(?: (?:por favor|porfa|porfavor|plis|gracias|muchas gracias|disculpa|disculpe|oye|amiga|amigo))*";

    static Pattern entero(String... formas) {
        return Pattern.compile(ANTES + "(?:" + String.join("|", formas) + ")" + DESPUES);
    }

    // ─────────────── R67: ¿están abiertos? ───────────────

    private static final String AHORA = "(?: (?:ahorita mismo|ahora mismo|ahorita|ahora|en este momento|en estos momentos|a esta hora|hoy|todavia|aun|ya|ustedes|la tienda|el local|el negocio|la tienda fisica))*";
    private static final String Y_HASTA_QUE_HORA = "(?: (?:y |o )?(?:hasta que hora|a que hora)(?: (?:estan|esta|abren|cierran|cierra|atienden|abiertos|abierto|hoy))*| o (?:ya )?(?:cerraron|cerro|cerrado|cerrados|estan cerrados|no))?";
    private static final Pattern ABIERTO_AHORA = entero(
            "(?:(?:ustedes|la tienda|el local|el negocio|aun|todavia|ahorita|ahora|hoy|ya) )*(?:estan|esta|siguen|sigue|tienen|tendran)(?: (?:aun|todavia|ya|ahorita|ahora|hoy))*"
                    + " (?:abiert[oa]s?|cerrad[oa]s?|atendiendo)" + AHORA + Y_HASTA_QUE_HORA,
            "(?:(?:ustedes|la tienda|el local|el negocio|aun|todavia|ahorita|hoy) )*ya (?:abrieron|abrio|cerraron|cerro|estan atendiendo)" + AHORA + Y_HASTA_QUE_HORA,
            "abiert[oa]s?(?: (?:ahorita|ahora|en este momento|a esta hora|todavia))+");

    // ─────────────── R68: Apartado e Ir pagando ───────────────

    private static final String EL_APARTADO = "(?: (?:el|los|un|mi|mis|lo|la|las|me|algo|articulo|articulos|producto|productos|cosa|cosas|que|aparto|aparte|apartado|apartados|apartada|si|en))*";
    private static final Pattern CUANTO_SE_GUARDA = entero(
            "(?:por |como |mas o menos )?(?:cuanto tiempo|cuantos dias|cuantas semanas|que tanto tiempo|hasta cuando|cuanto|maximo cuantos dias|maximo cuanto tiempo)"
                    + "(?: (?:me|te|nos|lo|la|los|las|se|puedes|pueden|puedo|podrian|podrias|maximo|como maximo|es lo maximo que|es el tiempo que|tienen|dejan|el|un|mi|apartado|apartados))*"
                    + " (?:guardan|guardas|guardarian|guardarias|guardar|guardarmelo|guarda|apartan|apartas|apartarian|apartarias|dura|duran|respetan|tener|dejar)" + EL_APARTADO,
            "(?:cuanto tiempo|cuantos dias|hasta cuando)(?: (?:tengo|hay|me dan|dan|puedo tardar|puedo tardarme|tendria))(?: (?:para|en))? (?:pagar|pagarlo|liquidar|liquidarlo|terminar de pagar|recoger|recogerlo)"
                    + "(?: (?:el|un|mi|lo|del|de|los))* (?:apartado|apartados)");
    private static final Pattern HABLA_DE_GUARDAR = Pattern.compile("\\b(guard\\w+|apart\\w+)\\b");

    private static final String EN_IR_PAGANDO = "(?:(?:en|con|para|de|si es|si elijo|si escojo|si quiero|si lo quiero)(?: (?:el|la|lo de|en|modo|forma de))* ir pagando )?";
    private static final String DE_IR_PAGANDO = "(?: (?:en|con|para|de|si es)(?: (?:el|la|lo de|en))* ir pagando)?";
    private static final String DEL_ABONO = "(?: (?:minimo|maximo|cada vez|cada uno|mas o menos|aproximadamente|aprox|como minimo|por lo menos|al menos|en cada uno|normalmente))*";
    private static final Pattern CUANTO_SE_ABONA = entero(
            EN_IR_PAGANDO + "(?:de |de a |como |con )?(?:cuanto|que cantidad|cuanto dinero|cuanto es lo minimo que|cuanto es lo menos que|cuanto minimo|cual es la cantidad que)"
                    + "(?: (?:tengo|tendria|tenemos|hay|debo|deberia|se|tiene|es|son|seria|serian|puedo|podria|que|lo|minimo|mas|menos|o|como|ir|estar|me toca|va|van|a|ser|para|cada|el|los|un|de))*"
                    + " (?:(?:dar|doy|da|dando|pagar|dejar|dan) (?:de|en|como|para el|por) (?:cada )?(?:abono|abonos)|abonar|abono|abonos|abona|abonando|abonaria)" + DEL_ABONO + DE_IR_PAGANDO + DEL_ABONO,
            EN_IR_PAGANDO.replaceAll("\\?$", "") + "(?:de |como )?(?:cuanto|que cantidad)(?: (?:tengo|tendria|hay|debo|se|que|es|ir|lo|minimo|como|mas|menos|o))* (?:dar|da|doy|pagar|paga|pago|dando|pagando)" + DEL_ABONO,
            "(?:de |como )?cuanto(?: (?:tengo|tendria|hay|debo|se|que|es|ir|lo|minimo|como|mas|menos|o))* (?:dar|da|doy|pagar|paga|pago|dando)" + DEL_ABONO + DE_IR_PAGANDO.replaceAll("\\?$", ""),
            "(?:cual es|hay|tienen|existe|manejan)(?: (?:el|un|algun|una|la))? (?:abono minimo|minimo de abono|minimo para abonar|minimo en los abonos|cantidad minima para abonar|cantidad minima de abono)" + DE_IR_PAGANDO);
    private static final Pattern CADA_CUANDO_SE_ABONA = entero(
            EN_IR_PAGANDO + "(?:cada cuando|cada cuanto|cada cuanto tiempo|cada cuantos dias|cada que)"
                    + "(?: (?:tengo|tendria|hay|debo|deberia|se|que|son|seria|serian|es|los|el|me toca|puedo|podria|va|van|a|ser|hacer|hago|hacen|hace|doy|dan|dar|de|un))*"
                    + " (?:abonar|abono|abonos|abona|abonando|pagar|pago|pagos|paga|pagan|pagando)" + DE_IR_PAGANDO,
            EN_IR_PAGANDO + "(?:cuando|que dias|que dia|en que fechas|en que fecha|cuales son las fechas para)"
                    + "(?: (?:tengo|tendria|hay|debo|deberia|se|que|son|seria|serian|es|los|el|me toca|puedo|podria|va|van|a|ser|hacer|hago|hacen|hace|doy|dan|dar|de|un))*"
                    + " (?:abonar|abono|abonos|abona)" + DE_IR_PAGANDO);

    // ─────────────── R69: garantía, cambios y devoluciones ───────────────

    private static final String COSAS = "(?: (?:en|de|del|los|las|la|el|sus|su|un|una|y|o|ni|todos|todas|articulos?|productos?|cosas|compras?|bolsas?|ropa|zapatos|juguetes?|tenis|garantia|garantias|cambios|cambio de talla|devoluciones|devolucion|reembolsos|talla"
            + "|fisico|fisicos))*";
    private static final String SI_NO_LE_QUEDA = "(?:si|cuando|por si) (?:es que )?(?:no )?(?:me |le |les |nos )?(?:queda|quedan|quedara|quedo|gusta|gustan|gusto|gustara|sirve|sirven|sirviera|viene|vienen|va|sale|salen|saliera|salio|esta|llega|llegara"
            + "|trae|tiene|falla)(?: (?:mal|malo|mala|bien|chico|chica|grande|apretado|flojo|roto|rota|danado|danada|defectuoso|defectuosa|algun|un|defecto|con|la|el|talla|de fabrica|ya|puesto|puesta))*";
    private static final String CAMBIARLO = "(?:me l[oa]s? (?:cambian|cambias|pueden cambiar|puedes cambiar|cambiarian|reciben|aceptan)|(?:l[oa]s? )?(?:puedo|podria|podemos|se puede|se pueden|se podria|hay forma de|es posible) "
            + "(?:cambiar|devolver|regresar)(?:l[oa]s?)?|l[oa]s? (?:cambian|aceptan de regreso)|(?:hay|tienen|aceptan|hacen) (?:cambio|cambios|devolucion|devoluciones))";
    private static final Pattern GARANTIA_O_CAMBIOS = entero(
            "(?:(?:los|las|sus|todos|todas) )?(?:(?:productos|articulos|bolsas|cosas|juguetes|tenis) )?(?:(?:dan|tienen|tiene|hay|manejan|ofrecen|traen|trae|incluyen|incluye|cuentan con|cuenta con|vienen con|viene con|cuanto dura|cuanto es"
                    + "|de cuanto es|cuanto tiempo es|cuanto tiempo de|cuanto tiempo dan de|como funciona|como es|que) )?(?:(?:alguna|una|la|su|algun tipo de) )?garantias?" + COSAS + "(?: (?:tienen|tiene|dan|manejan|ofrecen|hay))?",
            "(?:hacen|aceptan|dan|tienen|manejan|permiten|hay)(?: (?:algun|algunos|los|las|algun tipo de))? (?:cambios|cambio de talla|cambios de talla|devoluciones|devolucion|reembolsos?)" + COSAS + "(?: " + SI_NO_LE_QUEDA + ")?",
            "(?:cual es|cuales son|que|como es|tienen|manejan|hay)(?: (?:su|sus|la|las|una|alguna))? politicas? (?:de|para|en)" + COSAS + "(?: (?:tienen|manejan))?",
            CAMBIARLO + "(?: (?:despues|luego|despues de comprarlo|ya comprado|ya pagado))? " + SI_NO_LE_QUEDA,
            SI_NO_LE_QUEDA + " " + CAMBIARLO,
            "(?:y )?" + SI_NO_LE_QUEDA + " (?:que pasa|que hago|que puedo hacer)",
            "(?:l[oa]s? )?(?:puedo|podria|se puede|se pueden|puede uno) (?:devolver|regresar)(?:l[oa]s?)?(?: (?:despues|luego|una compra|un articulo|un producto|mi compra|la compra|las compras))?");

    // ─────────────── R73: descuento y costo de la entrega ───────────────

    private static final String UN_DESCUENTO = "(?: (?:un|una|el|algun|alguna|mas|tantito|un poco de|poquito|un poquito de|buen|pequeno|pequena))* (?:descuentos?|descuentitos?|rebaja|rebajita)";
    /** «En la bolsa guess», «del great jeans talla 9». Con piezas es mayoreo, y la campaña, la meta y los códigos son otra cosa: eso no es de aquí. */
    private static final String EN_QUE_ARTICULO = "(?: (?:en|de|del|por|para|a|con)(?: (?:talla \\d{1,2}|(?!(?:campana|reyes|navidad|meta|premio|rifa|qr|codigos?|cupon|cupones|promocion|promociones"
            + "|promo|mayoreo|mayor|si|llevo|llevar|llevando|compro|comprar|comprando|cantidad|piezas?|varias|varios|dos|tres|cuatro|cinco|seis|diez|docena|cada|y|e|o|pero|cuanto|cuanta|cuantos"
            + "|cuantas|que|foto|envio|entrega)\\b)[a-z]+)){1,8})?";
    private static final Pattern DESCUENTO = entero(
            "(?:no )?(?:me |nos )?(?:puedes|pueden|podrias|podrian|podras|podran|puede|podria) (?:hacer|dar|dejar|ofrecer|conseguir|aplicar)(?:me|nos)?" + UN_DESCUENTO + EN_QUE_ARTICULO,
            "(?:no )?(?:me|nos) (?:haces|hacen|hace|harias|harian|das|dan|da|darias|darian|ofreces|ofrecen|consigues)" + UN_DESCUENTO + EN_QUE_ARTICULO,
            "(?:hazme|haganme|dame|denme|quiero|quisiera|necesito|se puede|se podria|habra forma de|hay forma de|es posible)(?: (?:hacer|dar|tener|que me hagan|que me hagas|que me des|que me den))?"
                    + UN_DESCUENTO + EN_QUE_ARTICULO);

    private static final String LLEVARLO = "(?:llevar|traer|mandar|enviar|entregar|dejar)(?:l[oa]s?|mel[oa]s?|me|noslo|nosla)?(?: (?:el pedido|mi pedido|las cosas|los productos|el producto|todo))?";
    private static final String LA_ENTREGA = "(?:(?:el|la|los|las|un|su|sus|de|del|por|hacer) )*(?:envios?|entregas?|flete|servicio a domicilio|servicio de entrega|entrega a domicilio|envio a domicilio|" + LLEVARLO
            + "|que (?:me |nos )?l[oa]s? (?:lleven|traigan|manden|envien|entreguen)|ir a dejarl[oa]s?)";
    private static final String CUESTA = "(?:cobran|cobras|cobra|cobrarian|cobraria|cobrarias|cuesta|cuestan|costaria|sale|saldria|seria|es|vale|sale mas o menos|pagaria|tengo que pagar|hay que pagar|se paga)";
    private static final String DE_MAS = "(?: (?:extra|adicional|aparte|mas o menos|aproximadamente|aprox|algo|por))*";
    private static final String LUGAR = "lugar";
    /** A dónde: lo que siga a «a», «hasta», «en»… No se adivina aquí si es una de las zonas. */
    private static final String A_DONDE = "(?: a domicilio)?(?: (?:a|hasta|en|para|hacia|aqui en|aca en|alla en|ahi en) (?<" + LUGAR + ">[a-z][a-z0-9 ]{1,45}?))?";
    private static final Pattern COSTO_DE_ENTREGA = Pattern.compile(ANTES + "(?:"
            + "(?:en |a |como )?(?:cuanto|que precio|que costo)(?: (?:me|nos|te|se|mas|es lo que))*(?: " + CUESTA + ")" + DE_MAS + " " + LA_ENTREGA
            + "|(?:cual es |que |cuanto es |saber )?(?:(?:el|su) )?(?:costo|costos|precio|cargo)(?: (?:extra|adicional))? (?:(?:tiene|tienen|de|del|por|seria|para) )+" + LA_ENTREGA
            + "|" + LA_ENTREGA + "(?: a domicilio)? (?:(?:tiene|tienen|lleva|llevan|genera|trae|es con|con) (?:(?:algun|un|algo de) )?(?:costo|cargo)(?: (?:extra|adicional|aparte))?|es gratis|es gratuit[oa]|sale gratis"
            + "|se cobra(?: aparte)?|lo cobran|la cobran|cuanto (?:cuesta|cuestan|sale|es|seria|cobran|vale|costaria))"
            + "|(?:me |nos |se |lo |la )?(?:cobran|cobras|cobra|cobrarian|cuesta|hay que pagar|se paga)" + DE_MAS + " " + LA_ENTREGA
            + "|(?:hay|tienen|tiene|lleva) (?:(?:algun|un) )?(?:costo|cargo)(?: (?:extra|adicional))? (?:(?:de|por|del) )?" + LA_ENTREGA
            + ")" + DE_MAS + A_DONDE + DE_MAS + DESPUES);
    /** «A mi casa», «aquí»: no dijo un lugar que se pueda buscar en las zonas. */
    private static final Pattern SIN_LUGAR = Pattern.compile("(?:mi|la|una|tu) (?:casa|domicilio|trabajo|direccion|colonia|pueblo|comunidad)|domicilio|casa|aca|aqui|alla|ahi");
    private static final Pattern PREGUNTA_ALGO_MAS = Pattern.compile("\\b(?:y|e|o|u|pero|si|que|cuanto|cuando|como|aceptan|tienen|hay)\\b");

    /** A dónde preguntó cuánto cuesta llevarlo, tal como lo dijo («tejupilco»). Vacío si no dijo un lugar. */
    public static Optional<String> lugarDeLaEntrega(String texto) {
        String t = normal(texto);
        Matcher m = COSTO_DE_ENTREGA.matcher(t);
        return !esLargo(t) && m.matches() ? Optional.ofNullable(m.group(LUGAR)).map(String::trim).filter(lugar -> !SIN_LUGAR.matcher(lugar).matches()) : Optional.empty();
    }

    private static boolean preguntaElCostoDeEntrega(String t) {
        Matcher m = COSTO_DE_ENTREGA.matcher(t);
        return m.matches() && (m.group(LUGAR) == null || !PREGUNTA_ALGO_MAS.matcher(m.group(LUGAR)).find());
    }

    // ─────────────── R78: factura y QR de la campaña ───────────────

    private static final String UNA_FACTURA = "(?:(?:la|una|las|alguna|algun tipo de|mi|con|de) )*(?:facturas?|facturacion|(?:comprobantes?|recibos?) fiscal(?:es)?)(?: (?:electronicas?|fiscal|fiscales|del sat))?";
    /** «De mi compra», «si compro algo». Con un artículo o con piezas («si compro 12 piezas») dice algo más y sigue la IA. */
    private static final String SI_COMPRO = "si (?:les |te |le )?(?:compro|llevo|pido|hago (?:un|mi) pedido|hago (?:una|mi) compra)(?: (?:algo|ahi|aqui|alli|hoy|con ustedes|contigo|en la tienda|en linea|por aqui"
            + "|por whatsapp|un articulo|varias cosas))*";
    private static final String DE_SU_COMPRA = "(?: (?:(?:de|en|por|para|con|del) )?(?:(?:el|la|los|las|mi|mis|un|una|su|sus|lo|que|este|esta|ese|esa|todo|toda|todos|todas) )*"
            + "(?:compras?|pedidos?|productos?|articulos?|ventas?|cosas?|eso|esto|todo|apartados?|compre|compro|tienda|negocio))?(?: " + SI_COMPRO + ")?";
    private static final String QUIENES = "(?:" + SI_COMPRO + " )?(?:(?:me|nos|se|ustedes|la tienda|el negocio|aqui|ahi|tambien|no|si|les|te) )*";
    private static final String FACTURAR = "(?:facturar(?:me|nos|lo|la|melo|mela)?|(?:hacer|dar|emitir|pedir|solicitar|sacar|tener|obtener|generar|mandar|enviar|expedir|extender)(?:me|nos|les|te)? " + UNA_FACTURA + ")";
    private static final Pattern FACTURA = entero(
            QUIENES + "(?:hacen|haces|hace|dan|das|da|darian|emiten|emites|emite|tienen|tienes|tiene|manejan|manejas|maneja|expiden|expide|entregan|entregas|entrega|sacan|sacas|ofrecen|ofreces|generan"
                    + "|mandan|extienden|incluyen|incluye|hay|viene|vienen|trae|traen|cuentan|cuenta) " + UNA_FACTURA + DE_SU_COMPRA,
            QUIENES + "(?:facturan|facturas|factura|facturarian|facturarias|facturaria)" + DE_SU_COMPRA,
            QUIENES + "(?:puedes|pueden|puede|puedo|podemos|podrias|podrian|podria|podran|podra|es posible|hay forma de|hay manera de|como puedo|como le hago para|como hago para|que necesito para|que ocupo para"
                    + "|que datos necesitan para|que se necesita para)(?: (?:que|me|nos|les|te))* " + FACTURAR + DE_SU_COMPRA,
            "como (?:pido|solicito|saco|obtengo) " + UNA_FACTURA + DE_SU_COMPRA,
            "(?:quiero|quisiera|necesito|necesitaria|ocupo|requiero|me gustaria|voy a (?:necesitar|querer|ocupar|requerir))(?: que me (?:den|des|hagan|hagas|manden|mandes|emitan))? (?:" + UNA_FACTURA + "|" + FACTURAR
                    + "|que me (?:facturen|factures|lo facturen|la facturen))" + DE_SU_COMPRA,
            UNA_FACTURA + DE_SU_COMPRA);
    private static final Pattern NOMBRA_LA_FACTURA = Pattern.compile("\\bfactur\\w*");
    /** Junto con la factura preguntó algo que sí ve una persona (o el pago, su pedido…): el aviso de la IA puede ser por eso. */
    private static final Pattern ADEMAS_DE_LA_FACTURA = Pattern.compile("\\b(?:garant\\w*|cambi\\w*|devol\\w*|reembols\\w*|descuent\\w*|rebaj\\w*|envi\\w*|entreg\\w*|llev(?:an|as|ar\\w*)|domicilio|qr|pedidos?|apartad\\w*"
            + "|abon\\w*|pag\\w*|transfer\\w*|persona|encargad[oa]|asesor\\w*|duen[oa]|medidas?|tallas?|material|original\\w*)\\b");

    /** «Si compro 12 piezas, ¿dan factura?»: nombra la factura y nada que tenga que ver una persona. */
    public static boolean soloLeFaltaSaberDeLaFactura(String texto) {
        String t = normal(texto);
        return NOMBRA_LA_FACTURA.matcher(t).find() && !ADEMAS_DE_LA_FACTURA.matcher(t).find();
    }

    public static String noFacturamos() {
        return "Una disculpa, no facturamos 😊 ¿Te ayudo con algo más? 💖";
    }

    private static final String EL_QR = "(?:(?:mi|el|un|este|ese) )*(?:codigo )?qr(?: (?:(?:de|del|en|por|para|al|la|el|mi|esta|esa|su|dia|los) )*(?:campana|reyes|navidad|meta|promocion|juguetes|correo|email|compras?))*";
    private static final String USARLO = "(?:us|utili|present|ensen|muestr|mostr|valid|aplic|canje|escane|activ|registr|hag|hac)\\w*";
    private static final String COMO_SE_USA = "(?:como|donde|en donde|a donde|cuando|a quien|con quien|que)(?: (?:se|lo|le|les|me|puedo|debo|deberia|podria|tengo|tendria|hay|que|es que))* " + USARLO;
    private static final String CON_EL = "(?: (?:con (?:el|eso|ese|ello)|en la tienda|ahi|aqui|para (?:usarlo|validarlo|que valga)))*";
    private static final Pattern USAR_EL_QR = entero(
            "(?:(?:ya|aqui|ahi|pues|yo) )*(?:tengo|traigo|recibi|cuento con|me (?:llego|mandaron|enviaron|dieron|aparecio|salio))(?: ya| aqui)? " + EL_QR
                    + "(?:(?: (?:y|pero|entonces|ahora|luego))* (?:(?:no se |quiero saber |dime )?" + COMO_SE_USA + CON_EL + "|que (?:hago|sigue|procede)|como funciona|quiero " + USARLO + "|puedo " + USARLO + "))?",
            COMO_SE_USA + "(?: con)? " + EL_QR + "(?: en la tienda| ahi| aqui)?",
            "(?:(?:me|les|te) )*(?:quiero|quisiera|puedo|podria|necesito|me gustaria|vengo a|voy a|deseo|puedes|pueden|podrias|podrian|ayudas a|ayudan a|ayudame a)(?: (?:ayudar a|me|les|te))* " + USARLO + " " + EL_QR);
    private static final Pattern NOMBRA_EL_QR = Pattern.compile("\\bqr\\b");
    private static final Pattern COMO_LO_USO = entero(COMO_SE_USA + CON_EL);

    /** ¿El cliente está hablando de su QR? También «¿y cómo lo uso?»: de qué habla lo dice la respuesta de la IA. */
    public static boolean hablaDeSuQr(String texto) {
        String t = normal(texto);
        return NOMBRA_EL_QR.matcher(t).find() || (!esLargo(t) && COMO_LO_USO.matcher(t).matches());
    }

    private static String normal(String texto) {
        return TextosDePedido.clave(texto);
    }

    /** Con tantas palabras ya dice algo más que la pregunta: ni se compara (así un mensaje enorme tampoco atora nada). */
    private static boolean esLargo(String t) {
        return t.split(" ").length > 22;
    }

    /** Qué pregunta del negocio es el mensaje, o vacío si no es una de estas o dice algo más. */
    public static Optional<Tema> leer(String texto) {
        String t = normal(texto);
        if (t.isEmpty() || esLargo(t)) {
            return Optional.empty();
        }
        if (ABIERTO_AHORA.matcher(t).matches()) {
            return Optional.of(Tema.ABIERTO_AHORA);
        }
        if (PreguntaPorUnDia.es(t)) {
            return Optional.of(Tema.ABIERTO_UN_DIA);
        }
        if (GARANTIA_O_CAMBIOS.matcher(t).matches()) {
            return Optional.of(Tema.GARANTIA_O_CAMBIOS);
        }
        if (DESCUENTO.matcher(t).matches()) {
            return Optional.of(Tema.DESCUENTO);
        }
        if (preguntaElCostoDeEntrega(t)) {
            return Optional.of(Tema.COSTO_DE_ENTREGA);
        }
        if (FACTURA.matcher(t).matches()) {
            return Optional.of(Tema.FACTURA);
        }
        if (USAR_EL_QR.matcher(t).matches()) {
            return Optional.of(Tema.USAR_EL_QR);
        }
        if (CADA_CUANDO_SE_ABONA.matcher(t).matches()) {
            return Optional.of(Tema.CADA_CUANDO_SE_ABONA);
        }
        if (CUANTO_SE_GUARDA.matcher(t).matches() && HABLA_DE_GUARDAR.matcher(t).find()) {
            return Optional.of(Tema.CUANTO_SE_GUARDA_EL_APARTADO);
        }
        if (CUANTO_SE_ABONA.matcher(t).matches()) {
            return Optional.of(Tema.CUANTO_SE_ABONA);
        }
        return Optional.empty();
    }

    /** Sí o no según la hora, y el horario con sus días. Vale también en días festivos (mismo horario según el día de la semana). */
    public static String siEstaAbierto(HorarioDeAtencion horario, Instant ahora) {
        if (horario.abiertoEn(ahora)) {
            return "¡Sí! Ahorita está abierto, hasta " + horario.cierreConArticulo(ahora) + " 😊 El horario es de " + horario.aTexto()
                    + ". ¿Te ayudo con algo?";
        }
        return "Ahorita está cerrado. El horario es de " + horario.aTexto() + " 😊 Por aquí te ayudo a cualquier hora, ¿qué estás buscando? 💖";
    }

    /** Los mismos datos que las reglas de Apartado e Ir pagando que lee la IA (ChatbotWhatsappService.REGLAS_PEDIDO). */
    public static String cuantoSeGuardaElApartado() {
        return "Te guardamos tu apartado hasta que lo termines de pagar, máximo 30 días 😊 ¿Te ayudo con algo más? 💖";
    }

    public static String cuantoSeAbona() {
        return "No hay una cantidad fija: depende del total de tu compra. Como referencia, cada abono puede ser de alrededor del 20% del total 😊 "
                + "La cantidad y las fechas las acuerdas con una persona del negocio 💖";
    }

    public static String cadaCuandoSeAbona() {
        return "Las fechas de tus abonos las acuerdas con una persona del negocio 😊 Como referencia, cada abono puede ser de alrededor del 20% del "
                + "total de tu compra 💖";
    }

    // ─────────────── R70: explícame la campaña ───────────────

    private static final Set<String> CABEN_AL_PEDIR_QUE_LA_EXPLIQUEN = Set.of(
            "hola", "holi", "buenas", "buenos", "buen", "dia", "dias", "tardes", "noches", "oye", "oiga", "disculpa", "disculpe", "perdon", "una", "pregunta",
            "duda", "tengo", "y", "e", "o", "pero", "entonces", "ok", "bueno", "si", "por", "favor", "porfa", "porfavor", "plis", "gracias", "a", "ver", "me", "nos",
            "te", "se", "la", "lo", "el", "su", "esa", "esta", "eso", "esto", "ese", "de", "del", "en", "sobre", "acerca", "que", "como", "cual", "es", "son", "mas",
            "bien", "algo", "todo", "hay", "tienen", "tienes", "traen", "puedes", "podrias", "pueden", "quiero", "quisiera", "queria", "necesito", "gustaria",
            "interesa", "das", "dan", "dame", "dime", "decir", "explicame", "explicamela", "explica", "explicas", "explicar", "explicarme", "expliques", "expliquen",
            "expliqueme", "explicacion", "cuentame", "cuentas", "contar", "contarme", "platicame", "platicas", "platicar", "saber", "informacion", "info", "informes",
            "detalles", "funciona", "trata", "consiste", "participo", "participar", "participa", "campana", "reyes", "navidad", "vigente", "actual", "mencionas",
            "mencionaste", "dices", "dijiste");
    /** Por sí sola, «campaña» no pide que se la expliquen; hace falta una de estas. */
    private static final Pattern EXPLICAR = Pattern.compile(
            "\\b(expli\\w+|cuentame|cuentas|contar\\w*|platic\\w+|saber|informacion|info|informes|detalles|funciona|trata|consiste|particip\\w+|(?:que|como) es)\\b");
    private static final Pattern DE_JUGUETES = Pattern.compile("\\bcampana (?:de |con )?(?:los |sus )?juguetes\\b");

    private static final String CAMPANA = "campana";
    /** Termina preguntando si se la explica. Los «*+» no regresan sobre lo ya leído: un mensaje largo no se atora (R75). */
    private static final Pattern OFRECE_EXPLICARLA = Pattern.compile("\\bexpli[^.!?]*+\\?[^\\p{L}]*+\\z");
    private static final Set<String> DICE_QUE_SI = Set.of("si", "sip", "simon", "claro", "va", "dale", "sale", "orale", "andale", "ver", "adelante", "obvio", "explicame",
            "explicamela", "explica", "explicala", "expliques", "cuentame", "platicame", "dime", "quiero", "gustaria", "interesa", "funciona", "trata", "consiste", "porfa",
            "favor");
    private static final Set<String> CABEN_EN_EL_SI = Set.of("ok", "okay", "bueno", "gracias", "a", "por", "plis", "me", "te", "la", "lo", "que", "como", "de", "se", "en",
            "es", "mas", "bien", "saber", "campana", "aja", "ajam", "pues", "y", "hola");

    /**
     * «Explícame la campaña», «¿de qué trata la campaña de Reyes?», «¿cómo funciona la campaña?»: solo pide que se la expliquen. Preguntar qué
     * juguetes trae, si ya le toca, cómo usar su QR o cuánto lleva es otra cosa. {@code nombre} es el de la campaña de hoy.
     */
    public static boolean pideExplicarLaCampana(String texto, String nombre) {
        String t = normal(texto);
        String n = normal(nombre);
        if (!n.isEmpty()) {
            t = (" " + t + " ").replace(" " + n + " ", " campana ").trim().replaceAll("\\bcampana (?:del? |la )*campana\\b", "campana");
        }
        t = DE_JUGUETES.matcher(t).replaceAll("campana");
        return t.contains("campana") && t.split(" ").length <= 18 && EXPLICAR.matcher(t).find()
                && Arrays.stream(t.split(" ")).allMatch(CABEN_AL_PEDIR_QUE_LA_EXPLIQUEN::contains);
    }

    /** Nombra la campaña y termina con «¿quieres que te la explique?». */
    private static boolean ofreceExplicarLaCampana(String ultimoDelBot) {
        String t = Normalizer.normalize(ultimoDelBot.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        int campana = t.indexOf(CAMPANA);
        return campana >= 0 && OFRECE_EXPLICARLA.matcher(t).useTransparentBounds(true).region(campana + CAMPANA.length(), t.length()).find();
    }

    /** «Sí», «sí, explícamela», «a ver», justo cuando lo último que dijo el bot fue «¿Quieres que te la explique?». «Ok, gracias» no es un sí. */
    public static boolean aceptaQueSeLaExpliquen(String texto, String ultimoDelBot) {
        if (texto == null || ultimoDelBot == null || !ofreceExplicarLaCampana(ultimoDelBot)) {
            return false;
        }
        if (LecturaDeCompra.esAfirmacion(texto)) {
            return true;
        }
        String[] palabras = normal(texto).replaceAll("\\bs+i+\\b", "si").split(" ");
        return Arrays.stream(palabras).allMatch(w -> DICE_QUE_SI.contains(w) || CABEN_EN_EL_SI.contains(w))
                && Arrays.stream(palabras).anyMatch(DICE_QUE_SI::contains);
    }
}
