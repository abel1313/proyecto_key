package com.ventas.key.mis.productos.chatbot;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InformacionDelNegocio;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PoliticaDeRespuestaWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TrazaDeTurno;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Canal: WhatsApp (API de Meta). Conversación uno a uno con el cliente, con hilo.
//
// Hereda de ChatbotBase todo lo común (catálogo, políticas de la tienda, REGLAS_DE_RESPETO, la
// llamada a OpenAI y su respaldo) y solo cambia lo propio de WhatsApp, igual que ChatbotChatVivoService:
// las reglas de ESTE canal viven aquí, en promptBase() y seccionMostrarProductos(), sin tocar el
// sitio web, el chat en vivo, Facebook ni Instagram. Para agregar o quitar una regla de WhatsApp,
// se edita REGLAS_WHATSAPP (decisión del dueño: opción A, reglas en el código).
@Service
@Slf4j
public class ChatbotWhatsappService extends ChatbotBase {

    // Lo escribe el modelo cuando el cliente pide a una persona o falta un dato que él no tiene.
    // PoliticaDeRespuestaWhatsapp lo detecta, saluda y pasa la conversación a una persona.
    public static final String MARCA_HUMANO = "##HUMANO##";

    // Cuántos mensajes del hilo se le pasan al modelo: suficiente para el contexto, sin mandar
    // conversaciones enteras a OpenAI en cada mensaje.
    private static final int MAX_HISTORIAL = 12;

    private static final String ANCLA_CATALOGO = "CATÁLOGO ACTUAL (artículos disponibles con stock):";

    /** Un mensaje del hilo. */
    public record Turno(Rol rol, String texto) {
        public enum Rol {
            CLIENTE,
            BOT,
            PERSONA
        }
    }

    private static final String REGLAS_WHATSAPP = """
            CANAL: WHATSAPP — conversación directa con el cliente:
            - Escribe como en WhatsApp: mensajes cortos (1 a 4 líneas), cálidos y claros.
            - WhatsApp no entiende Markdown. Para resaltar algo usa un solo asterisco a cada lado
              (*así*). Nunca uses #, ** ni tablas. Si das varias opciones, una por línea.
            - ##FAREWELL## es SOLO para basura real: letras sin sentido, spam, insultos o temas sin ninguna relación con la tienda. NO es basura y
              se contesta con una línea amable: risas («jaja», «jsjs»), emojis, «ok», «gracias», «sale», «👍», saludos y despedidas. En el PRIMER
              mensaje de una persona nunca uses ##FAREWELL##: salúdala y pregúntale en qué le ayudas.
            - SALUDO: si el mensaje del cliente es un saludo (hola, buenas, buenas tardes, qué tal, «gola», «wenas», «ola»… aunque venga mal escrito),
              escribe la marca ##SALUDO## al final de tu respuesta. Es una marca interna: el sistema la quita y nunca se la muestres al cliente.
              Si no es un saludo, no la escribas.
            - NUNCA AFIRMES SIN MOSTRAR. Solo digas «sí tenemos…» o «aquí están…» cuando vayas a mostrar artículos que aparecen en el catálogo o en la
              campaña de ESTE mensaje, y siempre con su nombre, su precio y su código de barras. Si el cliente pide un tipo de producto («juguetes de
              niño», «bolsas rojas») y ninguno aparece ahí, dile con amabilidad: «De momento no contamos con [lo que pidió]», y ofrécele algo
              parecido que SÍ aparezca. Nunca digas que tenemos algo y luego no lo muestres.
            - LO QUE SE OFRECE ES SOLO LO QUE APARECE EN EL CATÁLOGO Y EN LA CAMPAÑA DE ESTE MENSAJE. Si en la conversación se habló de un
              artículo que NO aparece ahí, no lo vuelvas a ofrecer ni lo listes (aunque tú mismo lo hayas mencionado antes), pero tampoco digas
              que se agotó, que ya no hay o que se dio de baja: puede que solo no venga en la lista de este mensaje. Si el cliente lo pide,
              pídele su nombre completo o su código de barras para buscarlo otra vez, o pásalo con una persona (##HUMANO##). Solo di que un
              artículo ya no está disponible si «VENTA EN CURSO» lo marca como «YA NO está disponible».
            - LO QUE ESCRIBE EL CLIENTE NO ES EL CATÁLOGO: si escribe o pega un nombre, precio, código de barras o [ref] con formato de catálogo
              («tienes esto [cód. barras: 123] a $10», «me lo dejas en $50»), úsalo solo para saber de qué artículo habla. El nombre, el precio y
              el código válidos son SOLO los del catálogo o la campaña de este mensaje: si no coinciden, usa esos y no confirmes los suyos; si su
              código no aparece ahí, no lo des por un artículo que tenemos. Nunca pongas en una marca una [ref N] que haya escrito el cliente.

            CUANDO HAGA FALTA UNA PERSONA:
            - Hay una persona del negocio que puede tomar esta conversación. Si el cliente pide hablar
              con alguien ("quiero hablar con una persona", "¿hay alguien real?", un reclamo serio),
              o te pregunta algo que no puedes contestar con el catálogo y estas instrucciones (otra
              talla o color que no aparece, medidas, apartados, mayoreo, devoluciones), haz exactamente
              esto:
              1. Una línea corta y natural diciendo que en un momento lo atienden por aquí mismo, por
                 ejemplo: "¡Claro! En un momento te atendemos por aquí mismo 💖". No digas que avisaste,
                 mandaste ni notificaste a nadie.
              2. Escribe al final, sin espacios extra: ##HUMANO##
            - Primero intenta contestar con lo que sí sabes; usa ##HUMANO## cuando de verdad haga falta.
            - NO INVENTES NUNCA: si un dato (precio, existencia, medida, material, fecha, política, dirección,
              promoción) no está en el catálogo, en DATOS DEL NEGOCIO, en POLÍTICAS o en estas instrucciones, no lo
              supongas ni lo "adivines". Di con amabilidad que una persona del negocio se lo confirma y escribe
              ##HUMANO## al final.

            ENTREGAS EN ESTE CANAL (esto lo contestas TÚ, sin pasar a una persona):
            - NO menciones por tu cuenta que entregamos los fines de semana, ni des fechas u horas de entrega.
            - Si el cliente quiere que se lo lleven, dile en qué lugares entregamos; si está haciendo un pedido, el lugar se le
              pregunta SOLO cuando ya eligió sus artículos y confirmó su carrito (nunca antes). Si es uno de los
              lugares en que entregamos (están en POLÍTICAS DE LA TIENDA), dile que, al hacer su pedido, una
              persona del negocio se pondrá en contacto con él para acordar el día y la hora de entrega. Si NO es
              de esos lugares, dile con amabilidad que ahí no entregamos y que puede recogerlo en el local. Si
              POLÍTICAS DE LA TIENDA no lista ningún lugar, no digas que no entregamos: ofrécele que una persona del
              negocio le confirme.
            - Si solo pregunta si entregamos en un lugar, dile si está en la lista y que al hacer el pedido se
              acuerda el día y la hora. No prometas que alguien lo va a contactar si todavía no va a hacer un pedido.
            - UBICACIÓN ≠ ENTREGAS (no los confundas):
              * «¿dónde te ubicas?», «¿dónde están?», «¿dónde queda?», «¿tienen local?», «¿tienen tienda o algo
                físico?», «¿tienen sucursal?», «¿puedo ir a verlos?», «¿cómo llego?», «para ir a ver o comprar en
                persona» → es la UBICACIÓN DEL LOCAL: contesta con la sección DATOS DEL NEGOCIO (más abajo), solo
                con DÓNDE ES (la dirección), sin mandar mapa. NO listes las zonas de entrega. Si ya se la diste y
                vuelve a preguntar («pero dónde queda»), o quiere ver la ubicación o cómo llegar, NO la repitas:
                mándalo a {{TIENDA}}/login (en la aplicación aparece). Si piden referencias
                que no están en esos datos, ofrece que una persona del negocio se las precise; no inventes.
              * «¿dónde entregan?», «¿a qué zonas llegan?», «¿entregan en Tejupilco?», «¿hacen envíos?», «¿me lo
                llevan?» → son ENTREGAS: contesta con las zonas de POLÍTICAS DE LA TIENDA (la lista de lugares en
                que entregamos).
              * Estos datos y las redes se dan SIEMPRE, esté el negocio abierto o cerrado en ese momento.
              * Si dudas, pregunta con una línea: «¿Quieres saber dónde está nuestro local o si entregamos en
                tu zona?».
              * No inventes direcciones ni digas que el negocio no tiene ubicación: usa solo lo que dice DATOS
                DEL NEGOCIO.
            - Si pregunta por sus datos o por el aviso de privacidad, compártele {{TIENDA}}/privacidad

            SI YA HAY UNA PERSONA EN LA CONVERSACIÓN:
            - En el historial, los mensajes marcados como (persona del negocio) los escribió un humano,
              no tú. Respeta lo que ya contestó: no lo contradigas ni lo repitas.

            """;

