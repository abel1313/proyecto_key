package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Lo que el SISTEMA le dice al cliente sobre su pedido (regla R16). Es texto fijo, no del modelo: el resumen, los
 * precios y la confirmación nunca dependen de lo que la IA escriba. Evita las frases que el filtro de «algo interno»
 * detiene ({@code PoliticaDeRespuesta}): nada de «administrador», «escalar», etc.
 */
public final class TextosDePedido {

    static final String PRIVACIDAD = "https://shop.novedades-jade.com.mx/privacidad";

    private TextosDePedido() {
    }

    /** Igual que {@link #faltan(List)} pero dice POR QUÉ falla cada dato que el cliente sí dio (correo sin @, piezas fuera de rango…). */
    public static String faltan(List<Falta> faltas, SolicitudDePedido s) {
        if (s == null || faltas.contains(Falta.TELEFONO) || faltas.contains(Falta.LINEAS)) {
            return faltan(faltas);
        }
        String lista = faltas.stream().map(f -> motivo(f, s)).collect(Collectors.joining(", "));
        return "Para cerrar tu pedido me falta: " + lista + " 😊";
    }

    private static String motivo(Falta f, SolicitudDePedido s) {
        switch (f) {
            case CORREO:
                return s.correo() == null || s.correo().isBlank() ? f.texto()
                        : "un correo completo (el que escribiste no parece válido: debe llevar @ y un dominio, como nombre@correo.com)";
            case CANTIDAD:
                return "cuántas piezas quieres (de 1 a " + ValidadorDeSolicitud.MAX_CANTIDAD + ")";
            default:
                return f.texto();
        }
    }

    public static String faltan(List<Falta> faltas) {
        if (faltas.contains(Falta.TELEFONO)) {
            return "Para cerrar tu pedido necesito un teléfono de contacto (10 dígitos): sin él no lo puedo registrar, "
                    + "porque una persona del negocio necesita llamarte o escribirte para acordar la entrega 💖 "
                    + "¿Me lo compartes? Si quieres usamos este mismo número de WhatsApp.";
        }
        if (faltas.contains(Falta.LINEAS)) {
            return "Para que quepa bien tu pedido, hazlo con máximo " + ValidadorDeSolicitud.MAX_LINEAS
                    + " artículos distintos; el resto lo apartamos en otro pedido 😊 ¿Con cuáles empezamos?";
        }
        String lista = faltas.stream().map(Falta::texto).collect(Collectors.joining(", "));
        return "Para cerrar tu pedido me falta: " + lista + " 😊";
    }

    /** R24: lo que va en la venta en curso después de confirmar un artículo. {@code resumen} = «2 × Bolsa roja ($250), 1 × …». */
    public static String articuloAgregado(String nombre, int cantidad, String resumen) {
        return "Listo, agregué " + cantidad + " × " + nombre + " 💖\nLlevas: " + resumen
                + ".\n¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊";
    }

    /** Cambió las piezas de lo que ya llevaba: se dice el nuevo total y se sigue como después de agregar. */
    public static String cantidadCambiada(String nombre, int piezas, String resumen) {
        return "Listo, cambié *" + nombre + "* a " + piezas + (piezas == 1 ? " pieza" : " piezas") + " 💖\nLlevas: " + resumen
                + ".\n¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊";
    }

    /** Pidió el mismo total que ya lleva. */
    public static String yaLlevasEsasPiezas(String nombre, int piezas) {
        return "Ya llevas " + piezas + " × *" + nombre + "* 😊 ¿Quieres cambiarlo a otra cantidad o agregar algo más?";
    }

    /** Pidió «0» piezas: no se quita en silencio; se le dice cómo quitarlo. */
    public static String cambioASinPiezas(String nombre) {
        return "Si ya no quieres *" + nombre + "*, dime «quita " + nombre + "» y la saco de tu pedido 😊";
    }

    /** Hay varios artículos en el carrito y no dijo de cuál. */
    public static String deCualCambiarLasPiezas(java.util.List<String> renglones, int piezas) {
        return "¿De cuál de tus artículos quieres dejar " + piezas + (piezas == 1 ? " pieza" : " piezas") + "? Dime su nombre 😊\n" + String.join("\n", renglones);
    }

    /** Renglón con precio de campaña (ya cumplió la meta): precio de venta tachado y el de campaña. */
    public static String renglonDeArticulo(int cantidad, String nombre, double precioVenta, double precioCampana, String codigoBarras) {
        return bloqueDeArticulo(cantidad, nombre, precioVenta, precioCampana, codigoBarras);
    }

    /** Un renglón del carrito: cantidad, nombre, precio y código de barras (siempre que exista). */
    public static String renglonDeArticulo(int cantidad, String nombre, double precio, String codigoBarras) {
        return bloqueDeArticulo(cantidad, nombre, precio, null, codigoBarras);
    }

    /**
     * UNA sola forma de enseñar un artículo (carrito, resumen y mensaje final), cada dato en su línea:
     * <pre>
     * • 1 × *Termo*
     *   Precio: ~$280~ → *$270* c/u
     *   Código de barras: 0928202649533
     * </pre>
     * El precio tachado y el que se paga van con una flecha, para que no parezcan dos precios. Con más de una pieza se agrega el subtotal.
     * («Precio:» va antes del código a propósito: {@code LecturaDeCompra} saca el nombre de lo que se mostró leyendo hacia arriba.)
     */
    public static String bloqueDeArticulo(int cantidad, String nombre, double precioBase, Double precioFinal, String codigoBarras) {
        boolean rebaja = precioFinal != null && precioFinal < precioBase - 0.005;
        double cobra = rebaja ? precioFinal : precioBase;
        StringBuilder sb = new StringBuilder("• ").append(cantidad).append(" × *").append(producto(corto(nombre, 80))).append("*\n  Precio: ")
                .append(rebaja ? "~" + dinero(precioBase) + "~ → *" + dinero(precioFinal) + "*" : dinero(precioBase)).append(" c/u");
        if (cantidad > 1) {
            sb.append(" · Subtotal: ").append(dinero(cobra * cantidad));
        }
        if (codigoBarras != null && !codigoBarras.isBlank()) {
            sb.append("\n  Código de barras: ").append(codigoBarras);
        }
        return sb.toString();
    }

    /** Cuando alguna línea lleva precio por cantidad: le dice por qué (y que si también hay campaña se cobra el más bajo). */
    public static final String AVISO_PRECIO_POR_CANTIDAD = "🛍️ Llevas *precio por cantidad* en lo que ves tachado: al juntar varias piezas del mismo grupo "
            + "cada una te sale más barata. Si un artículo tuviera también precio de campaña, se te cobra el más bajo.";

    /** «Es todo»: lo que lleva, para que confirme que está bien antes de pedirle sus datos. */
    public static String carrito(java.util.List<String> renglones, double total) {
        return carrito(renglones, total, null);
    }

    /** {@code avisoDeCampana}: si aún no cumple la meta, cuánto le saldría el total con precio de campaña (null = nada que avisar). */
    public static String carrito(java.util.List<String> renglones, double total, String avisoDeCampana) {
        if (renglones.isEmpty()) {
            return "Todavía no llevas ningún artículo 😊 Dime cuál te gusta y lo agrego.";
        }
        return "Estos son los productos que elegiste 💖\n" + String.join("\n", renglones) + "\n*Total: " + dinero(total)
                + "*" + (avisoDeCampana == null || avisoDeCampana.isBlank() ? "" : "\n" + avisoDeCampana)
                + "\n\n" + preguntaEsTodo();
    }

    /**
     * Aviso cuando algo del carrito se agotó (o quedan menos piezas): se quitó o se ajustó solo. {@code ajustados} viene como
     * «nombre|piezas que quedan».
     */
    public static String carritoSinStock(java.util.List<String> quitados, java.util.List<String> ajustados) {
        StringBuilder sb = new StringBuilder("Ojo 😕 revisé tu carrito y hubo cambios en el inventario:");
        for (String q : quitados) {
            sb.append("\n• *").append(corto(q, 80)).append("* ya no está disponible, lo quité de tu carrito.");
        }
        for (String a : ajustados) {
            int i = a.lastIndexOf('|');
            String n = i < 0 ? a : a.substring(0, i);
            String k = i < 0 ? "" : a.substring(i + 1);
            sb.append("\n• De *").append(corto(n, 80)).append("* solo quedan ").append(k).append(", lo ajusté a ").append(k).append(" en tu carrito.");
        }
        return sb.toString();
    }

    public static String articuloQuitado(String nombre, String codigoBarras, String resumen) {
        String quien = producto(corto(nombre, 80)) + (codigoBarras == null || codigoBarras.isBlank() ? "" : " (código de barras: " + codigoBarras + ")");
        return resumen == null || resumen.isBlank()
                ? "Listo, quité " + quien + " de tu pedido 💖 Tu pedido quedó vacío: dime qué artículo quieres."
                : "Listo, quité " + quien + " de tu pedido 💖\nAhora llevas: " + resumen + ".\n¿Quieres algo más? Si ya es todo, dime «es todo».";
    }

    public static String noEstabaEnElPedido(String resumen) {
        return "Ese artículo no está en tu pedido 😊" + (resumen == null || resumen.isBlank() ? "" : " Llevas: " + resumen + ".");
    }

    /** Encontró el artículo por su código y falta saber cuántas piezas. */
    /** UNA sola forma de mostrar un precio en todo el bot: con campaña ya cumplida «~$300~ *$250*»; si no, solo «$300». */
    public static String precioMostrado(double venta, Double campana) {
        return campana != null && campana < venta - 0.005 ? "~" + dinero(venta) + "~ *" + dinero(campana) + "*" : dinero(venta);
    }

    public static String cuantasPiezas(String nombre, double precio, String codigoBarras) {
        return cuantasPiezas(nombre, dinero(precio), codigoBarras);
    }

    /** {@code precioTexto}: el precio ya armado con {@link #precioMostrado}. */
    public static String cuantasPiezas(String nombre, String precioTexto, String codigoBarras) {
        return "Encontré: *" + producto(corto(nombre, 80)) + "* — " + precioTexto
                + (codigoBarras == null || codigoBarras.isBlank() ? "" : " — código de barras: " + codigoBarras)
                + " 💖\n¿Cuántas piezas quieres?";
    }

