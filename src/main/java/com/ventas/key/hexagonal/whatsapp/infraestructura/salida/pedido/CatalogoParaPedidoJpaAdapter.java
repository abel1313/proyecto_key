package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.ventas.key.hexagonal.articulo.dominio.modelo.ArticuloAVender;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.OrdenDeLaLista;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CatalogoParaPedidoPort;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IVarianteImagenRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Lee el artículo de la base tal como está AHORA (precio, stock, habilitado, imagen). El precio es el que cobra la
 * tienda ({@code precioACobrar}: el normal, o el descuento solo si el dueño lo dejó activo en ese artículo).
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class CatalogoParaPedidoJpaAdapter implements CatalogoParaPedidoPort {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CatalogoParaPedidoJpaAdapter.class);

    private final IVarianteRepository variantes;
    private final IVarianteImagenRepository imagenes;

    public CatalogoParaPedidoJpaAdapter(IVarianteRepository variantes, IVarianteImagenRepository imagenes) {
        this.variantes = variantes;
        this.imagenes = imagenes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ArticuloParaPedido> articulo(int id) {
        return variantes.findById(id).map(this::aArticulo);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo> detalleDelArticulo(int id) {
        return variantes.findById(id).map(v -> {
            String descripcion = v.getDescripcion() != null && !v.getDescripcion().isBlank() ? v.getDescripcion()
                    : v.getProducto() == null ? null : v.getProducto().getDescripcion();
            return new com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo(v.getColor(), v.getTalla(), v.getPresentacion(),
                    v.getMarca(), descripcion);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ArticuloParaPedido> porCodigoDeBarras(String codigo) {
        if (codigo == null || codigo.isBlank() || codigo.length() > 40) {
            return Optional.empty();
        }
        String limpio = codigo.trim();
        java.util.List<String> intentos = limpio.endsWith("#") ? java.util.List.of(limpio, limpio.substring(0, limpio.length() - 1))
                : java.util.List.of(limpio, limpio + "#");
        for (String intento : intentos) {
            java.util.List<ArticuloParaPedido> todos = variantes.findByProductoCodigoBarrasCodigoBarras(intento).stream()
                    .map(this::aArticulo).filter(a -> a.habilitado() && !a.esCatalogoInterno()).toList();
            if (todos.size() == 1) {
                // Un solo artículo con ese código: se resuelve aunque hoy no se ofrezca (sin imagen, sin stock…): al agregarlo el sistema
                // le dice al cliente el motivo, en lugar de dejar que la conversación improvise.
                return Optional.of(todos.get(0));
            }
            if (todos.size() > 1) {
                java.util.List<ArticuloParaPedido> aVenta = sinRepetidos(todos.stream().filter(ArticuloParaPedido::seOfrece).toList());
                if (aVenta.size() == 1) {
                    return Optional.of(aVenta.get(0));
                }
                log.info("WhatsApp: el código de barras {} corresponde a {} artículos ({} a la venta): ambiguo; lo decide la conversación",
                        intento, todos.size(), aVenta.size());
                return Optional.empty();
            }
        }
        log.info("WhatsApp: el código de barras {} no corresponde a ningún artículo habilitado", limpio);
        return Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<ArticuloParaPedido> opcionesPorCodigoDeBarras(String codigo) {
        if (codigo == null || codigo.isBlank() || codigo.length() > 40) {
            return java.util.List.of();
        }
        String limpio = codigo.trim();
        java.util.List<String> intentos = limpio.endsWith("#") ? java.util.List.of(limpio, limpio.substring(0, limpio.length() - 1))
                : java.util.List.of(limpio, limpio + "#");
        for (String intento : intentos) {
            java.util.List<ArticuloParaPedido> todos = variantes.findByProductoCodigoBarrasCodigoBarras(intento).stream()
                    .map(this::aArticulo).filter(a -> a.habilitado() && !a.esCatalogoInterno()).toList();
            if (todos.isEmpty()) {
                continue;
            }
            java.util.List<ArticuloParaPedido> aVenta = sinRepetidos(todos.stream().filter(ArticuloParaPedido::seOfrece).toList());
            if (aVenta.size() > 1) {
                log.info("WhatsApp: el código de barras {} tiene {} opciones a la venta: el sistema pregunta cuál", intento, aVenta.size());
            }
            return aVenta.isEmpty() ? java.util.List.of(todos.get(0)) : aVenta;
        }
        // El cliente escribió el código sin el final («Z11-01» por «Z11-01-#»): se acepta solo si lo que empieza así es UN solo código.
        if (limpio.length() >= 5) {
            java.util.List<ArticuloParaPedido> parecidos = variantes.findByProductoCodigoBarrasCodigoBarrasStartingWith(limpio).stream()
                    .map(this::aArticulo).filter(a -> a.habilitado() && !a.esCatalogoInterno()).toList();
            if (!parecidos.isEmpty() && parecidos.stream().map(ArticuloParaPedido::codigoBarras).distinct().count() == 1) {
                java.util.List<ArticuloParaPedido> aVenta = sinRepetidos(parecidos.stream().filter(ArticuloParaPedido::seOfrece).toList());
                return aVenta.isEmpty() ? java.util.List.of(parecidos.get(0)) : aVenta;
            }
        }
        return java.util.List.of();
    }

    /**
     * Un artículo que se ofrece, con su nombre tal como lo ve el cliente. {@code igualA}: lo que comparten dos que el cliente ve idénticos.
     * {@code piezas}: de los idénticos se enseña el que tiene más.
     */
    private record Entrada(int id, String nombre, String igualA, int piezas) {
    }

    private static Entrada entrada(Variantes v) {
        String nombre = ArticuloAVender.nombreVisible(v.getProducto() == null ? null : v.getProducto().getNombre(), v.getTalla(), v.getColor());
        // El código de barras es del producto: mismo producto, mismo nombre a la vista y mismo precio = el mismo renglón repetido.
        String igualA = (v.getProducto() == null ? "" : v.getProducto().getId()) + "|"
                + com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.normalizar(nombre) + "|" + v.precioACobrar();
        return new Entrada(v.getId(), nombre, igualA, v.getStock());
    }

    /** R59: de los artículos que el cliente ve idénticos, el que tiene más piezas (con el mismo número, el más nuevo): {@code igualA} → id. */
    private static java.util.Map<String, Integer> elDeMasPiezas(java.util.List<Entrada> entradas) {
        java.util.Map<String, Entrada> mejor = new java.util.HashMap<>();
        for (Entrada e : entradas) {
            mejor.merge(e.igualA(), e, (a, b) -> b.piezas() > a.piezas() || b.piezas() == a.piezas() && b.id() > a.id() ? b : a);
        }
        java.util.Map<String, Integer> ids = new java.util.HashMap<>();
        mejor.forEach((k, e) -> ids.put(k, e.id()));
        return ids;
    }

    /** R59: los del mismo código que el cliente vería idénticos (mismo nombre y mismo precio) quedan en uno, el que tiene más piezas. */
    private static java.util.List<ArticuloParaPedido> sinRepetidos(java.util.List<ArticuloParaPedido> delMismoCodigo) {
        java.util.Map<String, ArticuloParaPedido> mejor = new java.util.LinkedHashMap<>();
        for (ArticuloParaPedido a : delMismoCodigo) {
            mejor.merge(com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.normalizar(a.nombre()) + "|" + a.precioACobrar(), a,
                    (x, y) -> y.stock() > x.stock() ? y : x);
        }
        return java.util.List.copyOf(mejor.values());
    }

    /** El listado de lo que se ofrece se guarda 2 minutos: la búsqueda no lee toda la tienda en cada mensaje. Cada resultado se vuelve a validar contra la base. */
    private static final long VIGENCIA_DEL_LISTADO_MS = 120_000;
    private volatile java.util.List<Entrada> listado = java.util.List.of();
    private volatile long listadoCargadoEn = 0;

    private java.util.List<Entrada> ofrecidas() {
        long ahora = System.currentTimeMillis();
        if (listadoCargadoEn == 0 || ahora - listadoCargadoEn > VIGENCIA_DEL_LISTADO_MS) {
            listado = variantes.ofrecidasParaBuscarPorNombre().stream().map(CatalogoParaPedidoJpaAdapter::entrada).toList();
            listadoCargadoEn = ahora;
        }
        return listado;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<ArticuloParaPedido> buscarPorNombre(String termino, int max) {
        if (termino == null || termino.isBlank() || termino.length() > 80) {
            return java.util.List.of();
        }
        record Puntuado(Entrada e, double p) {
        }
        java.util.List<Entrada> ofrecidas = ofrecidas();
        java.util.List<Puntuado> coinciden = ofrecidas.stream()
                .map(e -> new Puntuado(e, com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(termino, e.nombre())))
                .filter(x -> x.p() >= com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.MINIMO)
                .sorted(java.util.Comparator.comparingDouble(Puntuado::p).reversed().thenComparing(x -> -x.e().id()))
                .toList();
        if (coinciden.isEmpty()) {
            return java.util.List.of();
        }
        double mejor = coinciden.get(0).p();
        // R59: dos artículos que el cliente vería idénticos (mismo nombre, precio y código) cuentan como uno.
        java.util.Map<String, Integer> elQueSeEnsena = elDeMasPiezas(ofrecidas);
        return coinciden.stream().filter(x -> x.p() >= mejor - 0.05).map(x -> elQueSeEnsena.get(x.e().igualA())).distinct().limit(Math.max(1, max))
                .map(this::articulo).flatMap(Optional::stream).filter(ArticuloParaPedido::seOfrece).toList();
    }

    private volatile java.util.List<Entrada> noOfrecidas = java.util.List.of();
    private volatile long noOfrecidasCargadasEn = 0;

    private java.util.List<Entrada> noOfrecidas() {
        long ahora = System.currentTimeMillis();
        if (noOfrecidasCargadasEn == 0 || ahora - noOfrecidasCargadasEn > VIGENCIA_DEL_LISTADO_MS) {
            noOfrecidas = variantes.existentesQueNoSeOfrecen().stream().map(CatalogoParaPedidoJpaAdapter::entrada).toList();
            noOfrecidasCargadasEn = ahora;
        }
        return noOfrecidas;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<String> nombresQueExistenPeroNoSeOfrecen(String termino) {
        if (termino == null || termino.isBlank() || termino.length() > 80) {
            return java.util.List.of();
        }
        try {
            // Coincidencia clara en los dos sentidos: «carro» solo no es «carro volante»; «carro volante» sí.
            return noOfrecidas().stream()
                    .filter(e -> com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(termino, e.nombre())
                            >= com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.MINIMO
                            && com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(e.nombre(), termino)
                            >= com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.MINIMO)
                    .map(Entrada::nombre).limit(3).toList();
        } catch (RuntimeException e) {
            return java.util.List.of();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<String> categoriasDisponibles() {
        return leerCategorias();
    }

    /** Lo mismo, para usarlo dentro de esta clase: quien llama ya trae su transacción de lectura. */
    private java.util.List<String> leerCategorias() {
        try {
            return variantes.findCategoriasDisponiblesPublico().stream().filter(c -> c != null && !c.isBlank()).map(String::toUpperCase).distinct().toList();
        } catch (RuntimeException e) {
            return java.util.List.of();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<ArticuloParaPedido> buscarParaVer(String categoria, String palabra, int desde, int max) {
        // A2: «palabra» puede traer varias palabras relacionadas separadas por «|»: sirve cualquiera (máx. 8)
        java.util.List<String> terminos = palabra == null ? java.util.List.of() : java.util.Arrays.stream(palabra.split("\\|"))
                .map(String::trim).filter(t -> t.length() >= 3 && t.length() <= 80).limit(8).toList();
        boolean hayPalabra = !terminos.isEmpty();
        if (categoria == null && !hayPalabra) {
            return java.util.List.of();
        }
        java.util.List<Entrada> ofrecidas = ofrecidas();
        java.util.Set<Integer> seOfrecen = new java.util.HashSet<>();
        ofrecidas.forEach(e -> seOfrecen.add(e.id()));
        // R59: «niño» (o «niña», «bebé») solo dice para quién es: no se busca en los nombres, se enseña lo de la categoría (la que dijo la IA o la
        // que se llama como lo que pidió, «juguetes para niño»).
        boolean soloParaQuien = hayPalabra && terminos.stream().allMatch(OrdenDeLaLista::soloDiceParaQuien);
        String seLlamaAsi = categoria == null ? categoriaQueSeLlamaAsi(terminos) : null;
        if (soloParaQuien && categoria == null) {
            categoria = seLlamaAsi;
        }
        soloParaQuien = soloParaQuien && categoria != null;
        java.util.Set<Integer> enCategoria = categoria == null ? null : idsDeLaCategoria(categoria);
        java.util.LinkedHashSet<Integer> ids = new java.util.LinkedHashSet<>();
        if (hayPalabra && !soloParaQuien) {
            if (enCategoria == null && seLlamaAsi != null) {
                // R59: «bolsa»: primero lo de la categoría BOLSA y después lo demás que la nombre.
                java.util.Set<Integer> primero = idsDeLaCategoria(seLlamaAsi);
                for (String t : terminos) {
                    agregarPorPalabra(ids, ofrecidas, seOfrecen, t, primero);
                }
            }
            for (String t : terminos) {
                agregarPorPalabra(ids, ofrecidas, seOfrecen, t, enCategoria);
            }
        } else {
            enCategoria.stream().filter(seOfrecen::contains).sorted(java.util.Comparator.reverseOrder()).forEach(ids::add);
            if (soloParaQuien) {
                // R71: para un niño, primero carros, motos, hot wheels… y después lo demás de la categoría (nada se quita, solo cambia el orden).
                java.util.Set<Integer> primero = new java.util.HashSet<>();
                ofrecidas.stream().filter(e -> OrdenDeLaLista.sueleSerPara(palabra, e.nombre())).forEach(e -> primero.add(e.id()));
                java.util.List<Integer> enOrden = ids.stream().sorted(java.util.Comparator.comparing(id -> primero.contains(id) ? 0 : 1)).toList();
                ids.clear();
                ids.addAll(enOrden);
            }
        }
        // R71: pidió «juguetes» y la IA no dijo la categoría: con pocos que se llamen así, se completa con lo demás de JUGUETES.
        if (enCategoria == null && seLlamaAsi != null && ids.size() < MINIMO_DE_LA_LISTA
                && terminos.stream().anyMatch(t -> com.ventas.key.hexagonal.whatsapp.dominio.modelo.CategoriasDeLaTienda.esLaMisma(
                        com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(t).texto(), seLlamaAsi))) {
            idsDeLaCategoria(seLlamaAsi).stream().filter(seOfrecen::contains).sorted(java.util.Comparator.reverseOrder()).forEach(ids::add);
        }
        // F7 (2026-12-10, QA: «¿tendrás bolsas?» mostraba 1 artículo y había 17 con «bolsa» en el nombre): la categoría trae pocos (los
        // artículos de «bolsa» viven en otras categorías, p. ej. carteras). Si dentro de la categoría salen menos de 5, se completa con lo que
        // se llame o describa igual en TODO lo que se ofrece (misma palabra, mismo filtro: stock, foto, habilitado). Primero lo de la categoría.
        java.util.List<String> anclas = hayPalabra ? terminos
                : categoria != null && categoria.trim().length() >= 3 ? java.util.List.of(categoria.trim()) : java.util.List.of();
        if (enCategoria != null && !soloParaQuien && ids.size() < MINIMO_DE_LA_LISTA) {
            for (String ancla : anclas) {
                agregarPorPalabra(ids, ofrecidas, seOfrecen, ancla, null);
            }
        }
        // R59: los que el cliente vería idénticos (mismo nombre, precio y código) salen en un solo renglón, y lo que dice ser para niña no se
        // enseña a quien pidió para niño (ni al revés). Se quitan ANTES de cortar la página, así «ver más» sigue donde se quedó.
        java.util.Map<Integer, Entrada> porId = new java.util.HashMap<>();
        ofrecidas.forEach(e -> porId.put(e.id(), e));
        java.util.Map<String, Integer> elQueSeEnsena = elDeMasPiezas(ofrecidas);
        return ids.stream()
                .filter(id -> !hayPalabra || !OrdenDeLaLista.esParaElOtro(palabra, porId.get(id).nombre()))
                .map(id -> elQueSeEnsena.get(porId.get(id).igualA())).distinct()
                .skip(Math.max(0, desde)).limit(Math.max(1, max))
                .map(this::articulo).flatMap(Optional::stream).filter(ArticuloParaPedido::seOfrece).toList();
    }

    /** Lo que tiene la categoría y las que son la misma escritas distinto (R71: «BOLSA» y «BOLSAS», «JUGUETES» y «JUGETES»). */
    private java.util.Set<Integer> idsDeLaCategoria(String categoria) {
        java.util.LinkedHashSet<String> lasMismas = new java.util.LinkedHashSet<>();
        lasMismas.add(categoria);
        leerCategorias().stream().filter(c -> !c.equalsIgnoreCase(categoria)
                && com.ventas.key.hexagonal.whatsapp.dominio.modelo.CategoriasDeLaTienda.esLaMisma(c, categoria)).forEach(lasMismas::add);
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (String c : lasMismas) {
            for (Variantes v : variantes.buscarParaChatbotPorCategoria(0, '1', c, org.springframework.data.domain.PageRequest.of(0, 1000))) {
                ids.add(v.getId());
            }
        }
        return ids;
    }

    /** R59: la categoría de la tienda que se llama como lo que pidió («bolsas» → BOLSA, «juguete niño» → JUGUETE); null si ninguna. */
    private String categoriaQueSeLlamaAsi(java.util.List<String> terminos) {
        java.util.List<String> disponibles = terminos.isEmpty() ? java.util.List.of() : leerCategorias();
        for (String t : terminos) {
            for (String w : com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.normalizar(t).split(" ")) {
                for (String c : disponibles) {
                    if (w.length() >= 4 && (com.ventas.key.hexagonal.whatsapp.dominio.modelo.CategoriasDeLaTienda.esLaMisma(w, c)
                            || com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(w, c) >= 1.0
                            && com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(c, w) >= 1.0)) {
                        return c;
                    }
                }
            }
        }
        return null;
    }

    /** F7: con menos artículos que estos en la categoría, la lista se completa buscando la misma palabra en todo lo que se ofrece. */
    private static final int MINIMO_DE_LA_LISTA = 5;

    /**
     * Suma a {@code ids} los artículos que se ofrecen y coinciden con la palabra: 1) por NOMBRE (tolerante a errores de dedo) y 2) por
     * descripción, marca, color o presentación. {@code soloEn} = limitar a esos ids (la categoría); null = todo lo que se ofrece.
     */
    private void agregarPorPalabra(java.util.LinkedHashSet<Integer> ids, java.util.List<Entrada> ofrecidas, java.util.Set<Integer> seOfrecen,
                                   String palabra, java.util.Set<Integer> soloEn) {
        record Puntuado(int id, double p, boolean seLlamaAsi) {
        }
        ofrecidas.stream()
                .filter(e -> soloEn == null || soloEn.contains(e.id()))
                .map(e -> new Puntuado(e.id(), com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(palabra, e.nombre()),
                        OrdenDeLaLista.empiezaConEso(palabra, e.nombre())))
                .filter(x -> x.p() >= com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.MINIMO)
                // R59: «BOLSA GUESS» antes que «ESCURRIDOR BOLSA»
                .sorted(java.util.Comparator.comparingDouble(Puntuado::p).reversed().thenComparing(x -> x.seLlamaAsi() ? 0 : 1).thenComparing(x -> -x.id()))
                .forEach(x -> ids.add(x.id()));
        if (!agregarPorTexto(ids, seOfrecen, palabra.trim(), soloEn)) {
            // R58 (2026-12-26): «shorts» no está escrito así en ningún lado y «short» sí: se prueba en singular.
            for (String singular : com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.sinPlural(palabra)) {
                if (agregarPorTexto(ids, seOfrecen, singular, soloEn)) {
                    break;
                }
            }
        }
    }

    /** Suma los que coinciden por descripción, marca, color o presentación; dice si encontró alguno que se ofrece. */
    private boolean agregarPorTexto(java.util.LinkedHashSet<Integer> ids, java.util.Set<Integer> seOfrecen, String palabra,
                                    java.util.Set<Integer> soloEn) {
        boolean alguno = false;
        for (Variantes v : variantes.buscarCoincidenciasParaChatbot(palabra, false, org.springframework.data.domain.PageRequest.of(0, 200))) {
            if ((soloEn == null || soloEn.contains(v.getId())) && seOfrecen.contains(v.getId())) {
                ids.add(v.getId());
                alguno = true;
            }
        }
        return alguno;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean productoSeOfrece(int productoId) {
        return variantes.findByProductoId(productoId).stream().map(this::aArticulo).anyMatch(ArticuloParaPedido::seOfrece);
    }

    private ArticuloParaPedido aArticulo(Variantes v) {
        {
            Producto p = v.getProducto();
            boolean habilitado = p != null && p.getHabilitado() == '1' && v.getHabilitado() == '1';
            int stockProducto = p != null && p.getStock() != null ? p.getStock() : 0;
            Double precio = v.precioACobrar();
            return new ArticuloParaPedido(v.getId(),
                    ArticuloAVender.nombreVisible(p == null ? null : p.getNombre(), v.getTalla(), v.getColor()),
                    precio == null ? 0.0 : precio, Math.max(0, Math.min(v.getStock(), stockProducto)), habilitado,
                    p == null || Boolean.TRUE.equals(p.getEsCatalogoInterno()), imagenes.existsByVarianteId(v.getId()),
                    p == null || p.getCodigoBarras() == null ? null : p.getCodigoBarras().getCodigoBarras(),
                    // El bot muestra UN solo precio, el que el sistema ya tiene establecido (decisión del dueño, 2026-12-02): el descuento propio del artículo
                    // lo pone el admin en el front y lo vende la tienda; aquí no se tacha ni se presenta como rebaja. Solo la campaña activa lleva tachado.
                    null);
        }
    }
}