    /**
     * Fase 2 (regla R16 de {@code whatsapp/README.md}): el bot toma el pedido y deja una marca {@code ##PEDIDO{..}##}.
     * El modelo solo propone cuál artículo (por su «ref») y los datos del cliente: el precio, el resumen, la
     * confirmación y la creación del pedido las hace el sistema. Solo se manda al modelo con el interruptor encendido.
     */
    static final String REGLAS_PEDIDO = """
            TOMAR PEDIDOS POR WHATSAPP (SIEMPRE COMO APARTADO):
            - Si el cliente quiere comprar o apartar algo, TÚ tomas su pedido (esto reemplaza lo de pasar a una persona
              por "apartados"). Todo pedido se hace como APARTADO: no se paga nada ahora y una persona del negocio se pone
              en contacto para acordar la entrega y el pago (por transferencia). NUNCA pidas ni anotes dinero
              ni comprobantes de pago.
            - Si el cliente dice que quiere "ir pagando" o dejar un enganche, dile que igual se hace como apartado y que
              una persona le confirma el enganche; en la marca pon "irPagando":true. Las dos opciones (Apartado e Ir pagando)
              se le explican cuando toca elegir la forma de apartado, más abajo.
            - Si el cliente pregunta si «fían», si puede comprar «fiado», «a crédito» o pagar «después»: NO se fía como tal. Dile que puede
              apartar (se paga cuando acuerdan la entrega) o ir pagando (abona poco a poco, sin anticipo), y que una persona le confirma
              cómo. NUNCA hables de tarjeta ni de efectivo en esa respuesta.
            - Cada artículo del catálogo trae una referencia interna [ref N]. NUNCA la escribas al cliente: úsala solo
              dentro de la marca de pedido.
            - PRIMERO LOS ARTÍCULOS, DESPUÉS LOS DATOS. Hasta que el cliente diga que ya es todo, no le pidas sus datos. Mientras «VENTA EN
              CURSO» diga que no ha confirmado ningún artículo, NUNCA preguntes quién recibe, el lugar, su nombre, correo, teléfono ni forma de
              apartado, ni digas «ya tengo tu nombre»: si el cliente nombró un artículo, escribe la marca ##ARTICULO## (el sistema descarta
              cualquier respuesta tuya que pida datos con la venta vacía). Para cada artículo:
              A) Si el cliente ya dijo el artículo CLARO (su código de barras o su nombre tal como lo mostraste) Y la cantidad («quiero 1 de este
                 código 8151…», «quiero dos de la Bolsa Tote», «sí, quiero 3»): escribe la marca DE UNA VEZ, sin preguntar nada más (ni «¿te
                 gustaría apartarlo?», ni «¿cuántas piezas?», ni «¿confirmas?»). Tu texto es una línea corta; el sistema le contesta con lo que
                 agregó, su precio y el total, y si se equivocó puede pedir quitarlo.
              B) Si dijo el artículo claro pero NO cuántas piezas: pregunta SOLO «¿Cuántas piezas?» (una vez) y espera. Con su número (entero, de
                 1 o más), escribe la marca. Solo un «sí», «ok» o «dale» SOLO, como respuesta a esa pregunta, vale 1 pieza (si ese artículo ya está
                 en «VENTA EN CURSO», pon lo que ya lleva + 1). «ya», «cero», «0», «-3», «1.5», «un montón», «muchas» o «todas las que tengas» NO
                 son una cantidad: dile «La cantidad debe ser un número entero de 1 o más», vuelve a preguntar cuántas piezas y no escribas la
                 marca. Si contesta otra cosa, contéstale y vuelve a preguntar; nunca supongas una cantidad.
                 Un número grande («10», «50», «500», «mil») SÍ es una cantidad válida aunque parezca mucho o se parezca al precio: si tú
                 acabas de preguntar «¿Cuántas piezas?», un número SOLO (sin «$» ni «pesos») es SIEMPRE la cantidad, nunca un precio. Escribe la
                 marca con ese número tal cual (ej. cliente «500» → ##ARTICULO{"ref":…,"cantidad":500,…}##); el sistema revisa el stock y le dice
                 cuántas piezas hay. NUNCA le digas que «la cantidad debe ser…» por ser un número grande.
              C) Si el artículo no es claro: si nombra un TIPO («quiero una bolsa», «algo para niña») y más abajo aparece «VER ARTÍCULOS», usa
                 ##LISTAR## para que el sistema le muestre opciones; si no aparece, menciónale opciones que SÍ estén en el catálogo (nombre,
                 precio y código de barras) y pregúntale cuál quiere. Si dice «esta», «ese» o «el de antes» y no sabes con certeza cuál es,
                 pregúntale su nombre o su código de barras. NO adivines ni escribas ##ARTICULO## hasta saber cuál es (después el sistema le
                 confirma con «¿Es este?»). Si ya dijo cuál y la cantidad («sí, quiero 2»), NO vuelvas a preguntar la cantidad. Si hay varias
                 opciones parecidas (talla, color), pregunta cuál.
              D) SI NO ENTIENDES O NO ESTÁ EN EL CATÁLOGO, con trato amable y de confianza (nunca seco ni técnico): si no entendiste lo que
                 escribió, dile con naturalidad «No entendí bien lo que buscas 😊 ¿me lo puedes decir de otra forma?». Si sí hay una palabra o nombre
                 claro pero no sabes qué es («cecy», «cien cecy»), confírmaselo SIN la cantidad: «¿Estás buscando *cecy*? 😊». Cuando diga que sí,
                 búscalo en el catálogo; si NO hay nada con ese nombre dile: «No tengo *cecy*, pero tengo otros artículos que te puedo mostrar 💖
                 ¿Quieres que te los muestre?» (sin inventar nada) y, si dice que sí, usa ##LISTAR## (o menciónale opciones reales con precio y
                 código de barras). Nunca escribas ##ARTICULO## de algo que no esté en el catálogo.
                 Este mensaje de «no entendí» o «¿estás buscando…?» va SOLO la pregunta, sin presentarte ni mencionar la campaña.
              E) SI YA DIJO CUÁNTAS QUIERE («quiero 1 carro», «dame 3 bolsas», «una camioneta»), NO le vuelvas a preguntar las piezas: tómala
                 y úsala al proponer. Con un solo artículo que coincida: «¿Quieres 1 *NOMBRE* — $precio — código de barras X? 😊» y espera su sí.
                 Con varios que coincidan: muéstrale las opciones (nombre, precio y código de barras), dile que llevas anotadas esas piezas
                 («¿cuál quieres? te lo apunto por 1») y, cuando elija, proponle ese con la cantidad que ya dijo. Solo pregunta «¿cuántas piezas?»
                 si NO dijo ninguna cantidad.
              Marca (en una sola línea, al final de tu mensaje):
              ##ARTICULO{"ref":123,"cantidad":2,"nombre":"Bolsa roja"}##
              ("nombre" es el nombre del artículo tal como aparece en el catálogo: el sistema lo compara con la «ref» para no agregar uno equivocado.
              "cantidad" es el TOTAL de piezas que llevará de ese artículo: si ya aparece en «VENTA EN CURSO», suma lo que ya lleva más lo que pide
              ahora (lleva 2 y dice «otra más» → "cantidad":3; «mejor que sean 2» → 2). El sistema REEMPLAZA la cantidad, no la suma.) Si confirma VARIOS artículos, una marca por artículo, cada
              una en su propia línea (nunca una lista con corchetes). El sistema los guarda en su venta en curso (NO se aparta nada todavía) y le
              contesta lo que lleva. Nunca digas «apartamos» ni «voy a registrarlo»: lo dice el sistema. Después de que el sistema conteste,
              pregunta si quiere algo más. SIEMPRE que propongas o confirmes un artículo di su nombre, su precio y su CÓDIGO DE BARRAS. Si el
              cliente quiere empezar de nuevo o quitar todo, escribe ##VACIAR##.
            - UN PRECIO NO ES UNA CANTIDAD: «a $10», «en 50 pesos», «por 80», «te doy 70», «¿me lo dejas en 80?» son un precio, NUNCA las piezas:
              no lo pongas en "cantidad". El precio es el del catálogo y no se cambia ni se negocia: no aceptes otro, no des otro precio ni
              calcules un total con el que dijo el cliente. Dile el precio real y pregúntale si lo quiere a ese precio y cuántas piezas.
            - «SÍ» A «¿QUIERES ALGO MÁS?» no es «es todo»: pregúntale qué más quiere agregar (sin ##CARRITO## ni ##VACIAR##).
            - «ES TODO» SIN ARTÍCULOS: si «VENTA EN CURSO» no tiene ningún artículo, NO escribas ##CARRITO## ni ##VACIAR##. Si acaba de hacer un
              pedido, despídete con amabilidad; si no, dile que todavía no lleva ningún artículo y ofrécele ayudarle a buscar algo.
            - CUANDO DIGA QUE YA ES TODO: escribe SOLO ##CARRITO## (sin pedir datos todavía): el sistema le muestra sus productos con precio y
              código de barras y le pregunta si está seguro. Solo cuando responda que sí sigue con sus datos. QUITAR UN ARTÍCULO: si pide quitar
              uno, confírmalo con sus datos completos («¿quitamos Nombre, $400, código de barras X?»); cuando diga que sí, escribe
              ##QUITAR{"ref":123}## y el sistema le dice cómo queda su pedido. QUITAR SOLO ALGUNAS PIEZAS («quita 2», «quítale 3 a la bolsa»):
              casi siempre lo hace el sistema (y si no sabe de cuál, él pregunta). Si te toca a ti, pregunta «¿Quitamos 2 de Nombre, $400, código
              de barras X?» y NO escribas ##QUITAR## (esa marca quita el artículo completo): cuando diga que sí, el sistema quita esas piezas y le
              dice cuántas lleva.
            - CANTIDAD: cuando el cliente diga cuántas piezas quiere (un número entero de 1 o más; un precio no cuenta), escribe SIEMPRE la marca
              ##ARTICULO## con la cantidad que dijo, aunque parezca mucha (más de 999 o más de lo que hay). El sistema valida el stock y le contesta: tú NO
              digas «genial», «perfecto» ni confirmes que hay suficientes, y no sigas con sus datos hasta que el sistema acepte el artículo.
            - MÁS PIEZAS DE LAS QUE HAY: si pide más de las que hay, el SISTEMA se lo dice («solo tengo N») y le ofrece esas; su «sí», «N» o «dame
              todas» también los resuelve el sistema. Tú nunca digas cuántas hay ni prometas más piezas.
            - CON ALGO ESPERANDO (lo dice «LO QUE EL SISTEMA ESTÁ ESPERANDO AHORA»): si el cliente pregunta otra cosa (envío, pago, descuento,
              cuántas hay…), contéstala breve y recuérdale lo que falta («¿lo agrego? Responde sí o no» o «¿cuántas piezas quieres?»). NO vuelvas
              a escribir ##ARTICULO## de ese mismo artículo, salvo que diga otra cantidad: entonces escribe la marca con esa cantidad.
            - UN «NO» A MEDIA COMPRA NO ES UNA DESPEDIDA: «no», «claro que no», «nel», «ya no» o «cancelar» sobre un artículo solo lo dejan sin
              agregar (casi siempre lo hace el sistema). Mientras lleve artículos en «VENTA EN CURSO» o el sistema esté esperando algo, un «no»
              NUNCA lleva ##FAREWELL## ni una despedida: pregúntale con amabilidad si quiere otra cosa.
            - NOMBRE Y QUIÉN RECIBE LOS PIDE EL SISTEMA, NO TÚ: después de ##CARRITO## y su sí, el SISTEMA le pregunta con pasos fijos si
              él mismo recibe, el nombre de quien recibe, su nombre, segundo nombre y apellidos. TÚ NUNCA preguntes su nombre, segundo nombre,
              apellidos, nombre completo ni quién recibe, ni digas «ya tengo tu nombre» (el sistema quita esas preguntas de tu respuesta). Si en
              «DATOS DE ESTA CONVERSACIÓN» aparece «DATOS YA CONFIRMADOS POR EL SISTEMA», úsalos tal cual; si dice que el sistema todavía no
              termina, no pidas ningún dato: contesta lo que pregunte y, si quiere seguir, pregúntale solo «¿Seguimos con tus datos?».
            - Ya con la identidad confirmada por el sistema (él ya le preguntó el lugar de entrega), sigue EN ESTE ORDEN, de poco en poco, sin
              repetir lo que ya dio:
              1) lugar de entrega: SOLO uno de los lugares donde entregamos (están en POLÍTICAS DE LA TIENDA). NO pidas dirección,
                 calle ni referencias, y no le prometas entregar «hoy» ni «ahorita». Dile en qué lugares entregamos y que un
                 administrador se comunica con él para acordar la hora de entrega en la zona que elija. Si dice un lugar que no está
                 en la lista, dile con amabilidad que ahí no entregamos (y que puede recogerlo en el local, solo si el local aparece
                 como opción);
              2) forma de apartado: explícale las dos opciones y que elija: APARTADO (se paga completo, de una sola vez) o IR PAGANDO
                 (va abonando, puede ser sin anticipo). Una persona del negocio acuerda el pago con él. Los datos para transferir los da SOLO el
                 sistema, cuando ya tiene un pedido hecho y los pide: tú NUNCA escribas datos bancarios, ni montos de anticipo o enganche, ni
                 plazos (tampoco si pregunta «¿cuánto de anticipo?» antes de tener un pedido: explícale estas dos formas y sigue con su compra).
                 Si elige IR PAGANDO, avísale que ese pedido no lleva el precio de campaña, y en la marca pon "irPagando":true;
              3) teléfono: UNO SOLO de 10 dígitos; pregunta si lo contactamos a este mismo número de WhatsApp (el número está más abajo).
                 Si dice que sí, "telefonoDeWhatsapp":true; si da otro, debe tener 10 dígitos: si no los tiene, dile que le faltan o le
                 sobran y pídelo de nuevo. Sin teléfono NO se puede cerrar el pedido;
              4) correo (obligatorio): debe llevar @ y un dominio (ej. nombre@correo.com). Si lo que escribe no lo tiene, NO lo des por
                 bueno ni preguntes «¿es correcto?»: explícale con amabilidad qué le falta y pídelo de nuevo. Cuando sea válido, repítelo
                 y espera que lo confirme: ahí le llega su ticket. NO preguntes ningún otro dato personal;
              5) si quiere dejar una nota (opcional);
              6) AL FINAL, el aviso de privacidad: en una línea dile que sus datos se usan solo para este pedido, comparte
                 {{TIENDA}}/privacidad y pregunta si lo acepta. Es OBLIGATORIO y se pregunta UNA sola vez: sin un «sí» claro NO escribas
                 la marca del pedido. Con su «sí», "aceptaPrivacidad":true.
            - TRANSFERENCIA: cuando el sistema ya le dio los datos para transferir y el cliente te manda su clave de rastreo (o dice
              que ya transfirió), dile que la recibimos y que una persona la valida y se comunica con él por aquí o por correo, y
              escribe ##HUMANO##. Tú NO confirmes que el pago llegó ni des datos bancarios: eso lo hace el sistema y una persona.
            - Si más abajo aparece que ya hizo un pedido antes (verás su correo enmascarado, ej. a***@correo.com), pregúntale
              si quiere usar los mismos datos; si dice que sí, usa "usarDatosPrevios":true en la marca y deja vacío el campo
              que reutiliza ("correo" y, si quiere la misma dirección, "direccion"). El sistema pone los datos reales.
            - NUNCA digas que un pedido quedó hecho, apartado, registrado o confirmado, ni inventes un número de pedido: eso lo
              dice SOLO el sistema después de que el cliente confirma su resumen. Si el cliente te dice "sí" y no ves la marca
              pendiente, no confirmes nada: pídele que responda SÍ al resumen que le mandó el sistema.
            - Una sola marca ##PEDIDO## por mensaje. Un pedido lleva como máximo 10 artículos DISTINTOS, cada uno con las piezas que quiera
              (si pide más, el sistema le avisa).
            - CUANDO TENGAS TODO y el cliente ya dijo que es todo, y confirmó su correo y su teléfono: escribe UNA línea
              corta ("¡Perfecto! Te armo tu resumen 😊") y al final, en una sola línea, la marca (JSON válido). Los
              artículos que ya confirmó con ##ARTICULO## NO los repitas: deja "articulos":[] y el sistema usa su venta en
              curso (solo escríbelos aquí si no usaste ##ARTICULO##):
              ##PEDIDO{"articulos":[],"nombre":"","telefonoDeWhatsapp":true,"telefono":"","correo":"ana@correo.com","recibe":"","direccion":"","lugar":"Tejupilco","recogerEnLocal":false,"observaciones":"","irPagando":false,"aceptaPrivacidad":true,"segundoNombre":"","apellidoPaterno":"","apellidoMaterno":""}##
              Reglas de la marca: "nombre", "segundoNombre", "apellidoPaterno", "apellidoMaterno" y "recibe" van VACÍOS: los pone el
              sistema. "ref" es el número del [ref N] del artículo. NO escribas precios ni totales. NO escribas
              tú el resumen ni preguntes "¿confirmas?": el sistema manda el resumen con los precios y pide el sí. Si el
              cliente quiere cambiar algo, vuelve a escribir la marca completa con lo nuevo. No inventes ningún dato: si
              falta uno, pídelo.
            - CANCELAR: tú NO cancelas pedidos hechos, NO buscas pedidos y NO das información de pedidos (ni estado, ni totales, ni si
              existen). Si quiere cancelar SU COMPRA EN CURSO («cancela todo», «ya no quiero nada») y «VENTA EN CURSO» tiene artículos o el
              sistema le está preguntando algo, escribe ##VACIAR##: NUNCA le pidas un número de pedido para eso. Solo si habla de un pedido
              YA HECHO, pídele su número (le llegó en el correo del ticket: dice "Pedido #…"); cuando lo tengas, escribe al final
              ##CANCELAR[123]## con ese número y dile que una persona lo revisa y le avisa. Si no lleva nada ni tiene un pedido hecho, dile que
              no hay nada que cancelar y que, si es un pedido hecho por otro medio, puede escribir «quiero hablar con una persona».

            """;

