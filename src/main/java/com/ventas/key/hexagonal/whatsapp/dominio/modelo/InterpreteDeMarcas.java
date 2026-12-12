package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee las marcas de pedido que deja el modelo de IA al final de su respuesta (regla R16):
 * {@code ##PEDIDO{...json...}##} cuando ya tiene los datos y {@code ##CANCELAR[número]##} cuando el cliente quiere cancelar.
 * Y limpia todo eso (y las «ref» internas del catálogo) para que el cliente nunca lo lea.
 *
 * <p>Java puro. Lo que el modelo escribe es una propuesta, no una orden: aquí solo se lee, sin validar nada.</p>
 */
public final class InterpreteDeMarcas {

    static final String INICIO_PEDIDO = "##PEDIDO";
    /** R24: {@code ##ARTICULO{"ref":123,"cantidad":2}##} — el cliente confirmó ese artículo; se guarda en su venta en curso. */
    static final String INICIO_ARTICULO = "##ARTICULO";
    /** R27: {@code ##FOTO{"ref":123}##} — el cliente quiere ver ese artículo; el sistema manda su foto con nombre, precio y código de barras. */
    static final String INICIO_FOTO = "##FOTO";
    /** {@code ##LISTAR{"categoria":"JUGUETES","palabra":"carritos"}##} — el cliente quiere VER artículos de un tipo; el sistema arma la lista con la base. */
    static final String INICIO_LISTAR = "##LISTAR";
    /** El cliente confirmó quitar un artículo: {@code ##QUITAR{"ref":123}##}. */
    static final String INICIO_QUITAR = "##QUITAR";
    private static final Pattern VACIAR = Pattern.compile("##VACIAR##");
    /** «Es todo»: el sistema muestra sus productos con precio y código de barras y pide confirmación. */
    private static final Pattern CARRITO = Pattern.compile("##CARRITO##");
    private static final Pattern CANCELAR = Pattern.compile("##CANCELAR\\[\\s*#?\\s*(\\d{1,9})\\s*\\]##");
    private static final Pattern CANCELAR_CUALQUIERA = Pattern.compile("##CANCELAR(\\[[^\\]]*\\])?##");
    // La «ref» es el id interno del artículo en el catálogo que ve el modelo: no es para el cliente.
    private static final Pattern REF = Pattern.compile(
            "\\s*[\\[(]\\s*\\bref\\b\\s*:?\\s*\\d+\\s*[\\])]|\\s*\\bref\\b\\s*:?\\s*\\d+\\b", Pattern.CASE_INSENSITIVE);

    private InterpreteDeMarcas() {
    }

    public static boolean contieneMarcaDePedido(String cruda) {
        return cruda != null && cruda.contains(INICIO_PEDIDO);
    }

    public static boolean contieneMarcaDeArticulo(String cruda) {
        return cruda != null && cruda.contains(INICIO_ARTICULO);
    }

    /** Los artículos de los que pidió foto el modelo (sin repetir, en orden); las marcas rotas o sin «ref» entero se ignoran. */
    public static List<Integer> leerFotos(String cruda) {
        List<Integer> refs = new ArrayList<>();
        int ini = cruda == null ? -1 : cruda.indexOf(INICIO_FOTO);
        while (ini >= 0) {
            int llave = llaveDespuesDeLaMarca(cruda, ini, INICIO_FOTO);
            if (llave >= 0) {
                try {
                    JsonPlano.Leido leido = JsonPlano.leerDesde(cruda, llave);
                    if (leido.valor() instanceof Map<?, ?> m) {
                        Integer ref = entero(m.get("ref"));
                        if (ref != null && !refs.contains(ref)) {
                            refs.add(ref);
                        }
                    }
                } catch (RuntimeException e) {
                    // marca rota: se ignora; el texto se limpia aparte
                }
            }
            ini = cruda.indexOf(INICIO_FOTO, ini + INICIO_FOTO.length());
        }
        return refs;
    }

    public static boolean contieneMarcaDeListar(String cruda) {
        return cruda != null && cruda.contains(INICIO_LISTAR);
    }

    /** Lo que la IA entendió que el cliente quiere ver (la primera marca legible); vacío si la marca está rota o no trae nada que buscar. */
    public static java.util.Optional<BusquedaPedida> leerBusqueda(String cruda) {
        int ini = cruda == null ? -1 : cruda.indexOf(INICIO_LISTAR);
        while (ini >= 0) {
            int llave = llaveDespuesDeLaMarca(cruda, ini, INICIO_LISTAR);
            if (llave >= 0) {
                try {
                    JsonPlano.Leido leido = JsonPlano.leerDesde(cruda, llave);
                    if (leido.valor() instanceof Map<?, ?> m) {
                        String cat = m.get("categoria") instanceof String c && !c.isBlank() && !"null".equalsIgnoreCase(c.trim()) ? c.trim() : null;
                        String pal = m.get("palabra") instanceof String w && !w.isBlank() && !"null".equalsIgnoreCase(w.trim()) ? w.trim() : null;
                        java.util.List<String> otras = new ArrayList<>();
                        if (m.get("palabras") instanceof java.util.List<?> lista) {
                            for (Object o : lista) {
                                if (o instanceof String s && s.trim().length() >= 3 && s.trim().length() <= 30 && !s.contains("|") && otras.size() < 8) {
                                    otras.add(s.trim());
                                }
                            }
                        }
                        if (cat != null || pal != null || !otras.isEmpty()) {
                            return java.util.Optional.of(new BusquedaPedida(cat, pal, otras));
                        }
                    }
                } catch (RuntimeException e) {
                    // marca rota: se ignora
                }
            }
            ini = cruda.indexOf(INICIO_LISTAR, ini + INICIO_LISTAR.length());
        }
        return java.util.Optional.empty();
    }

    public static boolean contieneMarcaDeQuitar(String cruda) {
        return cruda != null && cruda.contains(INICIO_QUITAR);
    }

    public static boolean contieneMarcaDeCarrito(String cruda) {
        return cruda != null && CARRITO.matcher(cruda).find();
    }

    /** Los artículos que el cliente confirmó quitar (sin repetir, en orden). */
    public static List<Integer> leerQuitar(String cruda) {
        List<Integer> refs = new ArrayList<>();
        int ini = cruda == null ? -1 : cruda.indexOf(INICIO_QUITAR);
        while (ini >= 0) {
            int llave = llaveDespuesDeLaMarca(cruda, ini, INICIO_QUITAR);
            if (llave >= 0) {
                try {
                    JsonPlano.Leido leido = JsonPlano.leerDesde(cruda, llave);
                    if (leido.valor() instanceof Map<?, ?> m) {
                        Integer ref = entero(m.get("ref"));
                        if (ref != null && !refs.contains(ref)) {
                            refs.add(ref);
                        }
                    }
                } catch (RuntimeException e) {
                    // marca rota: se ignora
                }
            }
            ini = cruda.indexOf(INICIO_QUITAR, ini + INICIO_QUITAR.length());
        }
        return refs;
    }

    public static boolean contieneMarcaDeVaciar(String cruda) {
        return cruda != null && VACIAR.matcher(cruda).find();
    }

    /** Los artículos confirmados que dejó el modelo en una o varias marcas {@code ##ARTICULO{...}##} (las ilegibles se ignoran). */
    public static List<LineaSolicitada> leerArticulos(String cruda) {
        List<LineaSolicitada> lineas = new ArrayList<>();
        int ini = cruda == null ? -1 : cruda.indexOf(INICIO_ARTICULO);
        while (ini >= 0) {
            int llave = llaveDespuesDeLaMarca(cruda, ini, INICIO_ARTICULO);
            if (llave >= 0) {
                try {
                    // El modelo a veces junta varios artículos en UNA marca: como lista [{…},{…}] o como objetos seguidos {…},{…}.
                    int pos = llave;
                    while (pos < cruda.length()) {
                        JsonPlano.Leido leido = JsonPlano.leerDesde(cruda, pos);
                        agregarLineas(lineas, leido.valor());
                        pos = leido.fin();
                        while (pos < cruda.length() && (Character.isWhitespace(cruda.charAt(pos)) || cruda.charAt(pos) == ',')) {
                            pos++;
                        }
                        if (pos >= cruda.length() || cruda.charAt(pos) != '{') {
                            break;
                        }
                    }
                } catch (RuntimeException e) {
                    // marca rota: se ignora; el texto se limpia aparte
                }
            }
            ini = cruda.indexOf(INICIO_ARTICULO, ini + INICIO_ARTICULO.length());
        }
        return lineas;
    }

    private static void agregarLineas(List<LineaSolicitada> lineas, Object valor) {
        if (valor instanceof Map<?, ?> m) {
            if (m.get("articulos") instanceof List<?> l) {
                agregarLineas(lineas, l);
            } else {
                lineas.add(new LineaSolicitada(entero(m.get("ref")), entero(m.get("cantidad")), texto(m.get("nombre"))));
            }
        } else if (valor instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Map<?, ?>) {
                    agregarLineas(lineas, o);
                }
            }
        }
    }

    /** @throws MarcaDePedidoInvalidaException si la marca está rota */
    public static SolicitudDePedido leerPedido(String cruda) {
        int ini = cruda == null ? -1 : cruda.indexOf(INICIO_PEDIDO);
        if (ini < 0) {
            throw new MarcaDePedidoInvalidaException("No hay marca de pedido");
        }
        int llave = llaveDespuesDeLaMarca(cruda, ini, INICIO_PEDIDO);
        if (llave < 0) {
            throw new MarcaDePedidoInvalidaException("La marca no trae datos");
        }
        JsonPlano.Leido leido;
        try {
            leido = JsonPlano.leerDesde(cruda, llave);
        } catch (RuntimeException e) {
            throw new MarcaDePedidoInvalidaException("JSON de la marca inválido: " + e.getMessage());
        }
        if (!(leido.valor() instanceof Map<?, ?> m)) {
            throw new MarcaDePedidoInvalidaException("La marca no es un objeto");
        }
        return aSolicitud(m);
    }

    public static OptionalInt numeroDeCancelacion(String cruda) {
        if (cruda == null) {
            return OptionalInt.empty();
        }
        Matcher m = CANCELAR.matcher(cruda);
        if (!m.find()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(m.group(1)));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    public static boolean contieneMarcaDeCancelacion(String cruda) {
        return cruda != null && CANCELAR_CUALQUIERA.matcher(cruda).find();
    }

    /**
     * Quita {@code ##PEDIDO{...}##} (si el JSON está roto o sin cerrar, quita desde {@code ##PEDIDO} hasta el final:
     * es preferible perder texto a mostrar al cliente un JSON), {@code ##CANCELAR[..]##} y las «ref» del catálogo.
     */
    public static String limpiar(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto;
        for (String inicio : new String[]{INICIO_PEDIDO, INICIO_ARTICULO, INICIO_FOTO, INICIO_LISTAR, INICIO_QUITAR}) {
            int ini = t.indexOf(inicio);
            while (ini >= 0) {
                int fin = finDeLaMarca(t, ini, inicio);
                t = t.substring(0, ini) + (fin < 0 ? "" : t.substring(fin));
                ini = t.indexOf(inicio);
            }
        }
        t = VACIAR.matcher(t).replaceAll("");
        t = CARRITO.matcher(t).replaceAll("");
        t = CANCELAR_CUALQUIERA.matcher(t).replaceAll("");
        t = REF.matcher(t).replaceAll("");
        return t.replaceAll("[ \\t]{2,}", " ").trim();
    }

    /** La «{» tiene que venir inmediatamente después de ##PEDIDO (solo espacios en medio); si no, no es una marca válida. */
    private static int llaveDespuesDeLaMarca(String t, int ini, String inicio) {
        int i = ini + inicio.length();
        while (i < t.length() && Character.isWhitespace(t.charAt(i))) {
            i++;
        }
        return i < t.length() && (t.charAt(i) == '{' || t.charAt(i) == '[') ? i : -1;
    }

    private static int finDeLaMarca(String t, int ini, String inicio) {
        int llave = llaveDespuesDeLaMarca(t, ini, inicio);
        if (llave < 0) {
            // «##PEDIDO##» o «##PEDIDO» suelto: se quita solo la marca, nunca texto ajeno que venga después.
            int fin = ini + inicio.length();
            return t.startsWith("##", fin) ? fin + 2 : fin;
        }
        try {
            int fin = JsonPlano.leerDesde(t, llave).fin();
            int cierre = t.indexOf("##", fin);
            // Solo espacios entre el JSON y el «##» de cierre.
            if (cierre >= 0 && t.substring(fin, cierre).isBlank()) {
                return cierre + 2;
            }
            return fin;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static SolicitudDePedido aSolicitud(Map<?, ?> m) {
        List<LineaSolicitada> lineas = new ArrayList<>();
        Object arts = m.get("articulos");
        if (arts instanceof List<?> lista) {
            for (Object o : lista) {
                if (o instanceof Map<?, ?> a) {
                    lineas.add(new LineaSolicitada(entero(a.get("ref")), entero(a.get("cantidad"))));
                }
            }
        }
        return new SolicitudDePedido(lineas, texto(m.get("nombre")), booleano(m.get("telefonoDeWhatsapp")),
                texto(m.get("telefono")), texto(m.get("correo")), texto(m.get("recibe")), texto(m.get("direccion")),
                texto(m.get("lugar")), booleano(m.get("recogerEnLocal")), texto(m.get("observaciones")),
                booleano(m.get("irPagando")), booleano(m.get("usarDatosPrevios")), booleano(m.get("aceptaPrivacidad")),
                texto(m.get("segundoNombre")), texto(m.get("apellidoPaterno")), texto(m.get("apellidoMaterno")));
    }

    private static String texto(Object o) {
        if (o == null) {
            return null;
        }
        String t = (o instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(o)).trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean booleano(Object o) {
        if (o instanceof Boolean b) {
            return b;
        }
        return o instanceof String s && (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("si") || s.equalsIgnoreCase("sí"));
    }

    /** Solo un entero limpio: «1 o 2», «-7» o «[ref 5]» no valen (antes se quitaban los signos y salía 12 o 7). */
    private static Integer entero(Object o) {
        if (o instanceof Number n) {
            double d = n.doubleValue();
            return d == Math.rint(d) && d >= 0 && d < 1_000_000_000 ? (int) d : null;
        }
        if (o instanceof String s) {
            String t = s.trim();
            return t.matches("\\d{1,9}") ? Integer.valueOf(t) : null;
        }
        return null;
    }
}