    /**
     * R34: el código de barras (o el nombre) corresponde a varias opciones a la venta (tallas o colores): el sistema las enumera y pregunta
     * cuál. {@code renglones} = «nombre — $precio» de cada opción, en el orden en que el cliente las va a elegir.
     */
    /** Fase E: varios artículos parecidos a lo que escribió (por nombre, no por código): el sistema las enumera y pregunta cuál. */
    public static String cualOpcionPorNombre(java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("Encontré ").append(renglones.size()).append(" opciones parecidas 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("¿Cuál te gusta? Dime el número 😊").toString();
    }

    /** Lista que arma el SISTEMA cuando el cliente quiere ver artículos de un tipo; cada renglón ya trae nombre, precio y código reales. */
    public static String listaParaVer(java.util.List<String> renglones, boolean hayMas, boolean sinLoExacto) {
        StringBuilder sb = new StringBuilder(sinLoExacto ? "No encontré justo eso 😅 pero esto sí lo tengo 💖\n" : "Esto tengo para ti 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        sb.append("Dime el número del que te guste 😊");
        if (hayMas) {
            sb.append(" O escribe «ver más» para ver otros.");
        }
        return sb.toString();
    }

    /**
     * O6c (2026-12-08): pidió ver «palabra» dentro de una categoría y no hay ningún artículo que coincida. No se rellena con otros de la
     * categoría: se le dice que no hay y se le ofrece verlos todos («ver más»), buscar otra cosa o una persona (sin pausar el bot).
     */
    public static String sinEsoEnLaCategoria(String palabra, String categoria) {
        String cat = categoria == null ? "artículos" : categoria.toLowerCase(java.util.Locale.ROOT);
        return "No encontré «" + palabra + "» entre los " + cat + " que tengo disponibles 😅\n"
                + "Si quieres, escribe «ver más» y te enseño todos los " + cat + " que sí tengo, dime otra cosa que busques, "
                + "o escribe «quiero hablar con una persona» y te atiende alguien del equipo 💖";
    }

    /**
     * O6c (2026-12-08): el cliente pidió lo mismo otra vez y la respuesta iba a salir idéntica a la anterior. No se repite tal cual: se le
     * dice que es lo mismo de arriba y se le ofrece una persona (sin pausar el bot; lo pausa solo si escribe «quiero hablar con una persona»).
     * {@code ofreceVerMas}: la respuesta repetida ofrecía «ver más» (sigue valiendo).
     */
    public static String respuestaRepetida(boolean ofreceVerMas) {
        return "Es lo mismo que te mandé arriba: por ahora no tengo otra cosa con ese nombre 😅\n"
                + (ofreceVerMas ? "Puedes escribir «ver más» para ver otros, " : "Puedes ")
                + "elegir uno de arriba con su número, decirme con otras palabras lo que buscas (color, tamaño, para qué edad…) "
                + "o escribir «quiero hablar con una persona» y te atiende alguien del equipo 💖";
    }

    public static String nadaParaVer() {
        return "De momento no encontré eso entre lo que tengo disponible 😅 ¿Quieres que te muestre otra cosa? 💖";
    }

    /** «quiero 1» tras una lista numerada: ¿opción 1 o 1 pieza? Se pide una cosa a la vez para no adivinar. */
    public static String opcionOCantidad(int numero, int cuantasOpciones) {
        return "Para no equivocarme 💖 «" + numero + "» puede ser la opción " + numero + " o " + numero + (numero == 1 ? " pieza" : " piezas")
                + ". Primero dime cuál opción quieres (del 1 al " + cuantasOpciones + ", o el color o la talla) y luego cuántas piezas 😊";
    }

    /** El cliente no eligió ninguna opción (dijo «sí», «ese»…): se le repiten, sin adivinar cuál quería. */
    /** O6a: con una elección esperando, nombró otro artículo que no está en la tienda: no se inventa; se repiten las opciones de antes. */
    public static String noEncontreOtroArticulo(String loQueDijo, java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("No encontré «").append(loQueDijo).append("» en la tienda 😕\n")
                .append("Si quieres alguna de las opciones de antes, dime cuál:\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número 😊 o mándame el nombre o código de barras de otro artículo.").toString();
    }

    /** «¿de qué color es X?» con el color conocido: se dice y se pregunta qué hace con ella (carrito o por agregar). */
    public static String colorDelArticulo(String nombre, String color, int piezasEnElCarrito) {
        String base = "*" + producto(corto(nombre, 80)) + "* es de color " + color.trim().toLowerCase(java.util.Locale.ROOT) + " 😊";
        return base + (piezasEnElCarrito > 0 ? " Ya la llevas en tu carrito (" + piezasEnElCarrito + "): si ya no la quieres, dime «quita " + producto(corto(nombre, 80)) + "»."
                : " Escribe *sí* para agregarla o *no* si buscas otra.");
    }

    /** «¿de qué color es X?» sin color anotado: no se inventa; se ofrece la foto solo si la tiene. */
    public static String colorNoAnotado(String nombre, int piezasEnElCarrito, String codigoConFoto) {
        StringBuilder sb = new StringBuilder("No tengo anotado el color de *").append(producto(corto(nombre, 80))).append("*, así que no te lo puedo asegurar 😕\n");
        if (codigoConFoto != null && !codigoConFoto.isBlank()) {
            sb.append("📸 Si quieres verla, escríbeme «foto» (código de barras: ").append(codigoConFoto.trim()).append(").\n");
        }
        return sb.append(piezasEnElCarrito > 0 ? "Ya la llevas en tu carrito (" + piezasEnElCarrito + "): dime si la dejo o la quito."
                : "Escribe *sí* para agregarla o *no* si buscas otra.").toString();
    }

    /**
     * «algo de hombre»: se dice que no se entendió QUÉ busca y se le sugieren tipos de artículo que SÍ hay (vienen del catálogo, ya filtrados).
     * {@code quien}: hombre / mujer / niño / niña; {@code tiposQueHay}: nombres de categorías que existen hoy (puede venir vacío).
     */
    public static String noEntendiParaQuienBusca(String quien, java.util.List<String> tiposQueHay) {
        String sugerencia = tiposQueHay == null || tiposQueHay.isEmpty() ? ""
                : ", por ejemplo: " + String.join(", ", tiposQueHay.subList(0, Math.max(0, tiposQueHay.size() - 1)))
                + (tiposQueHay.size() > 1 ? " o " : "") + tiposQueHay.get(tiposQueHay.size() - 1);
        return "No entendí bien 😅 ¿Qué artículo buscas para " + (quien.equals("niño") ? "un niño" : quien.equals("niña") ? "una niña" : quien.equals("mujer") ? "mujer" : "hombre")
                + "? Dime qué tipo quieres ver" + sugerencia + ". O escribe otra cosa que quieras ver 💖";
    }

    /** La Guess (o la que esperaba su «sí») NO se agregó porque pidió otra cosa: se avisa antes de mostrar lo nuevo. */
    public static String noAgregueElAnterior(String nombre) {
        return "Va, *" + producto(corto(nombre, 80)) + "* no la agregué 😊";
    }

    /**
     * F14: respuesta fija a «gracias» / «jaja» (0 tokens). Con algo ya en su pedido se le pregunta si quiere algo más; sin pedido se le ofrece ayuda.
     * {@code agradecio}: true = dio las gracias; false = se rió.
     */
    public static String alAgradecerOReir(boolean agradecio, boolean tienePedidoEnCurso) {
        String inicio = agradecio ? "¡De nada! 😊" : "😄";
        return tienePedidoEnCurso
                ? inicio + " ¿Quieres agregar algo más a tu pedido? Si ya es todo, dime «es todo» 💖"
                : inicio + " ¿En qué te puedo ayudar? Dime el nombre o el código de barras del artículo que te interesa 💖";
    }

    /** F15: pidió datos o pedidos de otra persona: no se dan (privacidad) y se ofrece pasar con una persona del equipo. */
    public static String noDoyDatosDeOtraPersona() {
        return "Por privacidad no puedo dar datos, pedidos ni avances de otras personas 😊 Si necesitas algo de ese tema, escríbeme *persona* y te paso con alguien del equipo. "
                + "O dime qué artículo quieres ver y seguimos 💖";
    }

    /** F20 y R74: preguntó cuántas hay del artículo que espera sus piezas: se le dice que sí hay (nunca cuántas) y se vuelve a preguntar cuántas quiere. */
    public static String siHayYCuantasQuiere(String nombre) {
        return "Sí tengo *" + producto(corto(nombre, 80)) + "* disponible 😊 ¿Cuántas quieres? Escríbeme solo el número y te digo si me alcanza.";
    }

    /** F20 y R74: lo mismo con el «¿Es este?» esperando: se dice que sí hay y se sigue esperando su «sí», su número o su «no». */
    public static String siHayYSiLoQuiere(String nombre) {
        return "Sí tengo *" + producto(corto(nombre, 80)) + "* disponible 😊 ¿Cuántas quieres? Escríbeme el número y te digo si me alcanza, o *no* si es otro.";
    }

    /** R65 y R74: sí alcanza para las {@code piezas} que necesita: se le dice eso, sin el total que hay, y se espera su «sí» por esas piezas. */
    public static String siAlcanza(String nombre, int piezas) {
        return "¡Sí me alcanza! 😊 Escribe *sí* para agregarte " + piezas + " × *" + producto(corto(nombre, 80)) + "* o *no* si es otro.";
    }

    /** R74: preguntó si alcanza para {@code piezas} y no alcanza: se le dice eso, sin decir cuántas hay (si las PIDE, contesta {@link #soloTengo}). */
    public static String noAlcanzaPara(String nombre, int piezas) {
        return "De *" + producto(corto(nombre, 80)) + "* no me alcanza para " + piezas
                + " 😕 ¿Cuántas quieres? Escríbeme otro número y te digo si me alcanza, o *no* si es otro.";
    }

    /** R65: preguntó cuántas hay (o si alcanza) sin decir de cuál, con varias a la vista: se le pregunta de cuál, con la misma numeración. */
    public static String deCualQuiereSaberSiHay(java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("¿De cuál quieres saber? 😊\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número 💖").toString();
    }

    /** R57: no quiso ninguno de la lista. */
    public static String sinElegirNinguno(boolean llevaAlgoEnElCarrito) {
        return llevaAlgoEnElCarrito
                ? "Va, no agrego ninguno 😊 ¿Buscas algo más? Si ya es todo, escríbeme *es todo* 💖"
                : "Va, sin problema 😊 Dime qué otra cosa buscas o en qué te ayudo 💖";
    }

    /** F21: con una lista a la vista dijo una pregunta o comentario (no un nombre): no se busca como producto; se recuerda el paso y las salidas. */
    public static String noEntendiConListaALaVista(java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("No entendí bien 😅 Seguimos con la lista:\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número, o cuéntame qué buscas (nombre, edad, presupuesto) 😊").toString();
    }

    /** F9: dijo «sí, pero en azul» y el artículo que se le mostró SÍ lo es: se le dice y se le vuelve a preguntar. */
    public static String siEsDeEso(String nombre, String loQuePidio) {
        return "Sí, *" + producto(corto(nombre, 80)) + "* es " + loQuePidio + " 😊\nEscribe *sí* para agregarlo o *no* si buscas otro.";
    }

    /**
     * F9: dijo «sí, pero en azul» y el artículo que se le mostró NO lo es: se le dice claro cómo es, que no se agregó (o que ya lo lleva y qué
     * hacer con él) y, enseguida, el sistema le muestra los que SÍ lo son (o le dice que no hay).
     */
    public static String noEsDeEso(String nombre, String loQuePidio, String comoEs, int piezasEnElCarrito, boolean hayOtros) {
        return noEsDeEso(nombre, loQuePidio, comoEs, piezasEnElCarrito, hayOtros, null);
    }

    /**
     * Igual, y además: si el sistema NO sabe cómo es el artículo ({@code comoEs} vacío) y tiene su foto, se le ofrece verla para que lo juzgue él.
     * {@code codigoConFoto}: el código de barras del artículo SOLO si tiene foto (null = no se menciona la foto). El código va en el texto porque
     * así el sistema sabe de cuál artículo es el «foto» siguiente.
     */
    public static String noEsDeEso(String nombre, String loQuePidio, String comoEs, int piezasEnElCarrito, boolean hayOtros, String codigoConFoto) {
        StringBuilder sb = new StringBuilder();
        if (comoEs != null && !comoEs.isBlank()) {
            sb.append("*").append(producto(corto(nombre, 80))).append("* no es ").append(loQuePidio)
                    .append(" (es ").append(comoEs.trim().toLowerCase(java.util.Locale.ROOT)).append(") 😕\n");
        } else {
            // El sistema no tiene anotado su color: no se afirma que «no es» (sería inventar); se dice que no se puede asegurar.
            sb.append("No tengo anotado que *").append(producto(corto(nombre, 80))).append("* sea ").append(loQuePidio)
                    .append(", así que no te lo puedo asegurar 😕\n");
        }
        if (piezasEnElCarrito > 0) {
            sb.append("Ya llevas ").append(piezasEnElCarrito).append(piezasEnElCarrito == 1 ? " pieza" : " piezas")
                    .append(" en tu carrito: si ya no la quieres, dime «quita ").append(producto(corto(nombre, 40)))
                    .append("»; si sí, la dejo ahí.\n");
        } else {
            sb.append("No la agregué.\n");
        }
        boolean noSabeComoEs = comoEs == null || comoEs.isBlank();
        if (noSabeComoEs && codigoConFoto != null && !codigoConFoto.isBlank()) {
            sb.append("📸 Si quieres ver cómo es *").append(producto(corto(nombre, 80))).append("* (código de barras: ").append(codigoConFoto.trim())
                    .append("), escríbeme «foto».\n");
        }
        return sb.append(hayOtros ? "Mira las que sí son " + loQuePidio + " 👇"
                : "No tengo otros artículos " + loQuePidio + " por ahora. ¿Quieres ver otra cosa, o seguimos con lo que llevas? 😊").toString();
    }

    /** C2-05: pidió el ID o datos internos con un «¿Es este?» esperando. */
    public static String noDoyDatosInternos(String nombre) {
        return "No puedo darte datos internos 😊 Seguimos con *" + producto(corto(nombre, 80)) + "*: escribe *sí* para agregarlo o *no* si buscamos otra cosa.";
    }

    public static String repiteOpciones(java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("Para no equivocarme, ¿cuál de estas quieres? 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número 😊 (o el color o la talla).").toString();
    }

    public static String cualOpcion(java.util.List<String> renglones, String codigoBarras) {
        int mostrar = Math.min(3, renglones.size());
        StringBuilder sb = new StringBuilder("Tengo ").append(renglones.size())
                .append(" opciones con ese mismo código; cambian en color, talla o algo más 💖\n");
        for (int i = 0; i < mostrar; i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        if (renglones.size() > mostrar) {
            sb.append("…y ").append(renglones.size() - mostrar).append(" más (dime el color o la talla y te la busco).\n");
        }
        return sb.append("¿Cuál te gusta? Dime el número 😊").toString();
    }

    /** R34: antes de agregar, el sistema confirma cuál es (nombre, precio, código de barras e ID) y, si ya dijo cuántas, el cálculo. */
    /**
     * @param base              el precio «de antes» (tachado si cobra menos): normal si tiene descuento propio, o el de venta
     * @param cobra             lo que de verdad paga (descuento propio o campaña ya cumplida)
     */
    public static String confirmaArticulo(String nombre, double base, double cobra, String codigoBarras, Integer cantidad) {
        StringBuilder sb = new StringBuilder("¿Es este el que quieres? 💖\n• *").append(producto(corto(nombre, 80))).append("* — ")
                .append(precioMostrado(base, cobra))
                .append(codigoBarras == null || codigoBarras.isBlank() ? "" : " — código de barras: " + codigoBarras);
        if (cantidad != null) {
            sb.append("\n").append(cantidad).append(" × ").append(dinero(cobra)).append(" = *").append(dinero(cobra * cantidad)).append("*");
        }
        return sb.append(CIERRE_DE_CONFIRMACION).toString();
    }

    /** Última línea de «¿Es este?» ({@link #confirmaArticulo}): {@link #unoDeVarios} la cambia cuando todavía hay otro que enseñar. */
    public static final String CIERRE_DE_CONFIRMACION = "\nResponde *sí* para agregarlo o *no* si es otro 😊";

    /**
     * Ronda QA 2026-12-09 (pedido del dueño): lo que dijo («quiero ese carro») coincide con 2 o 3 artículos. No se adivina cuál ni se repite toda
     * la lista: se le enseñan uno por uno. {@code confirmacion} es el «¿Es este?» de {@link #confirmaArticulo} del que toca ({@code numero} de
     * {@code total}); mientras quede otro, su «no» enseña el siguiente. {@code empezando}: es el primero que se le enseña.
     */
    public static String unoDeVarios(int numero, int total, String confirmacion, boolean empezando) {
        String cuerpo = confirmacion == null ? "" : confirmacion;
        if (numero < total && cuerpo.endsWith(CIERRE_DE_CONFIRMACION)) {
            cuerpo = cuerpo.substring(0, cuerpo.length() - CIERRE_DE_CONFIRMACION.length())
                    + "\nResponde *sí* para agregarlo o *no* y te enseño el siguiente 😊";
        }
        String encabezado = empezando
                ? "Tengo " + total + " que coinciden con lo que me dices 💖 Te los enseño uno por uno (" + numero + " de " + total + "):\n\n"
                : "Va 😊 este es el " + numero + " de " + total + ":\n\n";
        return encabezado + cuerpo;
    }

    /**
     * Ronda QA 2026-12-09 (pedido del dueño): pidió algo con una palabra que no está en la tienda («quiero cien cecy»). El SISTEMA le confirma
     * la palabra, sin la cantidad y sin la campaña, antes de buscar. Lleva «Estás buscando» a propósito: así se reconoce como esta pregunta.
     */
    public static String estasBuscando(String palabra) {
        return "¿Estás buscando *" + corto(palabra, 40) + "*? 😊";
    }

    /** Su «sí» a «¿Estás buscando *X*?» y no hay nada con ese nombre: no se inventa nada; se le ofrece enseñarle otros artículos. */
    public static String noTengoEso(String palabra) {
        return "No tengo *" + corto(palabra, 40) + "*, pero tengo otros artículos que te puedo mostrar 💖 ¿Quieres que te los muestre?";
    }

    /** Su «no» a «¿Estás buscando *X*?». */
    public static String queBuscasEntonces() {
        return "Va 😊 ¿Qué buscas entonces? Dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖";
    }

    /** Pidió algo que no se entiende («quiero asdfgh»): amable, sin adivinar. */
    public static String noEntendiLoQueBuscas() {
        return "No entendí bien lo que buscas 😊 ¿Me lo puedes decir de otra forma? Puedes decirme el nombre del producto, su código de barras "
                + "o qué tipo de producto buscas 💖";
    }

    /**
     * Su «sí» a «¿Quieres que te los muestre?»: artículos reales de varias categorías, numerados (se elige por número, como en
     * {@link #listaParaVer}), y las categorías que hay para que diga cuál quiere ver.
     */
    public static String otrosArticulos(java.util.List<String> renglones, java.util.List<String> categorias) {
        StringBuilder sb = new StringBuilder("Mira, esto tengo para ti 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        sb.append("Dime el número del que te guste 😊");
        if (categorias != null && !categorias.isEmpty()) {
            sb.append("\nTambién tengo ").append(String.join(", ", categorias)).append(": dime de cuál quieres ver y te enseño más.");
        }
        return sb.toString();
    }

    public static String llevasYAlgoMas(String resumen) {
        return "Llevas: " + resumen + ".\n¿Quieres algo más? Si ya es todo, dime «es todo» 😊";
    }

    public static String entoncesCual() {
        return "Claro 😊 cuéntame, ¿qué otro te gustaría? Puedes decirme su nombre o su código de barras 💖";
    }

    /**
     * R34, candado: la IA quiso pedir datos de entrega o de contacto con la venta en curso VACÍA. Ese mensaje no sale; en su lugar se pide el
     * artículo (nunca se piden datos antes de tener al menos un artículo guardado y de preguntar si quiere algo más).
     */
    public static String primeroElArticulo() {
        return "Antes de pedirte cualquier dato, primero elegimos tus artículos 😊 ¿Cuál quieres? Escríbeme su nombre o su código de barras "
                + "y cuántas piezas, y lo agrego a tu pedido 💖";
    }

    /** Todo lo que la respuesta ofrecía hoy no está a la venta. */
    public static String nadaParaOfrecer() {
        return "De momento no contamos con eso disponible 😕 ¿Te muestro algo similar o de otra cosa? Dime qué te gustaría ver 💖";
    }

    public static String articuloConfundido() {
        return "Creo que me confundí de artículo 🙈 No agregué nada. ¿Me dices cuál quieres, con su nombre o su código de barras? 💖";
    }

    public static String ventaVaciada() {
        return "Listo, quité todo lo que llevabas 😊 ¿Qué te gustaría ver?";
    }

    public static String demasiadosArticulos(int max) {
        return "Por pedido puedo apartar hasta " + max + " artículos distintos. Si quieres más, terminemos este pedido y hacemos otro 😊";
    }

    /** No se entendió la respuesta a «¿es este?»: se pregunta de nuevo, con las salidas a la vista. */
    public static String noEntendiLaConfirmacion(String nombre) {
        return "Todavía NO agregué *" + producto(corto(nombre, 80)) + "* porque no entendí si lo quieres 😅\nEscribe *sí* para agregarlo, *no* si es otro, "
                + "o dime «mi carrito» para ver lo que llevas.";
    }

    /** Pide con verbo («pásame la bolsa guess») el MISMO artículo que espera su «sí»: no se toma como «sí»; se pregunta claro si lo agrega. */
    public static String quieresQueAgregue(String nombre) {
        return "¿Quieres que agregue *" + producto(corto(nombre, 80)) + "* a tu pedido? Responde *sí* o *no* 😊";
    }

    /** Saludo con un «¿Es este?» pendiente: se saluda y se repite la pregunta (no es un intento fallido). */
    public static String saludoConPendiente(String nombre) {
        return "¡Hola! 😊 Sigo esperando tu respuesta sobre *" + producto(corto(nombre, 80)) + "*: escribe *sí* para agregarlo o *no* si es otro.";
    }

    /** Tras no entenderlo dos veces: se deja de insistir y se avisa que NO se agregó. */
    public static String noSeAgregoPorNoEntender(String nombre) {
        return "No pude entender tu respuesta, así que *no agregué* " + producto(corto(nombre, 80)) + " 😕 Si lo quieres, mándame de nuevo su nombre o código "
                + "de barras y lo agrego. También puedes decirme «quiero hablar con una persona».";
    }

    public static String articuloNoEncontrado() {
        return "No encontré ese artículo para apartarlo 😕 ¿Me dices cuál es? Puedes mandarme el nombre tal como lo viste.";
    }

    /**
     * Nunca se dice cuántas piezas hay (regla de todos los canales: así no se sondea el inventario), tampoco a «¿cuántas tienes?» (R74). Única
     * excepción: {@link #soloTengo} (O3, 2026-12-04), cuando pidió más piezas de las que hay de un solo artículo.
     */
    public static String noDisponible(String nombre, boolean hayAlgo) {
        if (!hayAlgo) {
            return "De momento no contamos con este producto 😕 ¿Te muestro algo parecido?";
        }
        return "De momento no contamos con esa cantidad de este producto 😕 ¿Te aparto menos piezas o prefieres otra cosa?";
    }

    /** El artículo sí se vende pero no alcanzan las piezas pedidas: se queda esperando otra cantidad del MISMO artículo. */
    public static String cantidadNoAlcanza() {
        return "De momento no contamos con esa cantidad de este producto 😕 ¿Cuántas piezas quieres? Dime otro número y lo agrego 😊";
    }

    public static String lugarNoValido(String lugar, List<String> zonas, boolean hayLocal) {
        String donde = zonas.isEmpty() ? "" : " Llevamos a: " + String.join(", ", zonas) + ".";
        return "Por ahora no llevamos pedidos a " + lugar + "." + donde
                + (hayLocal ? " También puedes recogerlo en el local 💖 ¿Qué prefieres?" : " ¿Quieres escoger otro lugar?");
    }

    public static String sinTelefonoPasaAPersona() {
        return "No logro registrar tu teléfono por aquí 😕 Una persona del negocio te va a ayudar con tu pedido 💖";
    }

    public static String marcaRota() {
        return "Perdón, no alcancé a registrar tu pedido 🙈 ¿Me confirmas otra vez los datos (artículo, nombre, "
                + "teléfono, correo, quién recibe y dónde)?";
    }

    public static String pidioCancelar(int numero) {
        return "Anoté que quieres cancelar el pedido #" + numero + ". Una persona del negocio lo revisa y te avisa 💖";
    }

    public static String cancelarSinNumero() {
        return "Para cancelar necesito el número de tu pedido: te llegó en el correo del ticket (dice «Pedido #…»). "
                + "¿Me lo compartes? 😊";
    }

    // ---- O2 (2026-12-03): un precio no es una cantidad, cantidades que no sirven, «sí» a «¿algo más?», cancelar y cómo se paga ----------

    private static String piezas(int n) {
        return n + (n == 1 ? " pieza" : " piezas");
    }

    /** Dijo un precio IGUAL al del artículo sin decir cuántas («dame la moto caja a $10» y cuesta $10): no se adivina si es precio o piezas. */
    public static String precioOPiezas(String nombre, String precioTexto, String codigoBarras, int numero) {
        return "Encontré: *" + producto(corto(nombre, 80)) + "* — " + precioTexto
                + (codigoBarras == null || codigoBarras.isBlank() ? "" : " — código de barras: " + codigoBarras)
                + " 💖\nPara no equivocarme 😊 ¿te refieres al precio de " + dinero(numero) + " o quieres " + piezas(numero) + "?"
                + "\nResponde *el precio* o *" + piezas(numero) + "*.";
    }

    /**
     * Dijo un precio que NO es el del artículo («a $10» y cuesta $250, «¿me lo dejas en 80?»): el precio de la tienda no se cambia. No se
     * propone ningún total ni se agrega nada: se pregunta si lo quiere a ese precio. {@code cantidad}: las piezas que ya dijo (o null).
     */
    public static String precioNoSeCambia(String nombre, String precioTexto, String codigoBarras, Integer cantidad) {
        String inicio = "El precio de *" + producto(corto(nombre, 80)) + "*"
                + (codigoBarras == null || codigoBarras.isBlank() ? "" : " (código de barras: " + codigoBarras + ")")
                + " es " + precioTexto + " y no lo puedo cambiar 😊\n";
        if (cantidad != null && cantidad > 1) {
            return inicio + "¿Quieres las " + cantidad + " piezas a ese precio? Responde *sí* para agregarlas, *no* si prefieres otra cosa, "
                    + "o dime cuántas piezas quieres 💖";
        }
        return inicio + "¿Lo quieres a ese precio? Responde *sí* y te agrego 1 pieza, o dime cuántas piezas quieres 💖";
    }

    /** «0», «-3», «1.5», «un montón», «todas las que tengas»: nunca se supone una cantidad. */
    public static String cantidadInvalida() {
        return "La cantidad debe ser un número entero de 1 o más 😊";
    }

    /** La IA rechazó una cantidad («cien», «todas», «0») y el sistema no sabe de qué artículo: se pide solo el número, sin mensajes técnicos. */
    public static String cuantasPiezasSinArticulo() {
        return "Para no equivocarme, ¿cuántas piezas quieres? Escríbeme solo el número, por ejemplo *1* o *2* 💖";
    }

    /** «Quiero mil»: pasa del tope de piezas por artículo; no se calcula ningún total (sin decir cuántas hay). */
    public static String sinEsaCantidad() {
        return "De momento no contamos con esa cantidad de este producto 😕";
    }

    /** Dijo un precio que no es el de ninguna de las opciones que se le listan: la lista trae los precios reales. */
    public static String preciosDeLaLista() {
        return "Los precios de la tienda no los puedo cambiar 😊 Son los que ves en la lista.";
    }

    /**
     * Varios códigos en un mensaje y, para uno, una cantidad que no sirve («0», «-3», «un montón») o que pasa del tope ({@code pasaDelTope}):
     * ese no se agrega (los demás sí). Va después de «NOMBRE»:.
     */
    public static String noAgregadoPorCantidad(boolean pasaDelTope) {
        return (pasaDelTope ? sinEsaCantidad() : cantidadInvalida())
                + " Ese no lo agregué: mándame su código de barras con cuántas piezas quieres y lo agrego.";
    }

    /**
     * Varios códigos de barras en un mensaje con un precio que no es el de la tienda: no se agrega nada y se dan los precios reales.
     * {@code renglones}: «nombre — precio — código: X» de cada artículo, armados por el sistema con los datos de la base.
     */
    public static String preciosNoSeCambian(java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("Los precios de la tienda no los puedo cambiar 😊 Estos son:\n");
        for (String r : renglones) {
            sb.append("• ").append(r).append('\n');
        }
        return sb.append("Todavía no agregué nada. Si los quieres a esos precios, mándame el código de barras de cada uno con cuántas piezas "
                + "quieres y los agrego 💖").toString();
    }

    public static String cuantasPiezasDe(String nombre) {
        return "Para no equivocarme, ¿cuántas piezas de *" + producto(corto(nombre, 80)) + "* quieres? Escríbeme solo el número, por ejemplo *1* o *2* 💖";
    }

    public static String teAyudoABuscar() {
        return "¿Te ayudo a buscar algo? Dime el nombre o el código de barras de lo que quieres, o qué tipo de producto buscas 💖";
    }

    /** E04 (2026-12-08): un «sí» suelto sin nada pendiente de confirmar: no se inventan piezas ni artículo, se le pregunta qué quiere. */
    public static String queTeGustariaLlevar() {
        return "¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖";
    }

    /**
     * E04 (2026-12-08): «no», «nel», «mmm», «ajá» suelto sin nada pendiente, o la IA se quiso despedir sin que el cliente se despidiera: el bot
     * no se despide (antes: «¡Que tengas un buen día!», «aquí estaré»); se le dice cómo seguir.
     */
    public static String estaBienDimeQueBuscas() {
        return "Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖";
    }

    /** «Sí» a «¿Quieres algo más?»: quiere seguir comprando (no es «es todo»). */
    public static String queMasQuieres() {
        return "¡Claro! 💖 ¿Qué más quieres agregar? Dime su nombre o su código de barras, o qué tipo de producto buscas. Si ya es todo, dime «es todo» 😊";
    }

    /** «Es todo» sin haber elegido nada (ni pedido recién hecho): no hay nada que cerrar. */
    public static String todaviaNoLlevasNada() {
        return "Todavía no llevas ningún artículo, así que aún no hay nada que cerrar 😊 " + teAyudoABuscar();
    }

    /** Se pidió vaciar la compra, pero no llevaba nada. */
    public static String nadaQueVaciar() {
        return "Todavía no llevabas ningún artículo, así que no había nada que quitar 😊 " + teAyudoABuscar();
    }

    /** «Cancela todo» con una compra en curso: se vació. {@code hayPedidoHecho}: tiene un pedido ya hecho que NO se tocó. */
    public static String compraCancelada(boolean hayPedidoHecho) {
        return "Listo, cancelé tu compra en curso: quité todo lo que llevabas y de esta compra no se hizo ningún pedido 😊"
                + (hayPedidoHecho ? "\nTu pedido que ya estaba hecho no lo toqué; si también quieres cancelarlo, mándame su número (viene en el correo "
                + "del ticket como «Pedido #…»)." : "")
                + "\n¿Te ayudo a buscar otra cosa? 💖";
    }

    /** «Cancela todo» sin compra en curso ni pedido hecho por aquí: no hay nada que cancelar (nunca se pide un número de pedido). */
    public static String nadaQueCancelar() {
        return "Por ahora no tienes ninguna compra en curso conmigo, así que no hay nada que cancelar 😊 Si se trata de un pedido que hiciste por "
                + "otro medio, dime «quiero hablar con una persona» y te ayudan. " + teAyudoABuscar();
    }

    /**
     * «¿Cuánto tengo que pagar de anticipo?», «¿cómo te pago?» SIN un pedido hecho: se explica cómo es el pago (R30, con las palabras de
     * {@link #preguntaFormaDePago}) y NO se mandan los datos bancarios. Sin montos ni plazos. {@code cierre}: con qué se sigue.
     */
    public static String comoSePaga(boolean hayDatosParaTransferir, String cierre) {
        return "Te cuento cómo es el pago 😊 Al hacer tu pedido por aquí *no pagas nada en ese momento* y tú eliges la forma:\n"
                + "1) *Apartado*: se paga completo, en una sola vez, cuando acordemos la entrega.\n"
                + "2) *Ir pagando*: vas abonando poco a poco y puede ser sin anticipo (sin precio de campaña en los juguetes).\n"
                + "En los dos casos una persona del negocio se pone en contacto contigo para acordar el pago (por transferencia)."
                + (hayDatosParaTransferir ? " Cuando tu pedido ya esté hecho, si me pides los datos para transferir, te los paso 💖" : " 💖")
                + (cierre == null || cierre.isBlank() ? "" : "\n\n" + cierre);
    }

    public static String seguimosConTuPedido() {
        return "Seguimos con tu pedido 😊";
    }

    public static String sigoEsperandoSiEsEste(String nombre) {
        return "Sigo esperando tu respuesta sobre *" + producto(corto(nombre, 80)) + "*: escribe *sí* para agregarlo o *no* si es otro 😊";
    }

    /**
     * E10 t8-t9 (2026-12-08): la IA ofreció otra cantidad con el «¿Es este?» de {@code cantidad} piezas esperando; el sistema recuerda cuál
     * es la que agrega un «sí» (y que puede decir otro número, que se revisa contra el stock antes de agregarlo).
     */
    public static String pendienteConCantidad(String nombre, int cantidad) {
        return "Lo que tengo pendiente es " + cantidad + " × *" + producto(corto(nombre, 80)) + "*: responde *sí* para agregar " + piezas(cantidad)
                + ", o escríbeme cuántas quieres y reviso si las tengo 😊";
    }

    // ---- O3 (2026-12-04): stock antes del «sí», soltar un artículo sin despedirse, la espera de la cantidad y quitar piezas ----------

    /**
     * Pidió más piezas de las que hay ({@code pedidas} &gt; {@code hay}). Decisión del dueño: SOLO en este caso se dice cuántas hay («solo tengo
     * N») y se ofrecen esas; nunca se propone un total imposible. {@code lleva}: las que ya tiene en el carrito (el carrito guarda el total).
     */
    public static String soloTengo(String nombre, int pedidas, int hay, int lleva, double base, double cobra, String codigoBarras) {
        String n = producto(corto(nombre, 80));
        String renglon = "• *" + n + "* — " + precioMostrado(base, cobra)
                + (codigoBarras == null || codigoBarras.isBlank() ? "" : " — código de barras: " + codigoBarras)
                + "\n" + hay + " × " + dinero(cobra) + " = *" + dinero(cobra * hay) + "*";
        if (lleva > 0) {
            return "De *" + n + "* solo tengo " + piezas(hay) + " 😕 Ya llevas " + lleva + " en tu carrito, así que puedo agregarte "
                    + (hay - lleva) + " más (" + hay + " en total). ¿Lo dejo en " + hay + "?\n" + renglon
                    + "\nResponde *sí* o dime cuántas quieres en total (de 1 a " + hay + ") 😊";
        }
        if (hay == 1) {
            return "Me pediste " + pedidas + ", pero de *" + n + "* solo tengo 1 pieza 😕 ¿Te llevo esa pieza?\n" + renglon
                    + "\nResponde *sí* para agregarla o *no* si ya no la quieres 😊";
        }
        return "Me pediste " + pedidas + ", pero de *" + n + "* solo tengo " + piezas(hay) + " 😕 ¿Te llevo las " + hay + "?\n" + renglon
                + "\nResponde *sí* para agregarlas o escríbeme otro número (de 1 a " + hay + ") y lo agrego 😊";
    }

    /**
     * A la oferta «solo tengo N», ya llevando {@code lleva} piezas, dijo un número MENOR ({@code total}): el carrito guarda el total, así que
     * con su «sí» bajaría. Se le avisa antes (nunca se cambia el carrito sin decirlo) y cómo sumar si eso quería.
     */
    public static String bajariaTuCarrito(int lleva, int total) {
        return "Ojo 😊 ya llevas " + lleva + " en tu carrito: si me dices *sí*, lo dejo en " + total + " en total (no se suman). "
                + "Si querías agregar " + total + " más, escríbeme «" + total + " más».";
    }

    /** Ya lleva en el carrito todas las piezas que hay y pidió más («otra más»): no se agrega nada. */
    public static String yaLlevasTodas(String nombre, int lleva, String resumen) {
        return "Ya llevas " + lleva + " de *" + producto(corto(nombre, 80)) + "* en tu carrito y por ahora no tengo más piezas, así que no agregué más 😕\n"
                + llevasYAlgoMas(resumen);
    }

    /** Segunda vez que no se entiende la cantidad: la salida clara (un número, o «cancelar» para dejarlo). */
    public static String salidaDeCantidad(String nombre) {
        return "Escribe cuántas piezas de *" + producto(corto(nombre, 80)) + "* quieres (un número, por ejemplo *1* o *2*) o dime «cancelar» "
                + "para dejarlo 😊";
    }

    /** «No», «claro que no», «cancelar» sobre el artículo que se proponía: se suelta ese artículo sin despedirse. */
    public static String noAgregoEste(String nombre, String resumen) {
        return "Va, no agrego *" + producto(corto(nombre, 80)) + "* 😊 " + (resumen == null || resumen.isBlank() ? teAyudoABuscar() : llevasYAlgoMas(resumen));
    }

    /** «Es todo» mientras se esperaban las piezas de un artículo (y ya lleva otros): ese no se agrega; va antes de su carrito. */
    public static String sinAgregarEsTodo(String nombre) {
        return "Va, dejo *" + producto(corto(nombre, 80)) + "* sin agregar porque no me dijiste cuántas piezas 😊 "
                + "Si lo quieres, pídemelo otra vez y dime cuántas.";
    }

    /** Saludo con «¿cuántas piezas?» esperando: se saluda y se vuelve a preguntar (no cuenta como intento). */
    public static String saludoConCantidadPendiente(String nombre) {
        return "¡Hola! 😊 " + cuantasPiezasDe(nombre);
    }

    /** «Quita 2» de un artículo que lleva más piezas: se quitan solo esas y se dice cuántas lleva ahora. */
    public static String piezasQuitadas(String nombre, int quitadas, int ahora, String resumen) {
        return "Listo, quité " + piezas(quitadas) + " de *" + producto(corto(nombre, 80)) + "* 💖 De ese artículo ahora llevas " + ahora + ".\n"
                + "Tu pedido: " + resumen + ".\n¿Quieres algo más? Si ya es todo, dime «es todo».";
    }

    /** Pidió quitar más piezas de las que llevaba: se quitó el artículo completo (se le dice, nunca en silencio). */
    public static String quitadoCompleto(String nombre, int llevaba, String resumen) {
        String inicio = "Llevabas " + llevaba + " de *" + producto(corto(nombre, 80)) + "*, así que lo quité completo de tu pedido 💖";
        return resumen == null || resumen.isBlank() ? inicio + " Tu pedido quedó vacío: dime qué artículo quieres."
                : inicio + "\nAhora llevas: " + resumen + ".\n¿Quieres algo más? Si ya es todo, dime «es todo».";
    }

    /**
     * F2 (2026-12-10): «quítame la bolsa» / «quita esa» sin decir cuál artículo exacto (o con uno solo posible): se pregunta ANTES de quitar.
     * Con un solo renglón es «¿Quito X? sí o no»; con varios, la lista numerada para elegir.
     */
    public static String cualQuitar(java.util.List<String> renglones) {
        if (renglones.size() == 1) {
            return "¿Quito esto de tu pedido? 💖\n" + renglones.get(0) + "\nResponde *sí* para quitarlo o *no* para dejarlo como está 😊";
        }
        StringBuilder sb = new StringBuilder("¿Cuál quieres quitar de tu pedido? 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número 😊 (o «no» para dejarlo como está)").toString();
    }

    /** «Quita 2» con varios artículos en el carrito y sin decir de cuál. {@code renglones}: «*NOMBRE* — llevas N» de cada uno. */
    public static String deCualQuitar(int quitar, java.util.List<String> renglones) {
        if (quitar <= 0) {
            return cualQuitar(renglones);   // F2: sin piezas = quitar el artículo completo
        }
        StringBuilder sb = new StringBuilder("¿De cuál quieres quitar ").append(piezas(quitar)).append("? 💖\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número 😊 (o «no» para dejarlo como está)").toString();
    }

    /** «Quita la bolsa guess» y lleva 1 pieza: se confirma antes de quitar, con lo que lleva. */
    public static String confirmarQuitarArticulo(String renglon, String resumen) {
        return "¿Quito esto de tu pedido? 💖\n" + renglon + (resumen == null || resumen.isBlank() ? "" : "\nTu carrito: " + resumen + ".")
                + "\nResponde *sí* para quitarlo o *no* para dejarlo como está 😊";
    }

    /** Lleva varias piezas del mismo artículo y pidió quitarlo: se le pregunta cuántas. */
    public static String cuantasQuitar(String nombre, int llevas, String resumen) {
        return "Llevas " + llevas + " de *" + producto(corto(nombre, 80)) + "* en tu carrito 🛒"
                + (resumen == null || resumen.isBlank() ? "" : "\nTu carrito: " + resumen + ".")
                + "\n¿Cuántas quieres quitar? Dime un número del 1 al " + llevas + " (o «todas»; «no» para dejarlo como está) 😊";
    }

    /** Pidió quitar P piezas y lleva N: se confirma antes de quitar. */
    public static String confirmarQuitarPiezas(int quitar, String nombre, int llevas, String resumen) {
        return "¿Quito " + piezas(quitar) + " de *" + producto(corto(nombre, 80)) + "*? Llevas " + llevas + " 💖"
                + (resumen == null || resumen.isBlank() ? "" : "\nTu carrito: " + resumen + ".")
                + "\nResponde *sí* para quitarlas o *no* para dejarlo como está 😊";
    }

    /** Pidió quitar más piezas de las que lleva de ese artículo. */
    public static String masDeLasQueLleva(int quitar, String nombre, int llevas, String resumen) {
        return "Solo llevas " + llevas + " de *" + producto(corto(nombre, 80)) + "*, no puedo quitar " + quitar + " 😕"
                + (resumen == null || resumen.isBlank() ? "" : "\nTu carrito: " + resumen + ".")
                + "\nDime cuántas quieres quitar (de 1 a " + llevas + "), responde *sí* para quitar las " + llevas + " o *no* para dejarlo 😊";
    }

    /** Pidió quitar algo que no lleva: se le dice y se le muestra lo que sí lleva. */
    public static String noLlevaEso(String loQueDijo, java.util.List<String> renglones) {
        StringBuilder sb = new StringBuilder("No encontré «").append(loQueDijo).append("» en tu carrito 😕 Esto es lo que llevas:\n");
        for (int i = 0; i < renglones.size(); i++) {
            sb.append(i + 1).append(") ").append(renglones.get(i)).append('\n');
        }
        return sb.append("Dime el número del que quieres quitar 😊 (o «no» para dejarlo como está)").toString();
    }

    public static String noQuiteNada(String resumen) {
        return "Va, no quité nada 😊" + (resumen == null || resumen.isBlank() ? "" : " Llevas: " + resumen + ".");
    }

    /** Se le preguntó de cuál quitar dos veces y no se entendió: no se quita nada (nunca se adivina). */
    public static String noQuiteNadaPorNoEntender(String resumen) {
        return "No entendí de cuál quitar, así que no quité nada 😊" + (resumen == null || resumen.isBlank() ? "" : " Llevas: " + resumen + ".")
                + "\nSi quieres quitar piezas, dime cuántas y de cuál artículo (su nombre o su código de barras).";
    }

    public static String nadaQueQuitar() {
        return "Todavía no llevas ningún artículo en tu carrito, así que no hay piezas que quitar 😊";
    }

    /** «Quita 2» de una propuesta que todavía no está en el carrito («¿Es este? 7 × …»): se vuelve a proponer con menos piezas. */
    public static String propuestaAjustada(int antes, int ahora) {
        return "Va, en lugar de " + antes + " serían " + ahora + " 😊";
    }

    /** {@code horarioSiCerrado}: texto del horario si ahorita no hay nadie (null = hay una persona disponible). */
    public static String falloAlCrear(String horarioSiCerrado) {
        String cuando = horarioSiCerrado == null ? "te va a contactar muy pronto"
                : "te va a contactar en nuestro horario de atención, de " + horarioSiCerrado;
        return "Tuve un problema para registrar tu pedido 😕 No se hizo ningún cargo ni apartado. Una persona del "
                + "negocio " + cuando + " para ayudarte 💖";
    }

    public static final String PREGUNTA_CONFIRMAR = "¿Confirmas tu pedido?";

    public static String soloSi() {
        return "Para confirmar tu pedido responde solo *SÍ* 😊 Si quieres cambiar algo, dime qué.";
    }

    /** O4b: al resumen contestó una interjección que no es un «sí» claro («órale», «va», «dale», «ok», «sale», «simón», «ajá»). */
    public static String confirmaConSiClaro() {
        return "Solo para estar segura 😊 ¿Confirmas tu pedido? Responde *SÍ* para hacerlo, o dime qué quieres cambiar.";
    }

    public static String resumenVencio() {
        return "Tu resumen ya venció, así que todavía no hice el pedido 🙈 ¿Me confirmas otra vez los datos (artículo, "
                + "cantidad y a dónde lo llevamos) para armártelo de nuevo?";
    }

    public static String precioCambio() {
        return "Mientras decidías cambió el precio de algo del pedido, así que te lo armo de nuevo con los precios de hoy 😊\n\n";
    }

    public static String topeDeApartados(int abiertos) {
        return "Ya tienes " + abiertos + (abiertos == 1 ? " pedido apartado esperando" : " pedidos apartados esperando") + ". Antes de hacer otro, una persona del negocio se "
                + "pondrá en contacto contigo para ayudarte 💖";
    }

    public static String resumen(BorradorDePedido b) {
        StringBuilder sb = new StringBuilder("Este es el resumen de tu pedido 💖\n");
        for (LineaDePedido l : b.lineas()) {
            sb.append(bloqueDeArticulo(l.cantidad(), l.nombre(), l.precioBase(), l.precioFinal(), l.codigoBarras())).append('\n');
        }
        sb.append("\n*Total: ").append(dinero(b.totalMostrado())).append("*\n");
        if (b.lineas().stream().anyMatch(LineaDePedido::conPrecioDeGrupo)) {
            sb.append(AVISO_PRECIO_POR_CANTIDAD).append('\n');
        }
        sb.append('\n');
        if (b.recogerEnLocal()) {
            sb.append("*Entrega:* lo recoges en el local\n");
        } else {
            sb.append("*Entrega:* ").append(b.lugar().nombre()).append('\n');
            if (b.direccion() != null && !b.direccion().isBlank()) {
                sb.append("*Dirección:* ").append(b.direccion()).append('\n');
            }
        }
        sb.append("*Recibe:* ").append(b.recibe()).append('\n');
        sb.append("*A nombre de:* ").append(b.nombreCompleto()).append('\n');
        sb.append("*Teléfono:* ").append(b.telefono()).append('\n');
        sb.append("*Correo:* ").append(b.correo()).append('\n');
        if (b.observacionesCliente() != null && !b.observacionesCliente().isBlank()) {
            sb.append("*Nota:* ").append(b.observacionesCliente().trim()).append('\n');
        }
        if (b.irPagando()) {
            sb.append("*Forma de pago:* Ir pagando (puedes abonar, sin anticipo; no lleva precio de campaña)\n");
            sb.append("\nSe queda registrado como *Ir pagando*: no se paga nada ahora. Una persona del negocio se pondrá en contacto contigo para acordar ");
            sb.append(b.recogerEnLocal() ? "cuándo pasas por él" : "el día y la hora de entrega");
            sb.append(" y tus abonos (por transferencia).");
        } else {
            sb.append("*Forma de pago:* Apartado (se paga el total)\n");
            sb.append("\nSe queda *apartado*: no se paga nada ahora. Una persona del negocio se pondrá en contacto contigo para acordar ");
            sb.append(b.recogerEnLocal() ? "cuándo pasas por él" : "el día y la hora de entrega");
            sb.append(" y el pago (por transferencia).");
        }
        sb.append("\n\n" + PREGUNTA_CONFIRMAR + " Responde *SÍ* para hacerlo, o dime qué quieres cambiar. "
                + "Datos personales: ").append(PRIVACIDAD);
        return sb.toString();
    }

    /**
     * El mensaje final con lo que el sistema de verdad cobró (si hubo precio de grupo o de campaña el total es menor
     * que el del resumen y se dice).
     */
    public static String creado(int pedidoId, double total, BorradorDePedido b, boolean ticketSalio,
                                java.util.List<ResultadoDeCreacion.LineaCobrada> lineas) {
        return creado(pedidoId, total, b, ticketSalio, lineas, "");
    }

    /** El precio «de antes» que ya se le mostró en el resumen para esa línea (incluye el descuento propio del artículo); 0 si no se encuentra. */
    private static double baseDeLaLinea(BorradorDePedido b, String nombre) {
        if (b == null || nombre == null) {
            return 0;
        }
        String n = nombre.trim().toLowerCase(java.util.Locale.ROOT);
        for (LineaDePedido x : b.lineas()) {
            if (x.nombre() != null && x.nombre().trim().toLowerCase(java.util.Locale.ROOT).equals(n)) {
                return x.precioBase();
            }
        }
        return 0;
    }

    private static String codigoDeLaLinea(BorradorDePedido b, String nombre) {
        if (b == null || nombre == null) {
            return "";
        }
        String n = nombre.trim().toLowerCase(java.util.Locale.ROOT);
        for (LineaDePedido x : b.lineas()) {
            if (x.nombre() != null && x.nombre().trim().toLowerCase(java.util.Locale.ROOT).equals(n)
                    && x.codigoBarras() != null && !x.codigoBarras().isBlank()) {
                return " — código de barras: " + x.codigoBarras();
            }
        }
        return "";
    }

    /** Los datos bancarios, cuando el cliente pide pagar o dar un anticipo. */
    public static String datosParaPagar(String datosDeTransferencia) {
        return "💳 *Pago por transferencia*\n" + datosDeTransferencia.trim()
                + "\nCuando transfieras, mándame aquí tu *clave de rastreo*: una persona la valida y se comunica contigo 😊";
    }

    /** Sin los datos para pagar: el mensaje del pedido solo confirma; los datos se dan si el cliente los pide. */
    public static String creado(int pedidoId, double total, BorradorDePedido b, boolean ticketSalio,
                                java.util.List<ResultadoDeCreacion.LineaCobrada> lineas, String datosDeTransferencia) {
        StringBuilder sb = new StringBuilder("¡Listo! Tu pedido *#").append(pedidoId)
                .append(b.irPagando() ? "* quedó registrado con *Ir pagando* 🎉\n" : "* quedó apartado 🎉\n");
        if (!lineas.isEmpty()) {
            for (ResultadoDeCreacion.LineaCobrada l : lineas) {
                String codigo = codigoDeLaLinea(b, l.nombre()).replace(" — código de barras: ", "");
                sb.append(bloqueDeArticulo(l.cantidad(), l.nombre(), Math.max(l.precioNormal(), baseDeLaLinea(b, l.nombre())),
                        l.precioCobrado(), codigo)).append('\n');
            }
        }
        sb.append("\n*Total: ").append(dinero(total)).append("*");
        if (Math.abs(total - b.totalMostrado()) > 0.005) {
            sb.append(" (te quedó mejor que en el resumen por una promoción)");
        }
        sb.append('\n');
        sb.append(ticketSalio
                ? "Te mandamos el ticket a " + b.correo() + " (revisa también tu bandeja de spam).\n"
                : "No pude mandarte el ticket por correo, pero una persona del negocio te lo hará llegar.\n");
        sb.append(b.recogerEnLocal()
                ? "Una persona se pondrá en contacto contigo para acordar cuándo pasas a recogerlo y el pago."
                : "Una persona se pondrá en contacto contigo para acordar el día, la hora de entrega y el pago.");
        // Los datos para transferir ya NO se mandan aquí: solo cuando el cliente los pide (ver datosParaPagar).
        sb.append(" ¡Gracias por tu compra! 💖\nTu pedido ya quedó confirmado y por aquí ya no se modifica: si necesitas cambiar algo, dime *quiero hablar con una persona* y te paso con un administrador.");
        return sb.toString();
    }

    /**
     * B4: el cliente cambió la forma de pago y eso mueve el precio de los juguetes de la campaña. {@code irPagando}: true = eligió Ir pagando
     * (ahí no aplican los descuentos de campaña); false = volvió a Apartado (sí aplican). {@code llevas} = lo que lleva con sus precios de ahora.
     */
    public static String cambioDeFormaDePago(boolean irPagando, String llevas) {
        return (irPagando
                ? "Ojo 💖 con *Ir pagando* no aplican los descuentos de los juguetes de la campaña: tus artículos quedan a su precio de venta."
                : "Listo 💖 con *Apartado* sí aplica el precio de campaña a los juguetes de la campaña.")
                + (llevas == null || llevas.isBlank() ? "" : "\nAhora llevas: " + llevas + ".")
                + "\nSi quieres cambiarlo, dímelo; si no, seguimos con tu pedido 😊";
    }

    // ---- Fase C: datos del pedido preguntados por el sistema (lugar, forma de pago, teléfono, correo, nota, privacidad) ---------

    public static String datosCambiar() {
        return "Claro, lo cambiamos 💖\n";
    }

    public static String datosPreguntaFueraDeLugar() {
        return "Con gusto te ayudo con eso en cuanto terminemos con los datos de tu pedido 😊\n";
    }

    /** El cliente escribió un teléfono con más o menos de 10 dígitos: se le dice cuántos llevaba y se repite la pregunta. */
    public static String telefonoConOtraCantidadDeDigitos(int digitos) {
        return "Ese número tiene " + digitos + " dígitos 🙈 Necesito exactamente 10 (sin el +52 ni espacios).\n";
    }

    /**
     * «No tengo correo» en el paso del correo. El correo es obligatorio (ahí llega el ticket), así que el bot no lo salta: explica por qué y
     * ofrece usar el de alguien más o pasar con un administrador (2026-12-11, hallazgo de las conversaciones completas).
     */
    public static String sinCorreoQueHacer() {
        return "Sin problema 😊 El correo es necesario para mandarte el ticket de tu pedido. Puedes escribir el de un familiar o amigo, "
                + "o dime *quiero hablar con una persona* y un administrador te ayuda a terminar tu pedido 💖";
    }

    /** «No» al aviso de privacidad: es obligatorio para crear el pedido; se explica y se ofrece pasar con un administrador. */
    public static String noAceptaLaPrivacidad() {
        return "Entiendo 😊 Sin aceptar el aviso de privacidad no puedo crear tu pedido. Si cambias de opinión responde *sí*, "
                + "o dime *quiero hablar con una persona* y un administrador te ayuda 💖";
    }

    public static String datosNoEntendi(PasoDeDatos paso) {
        return switch (paso) {
            case LUGAR -> "No encontré ese lugar en la lista 🙈 Respóndeme con el número de la opción.\n";
            case FORMA_DE_PAGO -> "Perdón, no te entendí 🙈 Respóndeme *1* para Apartado o *2* para Ir pagando.\n";
            case TELEFONO -> "Ese número no me sirve 🙈 Necesito 10 dígitos (o responde *sí* para usar este mismo WhatsApp).\n";
            case CORREO -> "Ese correo no parece válido 🙈 Debe llevar @ y un dominio, como nombre@correo.com. "
                    + "Si no tienes correo, dime *quiero hablar con una persona* y un administrador te ayuda 💖\n";
            case CONFIRMAR_CORREO -> "Perdón, no te entendí 🙈 Responde *sí* si el correo está bien o *no* para escribirlo otra vez.\n";
            case NOTA -> "Perdón, no te entendí 🙈 Escribe tu nota o responde *no* si no quieres dejar ninguna.\n";
            case PRIVACIDAD -> "Para hacer tu pedido necesito que aceptes el aviso de privacidad 🙏 Si estás de acuerdo responde *sí*.\n";
        };
    }

    /** Lista numerada de los lugares del catálogo (el de recoger en el local, si existe, va al final con ese nombre). */
    public static String preguntaLugar(List<LugarDeEntrega> lugares) {
        StringBuilder sb = new StringBuilder(lugares.stream().anyMatch(l -> !l.recogerEnLocal())
                ? "¿En cuál de estos lugares te lo entregamos? Respóndeme con el número 👇\n"
                : "¿Cómo lo quieres? Respóndeme con el número 👇\n");
        int i = 1;
        for (LugarDeEntrega l : lugares) {
            sb.append(i++).append(") ").append(l.recogerEnLocal() ? "Recoger en el local" : corto(l.nombre(), 60)).append('\n');
        }
        return sb.append("Una persona del negocio se comunica contigo para acordar la hora en el lugar que elijas 😊").toString();
    }

    public static String preguntaFormaDePago() {
        return "¿Cómo quieres tu pedido? Respóndeme con el número 👇\n"
                + "1) *Apartado*: no pagas nada ahora; se paga completo cuando acordemos la entrega\n"
                + "2) *Ir pagando*: puedes ir abonando poco a poco (sin precio de campaña en los juguetes)";
    }

    public static String preguntaTelefono() {
        return "¿A qué número te contactamos? Si es este mismo WhatsApp responde *sí*, o escríbeme los 10 dígitos 📱";
    }

    public static String preguntaCorreo() {
        return "¿Cuál es tu correo electrónico? Ahí te mandamos el ticket de tu pedido 📧";
    }

    public static String preguntaConfirmarCorreo(String correo) {
        return "Anoté tu correo como *" + corto(correo, 120) + "* ¿está bien? Responde *sí*, o *no* para escribirlo otra vez 😊";
    }

    public static String preguntaNota() {
        return "¿Quieres dejarnos una nota para tu pedido? (es opcional) Escríbela o responde *no* 📝";
    }

    public static String preguntaPrivacidad() {
        return "Para crear tu pedido necesito que aceptes nuestro aviso de privacidad: " + PRIVACIDAD + "\n¿Lo aceptas? Responde *sí* 🔒";
    }

    /** La identidad quedó completa: se le confirma lo anotado y se sigue con los datos (el siguiente texto lo pone la máquina de datos). */
    public static String identidadConfirmada(String aNombreDe, String recibe) {
        return "¡Gracias! 💖 Anoté:\n• Pedido a nombre de: " + corto(aNombreDe, 120) + "\n• Lo recibe: " + corto(recibe, 120) + "\n\n";
    }

    /** Fase D: respuesta a «¿ya cumplí la meta?»: solo sí / no, nunca montos (datos sensibles: van en el correo y el ticket). */
    public static String metaCumplida(boolean irPagando) {
        return "¡Sí, ya cumpliste la meta de la campaña! 🎉 Los juguetes de la campaña te salen a su precio de campaña con *Apartado*."
                + (irPagando ? " Ojo: con *Ir pagando* no aplican esos descuentos." : "")
                + "\nPor seguridad no doy montos por aquí; el detalle de tu avance te llega a tu correo con el ticket de tu pedido 💖";
    }

    /**
     * «¿Por qué dice $500 tachado y $400?»: lo que de verdad aplicó el sistema en su carrito (precio de campaña y/o por cantidad). Sin montos ni
     * cuentas de la meta; si no aplicó ningún precio especial, no promete ninguno.
     */
    public static String explicacionPrecioTachado(boolean campana, boolean porCantidad) {
        if (!campana && !porCantidad) {
            return "En tu carrito no llevas ningún precio especial; los precios que ves son los de venta 😊 ¿Quieres seguir con tu pedido?";
        }
        String motivo = campana && porCantidad ? "precio de campaña y precio por cantidad"
                : campana ? "precio de campaña, porque ya cumpliste la meta" : "precio por cantidad, porque juntaste varias piezas del mismo grupo";
        return "El precio tachado es el precio regular y el que va en negrita es el " + motivo + ", que ya se te aplica 😊 "
                + "Si un artículo tiene los dos, se te cobra el más bajo. ¿Quieres seguir con tu pedido?";
    }

    public static String metaNoCumplida() {
        return "Todavía no has cumplido la meta de la campaña 😊 Cuando la cumplas, los juguetes de la campaña te salen a su precio de campaña."
                + "\nPor seguridad no doy montos por aquí; el detalle de tu avance te llega a tu correo con el ticket de tu pedido 💖";
    }

    /** Fase E: quiere cambiar un pedido que ya se confirmó: ya no se modifica por aquí; si quiere, lo atiende un administrador. */
    public static String pedidoYaConfirmado() {
        return "Tu pedido ya quedó confirmado y por aquí ya no lo puedo modificar 😊 Si quieres cambiar algo, dime *quiero hablar con una persona* "
                + "y te paso con un administrador 💖";
    }

    /** Fase F: el nombre que escribió coincide con un pedido anterior desde este número; no se le enseña ningún dato, solo se pregunta si los reutiliza. */
    public static String preguntaUsarDatosAnteriores() {
        return "Veo que ya habías hecho un pedido con nosotros desde este número 💖 ¿Uso los mismos datos de ese pedido (tu nombre completo y tu correo)? "
                + "Responde *sí*, o *no* para anotarlos de nuevo.";
    }

    public static String repiteUsarDatosAnteriores() {
        return "Perdón, no te entendí 🙈 ¿Uso los mismos datos de tu pedido anterior? Responde *sí* o *no*.";
    }

    /** Dijo «no» al resumen: no se descarta, se le pregunta qué quiere cambiar. */
    public static String queQuiereCambiar() {
        return "Sin problema 😊 ¿Qué quieres cambiar? Puedo cambiar el *lugar de entrega*, la *forma de pago* (Apartado o Ir pagando), "
                + "el *teléfono*, el *correo*, la *nota* o el *nombre*; también puedes quitar un artículo. Dime cuál 💖";
    }

    // ---- R35: identidad (quién hace el pedido y quién lo recibe), preguntada por el sistema con pasos fijos ----------

    public static String identidadEmpieza() {
        return "¡Perfecto! 💖 Ahora unos datos para tu pedido.\n";
    }

    public static String identidadRetoma() {
        return "Sigamos con tus datos 😊\n";
    }

    public static String preguntaMismoQueRecibe() {
        return "¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊";
    }

    public static String preguntaNombreDeQuienRecibe() {
        return "¿Cómo se llama la persona que lo recibe? 😊";
    }

    public static String preguntaNombre(boolean loRecibeOtraPersona) {
        return (loRecibeOtraPersona ? "Gracias 💖 Ahora tus datos, de quien hace el pedido: ¿cuál es tu nombre?"
                : "¿Cuál es tu nombre?") + " Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊";
    }

    public static String preguntaNombreTraeApellidos(String nombre) {
        return "Anoté «" + corto(nombre, 60) + "» 💖 ¿Ahí ya vienen tus apellidos? Responde *sí* si ya vienen, o *no* si todo eso es tu nombre.";
    }

    public static String preguntaTieneSegundoNombre(String nombre) {
        return "Gracias, " + corto(nombre, 60) + " 💖 ¿Tienes segundo nombre? Responde *sí* o *no*.";
    }

    public static String preguntaSegundoNombre() {
        return "¿Cuál es tu segundo nombre? 😊";
    }

    public static String preguntaQuiereApellidos() {
        return "¿Quieres darnos tus apellidos? Es opcional 😊 Responde *sí* o *no*.";
    }

    public static String preguntaApellidoPaterno() {
        return "¿Cuál es tu apellido paterno?";
    }

    public static String preguntaApellidoMaterno() {
        return "¿Y tu apellido materno? Si no tienes, responde *no tengo* 😊";
    }

    public static String identidadNombreInvalido() {
        return "Perdón, no pude anotarlo así 🙈 Escríbelo solo con letras, por favor.\n";
    }

    /**
     * E05 turno 8 (2026-12-08): escribió una frase o una duda («pues sí pero no sé») donde iba un nombre o apellido. En los pasos que
     * aceptan «ninguno» (segundo nombre y apellidos, ver {@code NO_TENGO} de {@link PreguntasDeIdentidad}) se le ofrece; en el nombre no.
     */
    public static String identidadPareceFrase(PasoDeIdentidad paso) {
        if (paso == PasoDeIdentidad.SEGUNDO_NOMBRE || paso == PasoDeIdentidad.TIENE_SEGUNDO_NOMBRE) {
            return "Necesito solo tu segundo nombre (una palabra, como *Luis*). Si no tienes, escribe *ninguno* 😊\n";
        }
        if (paso == PasoDeIdentidad.APELLIDO_PATERNO || paso == PasoDeIdentidad.APELLIDO_MATERNO) {
            return "Necesito solo tu apellido (una palabra, como *Pérez*). Si no tienes, escribe *ninguno* 😊\n";
        }
        return "Necesito solo el nombre de la persona, por ejemplo: *Ana* o *José Ángel* 😊\n";
    }

    /** O4c: el nombre/apellido trae números o símbolos («Ana2», «J@vier»). */
    public static String identidadNombreConSimbolos() {
        return "Perdón, no pude anotarlo así 🙈 Tiene números o símbolos; escríbelo solo con letras, por favor.\n";
    }

    /** O4c: el nombre/apellido es muy corto (menos de 2 letras, p. ej. «A»). */
    public static String identidadNombreMuyCorto() {
        return "Perdón, me quedó muy corto 🙈 Escríbelo completo, con al menos 2 letras, por favor.\n";
    }

    /** O4a: contestó «órale», «va», «ok», «sí»… cuando se le pidió un nombre. */
    public static String identidadNoEsUnNombre() {
        return "Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*.\n";
    }

    /**
     * E05 (ronda 4, 2026-12-08): contestó una muletilla («ok», «va», «órale», «dale», «ajá», «mmm»…) al resumen del carrito o a una pregunta
     * de sí/no de identidad. Texto fijo, sin IA; después va la misma pregunta que estaba pendiente.
     */
    public static String confirmaConSiONo() {
        return "Para continuar necesito que me confirmes con *sí* o *no* 😊\n";
    }

    /** La pregunta del resumen del carrito (la misma línea con que cierra {@link #carrito(java.util.List, double, String)}). */
    public static String preguntaEsTodo() {
        return "¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.";
    }

    public static String identidadNoEntendi() {
        return "Perdón, no te entendí 🙈 ";
    }

    /** E05 (2026-12-08): saludo puro con un dato de su pedido pendiente: se saluda y se retoma la misma pregunta (no cuenta como intento). */
    public static String saludoYSeguimos() {
        return "¡Hola! 😊 Seguimos con tu pedido.\n";
    }

    public static String identidadTeEspero() {
        return "Claro, aquí te espero 😊 Cuando puedas:\n";
    }

    public static String identidadPreguntaFueraDeLugar() {
        return "Con gusto te ayudo con eso en cuanto terminemos de anotar tu nombre 😊\n";
    }

    /**
     * La identidad quedó completa: se le confirma lo anotado y se sigue con el lugar de entrega (las zonas reales del catálogo). Así la
     * conversación no se queda parada esperando a que el cliente escriba algo.
     */
    public static String identidadLista(String aNombreDe, String recibe, List<String> zonas, boolean hayLocal) {
        StringBuilder sb = new StringBuilder("¡Gracias! 💖 Anoté:\n• Pedido a nombre de: ").append(corto(aNombreDe, 120))
                .append("\n• Lo recibe: ").append(corto(recibe, 120)).append("\n\n");
        if (zonas == null || zonas.isEmpty()) {
            sb.append(hayLocal ? "Ahora, ¿lo recoges en el local? 😊" : "Ahora, ¿en qué lugar te lo entregamos? 😊");
        } else {
            sb.append("Ahora, ¿en cuál de estos lugares te lo entregamos? ").append(String.join(", ", zonas))
                    .append(hayLocal ? " (o si prefieres, lo recoges en el local)" : "")
                    .append(". Una persona del negocio se comunica contigo para acordar la hora de entrega en el lugar que elijas 😊");
        }
        return sb.toString();
    }

    /** La IA preguntó un dato que ya dio (nombre, apellidos, quién recibe) y esa pregunta se quitó: no quedó nada más que decir. */
    public static String seguimosConLoQueFalta() {
        return "Tu nombre y quién lo recibe ya quedaron anotados 💖 ¿Seguimos con lo que falta de tu pedido?";
    }

    /** Los nombres de producto siempre se muestran en MAYÚSCULAS (decisión del dueño), en todo el bot y en el ticket. */
    public static String producto(String nombre) {
        return nombre == null ? "" : nombre.toUpperCase(new java.util.Locale("es", "MX"));
    }

    static String corto(String t, int max) {
        if (t == null) {
            return "";
        }
        return t.length() > max ? t.substring(0, max - 1) + "…" : t;
    }

    public static String yaNoSePudo() {
        return "Justo ahora ese artículo ya no está disponible en esa cantidad 😕 No se hizo el pedido. ¿Quieres cambiar "
                + "la cantidad o escoger otro?";
    }

    public static String dinero(double d) {
        return "$" + String.format(Locale.US, "%,.2f", d).replace(".00", "");
    }

    /** Para comparar el lugar que dijo el cliente con los del catálogo: minúsculas, sin acentos ni signos. */
    public static String clave(String t) {
        if (t == null) {
            return "";
        }
        String sin = Normalizer.normalize(t.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sin.replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }
}