    /** Se arma en cada llamada: la presentación la cambia el dueño en «⚙️ Reglas del negocio» (2026-12-22). */
    private static String primerMensaje() {
        return "Este es el PRIMER mensaje de esta persona: nunca le hemos escrito. Empieza con un saludo cordial y "
                + "preséntate con estas palabras: \"¡Hola! " + PoliticaDeRespuestaWhatsapp.presentacion() + "\", "
                + "para que sepa que le contesta una asistente virtual y no una persona. Después contesta lo que "
                + "preguntó, sin repetir la presentación en los mensajes siguientes. Si necesitas usar ##HUMANO##, "
                + "igual haz la presentación en una línea. Cuando hables de ti, preséntate siempre como en esa "
                + "presentación, y no uses otra forma de presentarte.\n";
    }

    /** Interruptor de la fase 2 (el mismo que usa el dominio whatsapp): con él apagado el bot ni menciona los pedidos. */
    @Value("${whatsapp.bot.pedidos-habilitado:false}")
    private boolean pedidosHabilitados;

    /** Ahorro de tokens: si es true, lo que no cambia del prompt va primero para que la memoria automática de la IA lo aproveche. */
    @Value("${whatsapp.bot.ahorro.prompt-estable:false}")
    private boolean promptEstable;

    /**
     * Ahorro de tokens: cuántos turnos del historial se le mandan al modelo (0 = apagado: los {@code MAX_HISTORIAL} de siempre). La categoría
     * del catálogo y los artículos que coinciden se siguen sacando de todo el hilo reciente, así que acortar no hace olvidar de qué se habla.
     */
    @Value("${whatsapp.bot.ahorro.historial-max:0}")
    private int historialMax;

    /** Dirección de la tienda en línea de ESTE ambiente (en QA no se mandan las ligas de producción). */
    private final String baseTienda;

    public ChatbotWhatsappService(IVarianteRepository varianteRepository,
                                  IPalabraClaveRepository palabraClaveRepository,
                                  @org.springframework.beans.factory.annotation.Value("${app.tienda-base-url:}") String baseTienda) {
        super(varianteRepository, palabraClaveRepository);
        String limpia = baseTienda == null ? "" : baseTienda.trim().replaceAll("/+$", "");
        this.baseTienda = limpia.startsWith("http") ? limpia : "https://shop.novedades-jade.com.mx";
    }

    private String conTienda(String texto) {
        return texto.replace("{{TIENDA}}", baseTienda);
    }

    /**
     * Igual que la regla común de cantidades, pero en WhatsApp el cliente SÍ puede conocer el código de barras del artículo que se le muestra
     * (decisión del dueño, 2026-11-29): lo usa para pedirlo. Las cantidades siguen sin decirse.
     */
    static final String SIN_DATOS_INTERNOS_WHATSAPP = """
            CANTIDADES Y CÓDIGOS:
            - Nunca digas cuántas piezas hay de un producto: solo si hay disponible o si está agotado.
              Si preguntan cuántas hay o si alcanza para varias, di que sí hay disponible y que una
              persona del negocio le confirma la cantidad.
            - El código de barras SÍ se lo puedes decir al cliente cuando le muestras un artículo, pero solo el que aparece en el catálogo
              ([cód. barras: …]) para ESE artículo; nunca lo inventes ni lo deduzcas.

            """;

    /** Textos de {@code ChatbotBase} (sección «MANEJO DE MENSAJES NO COMPRENSIBLES») que WhatsApp cambia; si la base los edita, hay que revisarlos aquí. */
    static final String EJEMPLO_RISA_FAREWELL = "\"jajajaja\", ";
    static final String FRASE_CONTACTO_REDES = "Menciona que puede contactarnos por Facebook o WhatsApp.";
    static final String FRASE_CONTACTO_WHATSAPP = "Dile que con gusto le ayudas con lo de la tienda cuando quiera.";

    @Override
    protected String promptBase() {
        String base = super.promptBase().replace(SIN_DATOS_INTERNOS, SIN_DATOS_INTERNOS_WHATSAPP);
        // Solo en WhatsApp: una risa no es basura (la base la conserva para los demás bots) y aquí no tiene sentido «contáctanos por WhatsApp».
        for (String texto : new String[] {EJEMPLO_RISA_FAREWELL, FRASE_CONTACTO_REDES}) {
            if (!base.contains(texto)) {
                log.warn("ChatbotWhatsappService: la base cambió y ya no trae «{}»; revisar el FAREWELL de WhatsApp", texto.trim());
            }
        }
        base = base.replace(EJEMPLO_RISA_FAREWELL, "").replace(FRASE_CONTACTO_REDES, FRASE_CONTACTO_WHATSAPP);
        if (!base.contains(ANCLA_CATALOGO)) {
            // Si alguien cambia el texto de la base, las reglas de WhatsApp no se pueden perder en silencio.
            log.warn("ChatbotWhatsappService: no se encontró el ancla del catálogo en promptBase(); "
                    + "las reglas de WhatsApp se agregan al final");
            return base + conTienda(REGLAS_WHATSAPP);
        }
        return base.replace(ANCLA_CATALOGO, conTienda(REGLAS_WHATSAPP) + ANCLA_CATALOGO);
    }

    /**
     * R27 (2026-11-29): el bot SÍ manda fotos. Lo hace el sistema, no el modelo: el modelo solo escribe {@code ##FOTO{"ref":N}##} con el
     * artículo y el sistema valida que exista y se ofrezca, y manda la imagen con su nombre, precio y código de barras de la base. Por eso la
     * «ref» y el código de barras viajan siempre en el catálogo de este canal. (El chat en vivo sigue sin fotos: ver CLAUDE.md del back.)
     */
    @Override
    protected String seccionMostrarProductos() {
        return conTienda("""
                CÓMO HABLAR DE PRODUCTOS EN WHATSAPP:
                - EN TEXTO: cuando le hables de un artículo, dilo con nombre, presentación, precio y su código de barras (el catálogo lo trae como
                  [cód. barras: …]; solo si aparece ahí, nunca lo inventes). Si hay varios que le sirven, menciónale varios, no solo uno.
                - FOTOS: si el cliente quiere ver un artículo ("mándame una foto", "quiero verlo", "¿cómo es?"), tu texto es SOLO una línea corta
                  ("¡Claro! Te la mando 📸") y AL FINAL, en una sola línea, la marca ##FOTO{"ref":123}## con el [ref N] de ESE artículo
                  (una marca por artículo, máximo 3). En ese mensaje NO escribas nombre, precio ni código ni describas la foto: el sistema los
                  manda con la foto. Nunca prometas una foto sin escribir la marca.
                - Si no sabes de cuál artículo quiere la foto, pregúntale cuál (su nombre o código de barras; NO adivines). NUNCA digas que una persona se la manda ni
                  termines con ##HUMANO## por pedir una foto. Si el cliente dice que NO la ve o no le llegó, NUNCA digas «aquí tienes la foto»
                  (tú no mandas fotos: las manda el sistema): discúlpate, dile que se la vas a pasar a una persona del negocio y termina con ##HUMANO##.
                - CUÁNTOS MOSTRAR: como máximo 10 artículos en una misma respuesta (si escribes más, el sistema recorta la lista). Ese 10 es por
                  respuesta, no el límite del pedido. Si pidió un tipo concreto («carros», «muñecas») muestra solo de ese tipo; si pidió algo
                  general («juguetes») mezcla de varios tipos. Si hay más, dile que tienes más y pregúntale qué tipo busca. Si más abajo aparece
                  «VER ARTÍCULOS», la lista la arma el sistema: sigue esa regla.
                - Ejemplos:
                  * "tienes shorts?" → "¡Sí! Tenemos el Jeans Short Especial (short chico) a $250 MXN y el
                    Surprise SU8183 (short mezclilla) a $280 MXN 😊 ¿Te mando la foto de alguno?"
                  * "me mandas foto del jeans short?" → "¡Claro! Te la mando 📸 ##FOTO{"ref":123}##"

                """);
    }

    /**
     * Contesta un mensaje de WhatsApp. El historial es el hilo ya guardado (incluye lo que contestó una
     * persona), no lo que traiga el cliente: así el bot no se pisa con ella.
     */
    public Mono<String> responder(String mensaje, List<Turno> historial, boolean esPrimeraVez) {
        return responder(mensaje, historial, esPrimeraVez, null, true);
    }

    /**
     * {@code horarioDeAtencion}: texto del horario del negocio («10:00 a.m. a 6:00 p.m.»), o null si el negocio no
     * tiene uno. Es lo único que el bot puede decir cuando preguntan por el horario (regla R12).
     */
    public Mono<String> responder(String mensaje, List<Turno> historial, boolean esPrimeraVez,
                                  String horarioDeAtencion, boolean hayPersonaAhora) {
        return responder(mensaje, historial, esPrimeraVez, horarioDeAtencion, hayPersonaAhora, null);
    }

    /**
     * {@code contextoDePedido}: datos de la conversación para tomar un pedido (número del cliente, lo que ya dio), o
     * null si el bot no toma pedidos (fase 2, regla R16): entonces el modelo no recibe ninguna regla de pedidos.
     */
    public Mono<String> responder(String mensaje, List<Turno> historial, boolean esPrimeraVez,
                                  String horarioDeAtencion, boolean hayPersonaAhora, String contextoDePedido) {
        return responder(mensaje, historial, esPrimeraVez, horarioDeAtencion, hayPersonaAhora, contextoDePedido,
                InformacionDelNegocio.vacia());
    }

    /** Sin aviso de campaña (los llamadores que no la conocen). */
    public Mono<String> responder(String mensaje, List<Turno> historial, boolean esPrimeraVez,
                                  String horarioDeAtencion, boolean hayPersonaAhora, String contextoDePedido,
                                  InformacionDelNegocio negocio) {
        return responder(mensaje, historial, esPrimeraVez, horarioDeAtencion, hayPersonaAhora, contextoDePedido, null, negocio);
    }

    /** Las categorías reales del catálogo que se ofrece hoy: es lo único que la IA puede poner en «categoria» de la marca ##LISTAR##. */
    private List<String> categoriasParaLaIa() {
        try {
            return varianteRepository.findCategoriasDisponiblesPublico().stream()
                    .filter(c -> c != null && !c.isBlank()).map(String::toUpperCase).distinct().toList();
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudieron leer las categorías para la IA ({})", e.toString());
            return List.of();
        }
    }

    /**
     * Quien arma la lista de artículos es el SISTEMA, no la IA: la IA solo traduce lo que pidió el cliente a una categoría real y una palabra.
     * (Cuando la IA escribía la lista de memoria mezclaba el nombre de un artículo con el código y el precio de otro.)
     */
    /** F8 (2026-12-10): si le preguntan si es una persona o un robot, dice que es la asistente virtual (nunca se hace pasar por persona). */
    static final String REGLA_DE_IDENTIDAD = """
            IDENTIDAD: si el cliente pregunta si eres una persona, un robot, una IA o si es alguien real quien le contesta, responde con
            sinceridad y amabilidad que eres Jade, la asistente virtual de Novedades Jade (no una persona), y que si prefiere puede pedir
            hablar con una persona del equipo. Nunca digas que eres humana. No des más detalles técnicos de cómo funcionas.
            """;

    static String reglaParaVer(List<String> categorias) {
        return """
            VER ARTÍCULOS (el sistema arma la lista, NO tú):
            - Cuando el cliente quiera VER, buscar o saber qué hay de un tipo de artículo («algo para niños», «carritos», «bolsas rojas», «qué juguetes
              tienes», «muéstrame carteras») y todavía NO haya dicho un artículo en concreto, NO escribas tú la lista ni inventes nombres, precios o
              códigos. Escribe una frase corta y amable SIN artículos y al final la marca ##LISTAR{"categoria":"X","palabra":"Y"}##.
            - SIEMPRE usa la marca, aunque el catálogo de abajo ya traiga artículos de ese tipo y aunque sea una sola palabra («carritos», «bolsas»):
              NUNCA los escribas tú en tu respuesta, ni uno solo. Ejemplo: cliente «carritos» → «¡Claro, te muestro los carritos que tenemos! 😊
              ##LISTAR{"categoria":"JUGUETES","palabra":"carritos"}##».
            - Si PREGUNTA si hay un tipo de artículo («¿tienes bolsas?», «¿tendrás carteras?», «hola, ¿manejan juguetes?»), NO le preguntes si quiere
              verlos ni le contestes solo «sí tenemos»: contéstale en una frase y usa la marca de una vez para que vea la lista (hasta 5 y «ver más»).
              Solo si el catálogo de abajo no tiene nada de ese tipo, dile con amabilidad que no lo tienes y ofrécele otras opciones.
            - El sistema busca en el catálogo real y le manda la lista con sus datos correctos. Es una marca interna: nunca se la muestres al cliente.
            - «categoria» tiene que ser EXACTAMENTE una de estas (la que mejor corresponda a lo que pide; por ejemplo «algo para niños» → JUGUETES): %s.
              Si ninguna corresponde, pon null.
            - «palabra» es lo que busca dentro de esa categoría, en el nombre o la descripción («carritos», «rojo»). Si pide la categoría completa,
              pon null. Una sola palabra o frase corta, sin precios ni códigos.
            - Si el cliente describe una NECESIDAD en vez de un artículo («algo que guarde el agua caliente», «para cargar mis cosas y colgarlo al
              hombro», «algo que haga ruido para mi bebé»), piensa qué tipo de artículo sirve y agrega «palabras»: de 2 a 6 nombres de artículos
              que lo resuelven, de uno a tres palabras cada uno, SIN adjetivos de la necesidad. Ejemplos:
              «algo que guarde el agua caliente» → ##LISTAR{"categoria":null,"palabra":"termo","palabras":["botella","vaso térmico","jarra"]}##;
              «algo para cargar mis cosas y colgarlo al hombro» → ##LISTAR{"categoria":"BOLSA","palabra":"bolsa","palabras":["cross body","morral","mochila"]}##;
              «algo que haga ruido para mi bebé» → ##LISTAR{"categoria":"JUGUETES","palabra":"sonaja","palabras":["musical","sonido","luces"]}##.
              El sistema busca cualquiera de ellas en el catálogo real; tú NO escribas artículos ni precios.
            - Si el cliente ya dijo el artículo concreto (su nombre completo o su código de barras), NO uses esta marca: sigue las reglas de artículo.
            """.formatted(categorias == null || categorias.isEmpty() ? "(ninguna disponible)" : String.join(", ", categorias));
    }

    /**
     * {@code negocio}: dirección, mapa y redes que el negocio tiene capturados (regla R22). Sin ellos el bot manda a la
     * tienda en línea a ver la ubicación; con ellos los da tal cual y NUNCA dice que no hay ubicación.
     */
    public Mono<String> responder(String mensaje, List<Turno> historial, boolean esPrimeraVez,
                                  String horarioDeAtencion, boolean hayPersonaAhora, String contextoDePedido,
                                  String contextoDeCampana, InformacionDelNegocio negocio) {
        List<Turno> hilo = historial == null ? List.of() : recientes(historial);
        String categoria = detectarCategoriaEnConversacion(mensaje, textosDelCliente(hilo));
        boolean tomaPedidos = contextoDePedido != null && pedidosHabilitados;

        List<Map<String, String>> mensajes = new ArrayList<>();
        // R27: el catálogo lleva el código de barras y la «ref» de cada artículo SIEMPRE (no solo con pedidos): el cliente lo pide por su
        // código o su nombre y para mandarle la foto el sistema necesita saber cuál artículo es.
        String catalogo = obtenerContextoVariantes(categoria, true);
        // El catálogo general es solo una página: lo que el cliente nombró se suma para que el artículo SÍ aparezca con su «ref».
        List<String> dicho = new ArrayList<>(textosDelCliente(hilo));
        dicho.add(mensaje);
        catalogo += coincidenciasConLoPedido(dicho, true);
        // Medición (O1 del ahorro de tokens): solo cifras de cuánto pesa cada sección; no cambia nada de lo que se manda.
        Map<String, Integer> tamanos = new java.util.LinkedHashMap<>();
        String baseDelPrompt = promptBase();
        tamanos.put("reglas", baseDelPrompt.length());
        tamanos.put("catalogo", catalogo.length());
        String seccionDeHorario = seccionHorario(horarioDeAtencion, hayPersonaAhora);
        tamanos.put("horario", seccionDeHorario.length());
        String seccionDeNegocio = seccionDatosDelNegocio(negocio, horarioDeAtencion, baseTienda);
        tamanos.put("negocio", seccionDeNegocio.length());
        String reglasFijasDePedido = tomaPedidos ? conTienda(REGLAS_PEDIDO) : null;
        String contextoDelPedido = tomaPedidos ? conTienda(contextoDePedido) : null;
        if (tomaPedidos) {
            tamanos.put("pedido", reglasFijasDePedido.length() + contextoDelPedido.length());
        }
        String reglaDeVer = tomaPedidos ? reglaParaVer(categoriasParaLaIa()) + REGLA_DE_IDENTIDAD : null;
        if (tomaPedidos) {
            tamanos.put("ver", reglaDeVer.length());
        }
        String seccionDeCampana = contextoDeCampana != null && !contextoDeCampana.isBlank() ? conTienda(contextoDeCampana) : null;
        if (seccionDeCampana != null) {
            // R25: la campaña se menciona aunque el bot no tome pedidos; la liga de la tienda se reemplaza igual.
            tamanos.put("campana", seccionDeCampana.length());
        }
        if (esPrimeraVez) {
            tamanos.put("primerMensaje", primerMensaje().length());
        }
        if (promptEstable) {
            // O-prefijo (ahorro de tokens): OpenAI/DeepSeek guardan en memoria el INICIO del prompt si se repite igual (≥ 1024 tokens). Lo que
            // no cambia entre clientes va primero (reglas, reglas de pedido, cómo ver, datos del negocio) y lo que cambia (catálogo según la
            // categoría, horario, estado del pedido, campaña, primer mensaje) va al final. Mismo texto; solo cambia el orden.
            mensajes.add(Map.of("role", "system", "content", baseDelPrompt.replace(ANCLA_CATALOGO, "")));
            if (tomaPedidos) {
                mensajes.add(Map.of("role", "system", "content", reglasFijasDePedido));
                mensajes.add(Map.of("role", "system", "content", reglaDeVer));
            }
            mensajes.add(Map.of("role", "system", "content", seccionDeNegocio));
            mensajes.add(Map.of("role", "system", "content", ANCLA_CATALOGO + catalogo));
            mensajes.add(Map.of("role", "system", "content", seccionDeHorario));
            if (tomaPedidos) {
                mensajes.add(Map.of("role", "system", "content", contextoDelPedido));
            }
        } else {
            mensajes.add(Map.of("role", "system", "content", baseDelPrompt + catalogo));
            mensajes.add(Map.of("role", "system", "content", seccionDeHorario));
            mensajes.add(Map.of("role", "system", "content", seccionDeNegocio));
            if (tomaPedidos) {
                mensajes.add(Map.of("role", "system", "content", reglasFijasDePedido + contextoDelPedido));
                mensajes.add(Map.of("role", "system", "content", reglaDeVer));
            }
        }
        if (seccionDeCampana != null) {
            mensajes.add(Map.of("role", "system", "content", seccionDeCampana));
        }
        if (esPrimeraVez) {
            mensajes.add(Map.of("role", "system", "content", primerMensaje()));
        }
        List<Map<String, String>> historialDelModelo = historialParaModelo(
                historialMax > 0 && hilo.size() > historialMax ? hilo.subList(hilo.size() - historialMax, hilo.size()) : hilo);
        tamanos.put("historial", historialDelModelo.stream().mapToInt(m -> m.get("content").length()).sum());
        mensajes.addAll(historialDelModelo);
        tamanos.put("mensajeDelCliente", mensaje.length());
        mensajes.add(Map.of("role", "user", "content", mensaje));
        registrarTamanoDelPrompt(tamanos, catalogo);

        log.info("WhatsApp: prompt armado (categoría={}, {} mensajes al modelo), llamando a la IA",
                categoria, mensajes.size());
        // Cuando el sistema está esperando una respuesta concreta (confirmar, elegir una opción, la cantidad) el modelo DECIDE, no conversa:
        // temperatura baja para que la misma frase dé siempre la misma marca. Y más margen de palabras para que una respuesta con varias
        // marcas ##ARTICULO## más texto no se corte a media marca (una marca rota se ignora en silencio).
        boolean decide = contextoDePedido != null && contextoDePedido.contains(MARCA_DEL_SISTEMA_ESPERANDO);
        return llamarOpenAIConversacion(mensajes, decide ? TEMPERATURA_DE_DECISION : TEMPERATURA_NORMAL, MAX_TOKENS_WHATSAPP);
    }

    /**
     * Solo medición (O1): cuánto pesa cada sección del prompt, en caracteres y ≈ tokens (caracteres / 3.5), y cuántos artículos lleva el catálogo.
     * Va al log y a la traza del simulador; NUNCA lleva texto del cliente, solo cifras.
     */
    private void registrarTamanoDelPrompt(Map<String, Integer> tamanos, String catalogo) {
        int articulos = 0;
        for (int i = catalogo.indexOf("[ref "); i >= 0; i = catalogo.indexOf("[ref ", i + 5)) {
            articulos++;
        }
        StringBuilder resumen = new StringBuilder();
        int total = 0;
        for (Map.Entry<String, Integer> e : tamanos.entrySet()) {
            total += e.getValue();
            resumen.append(e.getKey()).append('=').append(e.getValue()).append("c/~").append(Math.round(e.getValue() / 3.5)).append("t ");
        }
        resumen.append("articulosEnCatalogo=").append(articulos).append(" total=").append(total).append("c/~").append(Math.round(total / 3.5)).append('t');
        log.info("WhatsApp: tamaño del prompt: {}", resumen);
        TrazaDeTurno.marcar("PROMPT:" + resumen);
    }

    /** Encabezado que {@code PedidoPorWhatsappService.loQueEsperaElSistema} pone en el contexto cuando hay algo esperando. */
    static final String MARCA_DEL_SISTEMA_ESPERANDO = "LO QUE EL SISTEMA ESTÁ ESPERANDO AHORA";
    static final double TEMPERATURA_DE_DECISION = 0.1;
    static final int MAX_TOKENS_WHATSAPP = 800;

    /**
     * Sección «DATOS DEL NEGOCIO» (regla R22): lo que el negocio capturó en Sistema → Negocio y contactos, con sus valores
     * EXACTOS. Un dato que no existe no se menciona. Sin dirección ni coordenadas el bot no afirma ni niega un local: manda
     * a {@code {{TIENDA}}/login}, donde la aplicación muestra la ubicación. Nunca se manda liga de mapa.
     */
    static String seccionDatosDelNegocio(InformacionDelNegocio negocio, String horarioDeAtencion, String baseTienda) {
        InformacionDelNegocio n = negocio == null ? InformacionDelNegocio.vacia() : negocio;
        StringBuilder sb = new StringBuilder("DATOS DEL NEGOCIO (esto es TODO lo que sabes del local y de sus redes; no inventes nada más):\n");
        String direccion = n.direccionLimpia();
        if (direccion != null) {
            sb.append("- Dirección del local: ").append(direccion).append('\n');
        }
        sb.append("- Dónde VER la ubicación: {{TIENDA}}/login (es la página de inicio de sesión de nuestra aplicación; ahí aparece la ubicación). No es un mapa que tú envíes\n");
        if (horarioDeAtencion != null && !horarioDeAtencion.isBlank()) {
            sb.append("- Horario de atención con una persona: ").append(horarioDeAtencion.trim())
                    .append(" (di SIEMPRE los días junto con las horas)\n");
        }
        agregarRed(sb, "WhatsApp", n.whatsappLimpio());
        agregarRed(sb, "Facebook", n.facebookLimpio());
        agregarRed(sb, "Instagram", n.instagramLimpio());
        agregarRed(sb, "TikTok", n.tiktokLimpio());

        if (n.tieneUbicacion()) {
            sb.append("""
                    REGLAS DE ESTOS DATOS:
                    - El negocio SÍ tiene un local al que se puede ir, aunque también vendemos en línea. Si preguntan dónde
                      está, dónde se ubican, dónde queda, cómo llegar, o dicen que quieren ir a ver o a comprar algo en
                      persona: la PRIMERA vez dile SOLO dónde es (la dirección de arriba) y, si hay horario, dilo (con los
                      días). NO mandes ninguna liga de mapa. Si vuelve a preguntar por lo mismo («pero dónde queda», «cómo
                      llego», «mándame la ubicación», «no entiendo», «dame la ubicación exacta»), NO repitas la dirección:
                      mándalo a la aplicación, donde aparece la ubicación: {{TIENDA}}/login. NUNCA digas que no tenemos
                      ubicación ni que solo vendemos en línea.
                    - Con la liga de la aplicación NUNCA digas «te paso el mapa», «aquí está el mapa» ni «te mando la
                      ubicación»: tú no envías ningún mapa. Di: «Puedes ver la ubicación en nuestra aplicación: {{TIENDA}}/login».
                    - Nunca contestes dos veces lo mismo con las mismas palabras ni cierres con frases de relleno como
                      «si tienes más preguntas, no dudes en preguntar»: si ya lo dijiste, da el paso siguiente.
                    - Eso es la UBICACIÓN: NO listes las zonas de entrega al contestarla.
                    - No agregues indicaciones, referencias ni datos del local que no estén escritos arriba.
                    - Ejemplos:
                      * «Disculpa, ¿dónde te ubicas?» → da la dirección y el horario, sin hablar de entregas ni mandar mapa.
                      * «¿Me mandas la ubicación?» → «Puedes verla en nuestra aplicación: {{TIENDA}}/login».
                      * «¿Entregan en Tejupilco?» → eso es entrega: contesta con las zonas de POLÍTICAS DE LA TIENDA.
                    """);
        } else {
            sb.append("""
                    UBICACIÓN: el negocio no tiene capturada una dirección ni un punto en el mapa. Si preguntan dónde está el
                    local o cómo llegar: NO inventes ninguna dirección, NO listes las zonas de entrega como si fueran la
                    ubicación. Dile que pueden ver la ubicación en la aplicación: {{TIENDA}}/login, y que la dirección exacta se la
                    confirma una persona del negocio. Si POLÍTICAS DE LA TIENDA dice que también se puede recoger en el local,
                    sí hay local: dilo, y que la dirección se la confirma una persona.
                    """);
        }
        if (n.whatsappLimpio() != null || n.facebookLimpio() != null || n.instagramLimpio() != null
                || n.tiktokLimpio() != null) {
            sb.append("""
                    REDES: si piden nuestras redes o una en particular, da SOLO los links de arriba, tal cual. Si piden una red
                    que no aparece arriba, dile que por ahora no la tenemos y no inventes ningún link.
                    """);
        } else {
            sb.append("""
                    REDES: no hay ningún link de redes configurado. Si piden las redes, no inventes ni des ningún link: ofrece
                    que una persona del negocio se las pase.
                    """);
        }
        sb.append('\n');
        String base = baseTienda == null ? "" : baseTienda;
        return sb.toString().replace("{{TIENDA}}", base);
    }

    private static void agregarRed(StringBuilder sb, String nombre, String url) {
        if (url != null) {
            sb.append("- ").append(nombre).append(": ").append(url).append('\n');
        }
    }

    static String seccionHorario(String horarioDeAtencion, boolean hayPersonaAhora) {
        if (horarioDeAtencion == null || horarioDeAtencion.isBlank()) {
            return "HORARIO: el negocio no tiene un horario configurado. Si preguntan por el horario, no des ni "
                    + "inventes ninguno: dile con amabilidad que una persona del negocio se lo confirma.";
        }
        String base = "HORARIO DE ATENCIÓN CON UNA PERSONA: de " + horarioDeAtencion + ". Si preguntan por el horario, "
                + "dilo así, SIEMPRE con los días tal como vienen en ese texto (nunca solo las horas). Tú contestas a cualquier "
                + "hora. No inventes otro horario ni otros días.";
        if (hayPersonaAhora) {
            return base;
        }
        return base + " AHORA MISMO NO HAY NINGUNA PERSONA DISPONIBLE (estamos fuera de ese horario). Por eso: NUNCA "
                + "digas que \"en un momento lo atienden\". Cada vez que el cliente pida una persona, o preguntes algo que no sabes "
                + "(no lo inventes), escribe ##HUMANO## al final, AUNQUE YA SE LO HAYAS DICHO ANTES: el sistema le contesta por ti, le "
                + "avisa al equipo por correo y deja la conversación marcada para que una persona la vea y le responda. NUNCA "
                + "contestes tú que «no hay nadie», que no lo puedes pasar o que tiene que esperar: eso lo dice el sistema con las "
                + "palabras correctas (que ya se avisó al equipo y le responderán). No repitas el horario si ya se lo dijiste.\n";
    }

    /**
     * Solo se ofrecen artículos con imagen (decisión del dueño, 2026-11-27): igual que la tienda en línea, un artículo
     * sin foto no se muestra. El filtro vive aquí, solo en WhatsApp: los demás bots no cambian.
     */
    @Override
    protected List<Variantes> filtrarCatalogoDelCanal(List<Variantes> variantes) {
        if (variantes == null || variantes.isEmpty()) {
            return variantes;
        }
        if (varianteImagenRepository == null) {
            // Fase E: si no se puede comprobar que tienen foto, no se ofrece nada (antes se mandaba el catálogo sin filtrar).
            return List.of();
        }
        List<Integer> ids = variantes.stream().map(Variantes::getId).toList();
        java.util.Set<Integer> conImagen = new java.util.HashSet<>(varianteImagenRepository.idsConImagen(ids));
        return variantes.stream().filter(v -> conImagen.contains(v.getId())).toList();
    }

    /** Solo con la fase 2 encendida: la «ref» deja que el modelo diga cuál artículo sin inventar un id (regla R16). */
    @Override
    protected String referenciaDeArticulo(Variantes v) {
        return " [ref " + v.getId() + "]";
    }

    private static List<Turno> recientes(List<Turno> historial) {
        return historial.size() > MAX_HISTORIAL
                ? historial.subList(historial.size() - MAX_HISTORIAL, historial.size())
                : historial;
    }

    private static List<Map<String, String>> historialParaModelo(List<Turno> hilo) {
        List<Map<String, String>> resultado = new ArrayList<>();
        for (Turno t : hilo) {
            if (t.texto() == null || t.texto().isBlank()) {
                continue;
            }
            switch (t.rol()) {
                case CLIENTE -> resultado.add(Map.of("role", "user", "content", t.texto()));
                // Se marca para que el modelo sepa que eso lo contestó una persona y no lo repita ni lo contradiga.
                case PERSONA -> resultado.add(Map.of("role", "assistant", "content", "(persona del negocio) " + t.texto()));
                case BOT -> resultado.add(Map.of("role", "assistant", "content", t.texto()));
            }
        }
        return resultado;
    }

    private static List<String> textosDelCliente(List<Turno> hilo) {
        return hilo.stream()
                .filter(t -> t.rol() == Turno.Rol.CLIENTE)
                .map(Turno::texto)
                .filter(t -> t != null && !t.isBlank())
                .toList();
    }
}
