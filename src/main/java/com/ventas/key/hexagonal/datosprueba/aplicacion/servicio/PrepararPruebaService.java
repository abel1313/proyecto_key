package com.ventas.key.hexagonal.datosprueba.aplicacion.servicio;

import com.ventas.key.hexagonal.datosprueba.dominio.excepcion.AmbienteNoPermitidoException;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.AccionDePantalla;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.ArticuloDePrueba;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.ArticuloGuardado;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.CatalogoAleatorio;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.CatalogoPreparado;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.CompraConCodigo;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.DatosDelModelo;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.EscenarioDePrueba;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.EscenarioPreparado;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.LineaDePedido;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.ModeloDePrueba;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.NombresDePrueba;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.PedidoPreparado;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.PruebaQuitada;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.entrada.PrepararPruebaCasoUso;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.AmbientePort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.CatalogoPruebaPort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.ClavesPruebaPort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.CuentasPruebaPort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.EscenariosPruebaPort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.PedidosPruebaPort;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.RifasPruebaPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.time.LocalDate;
import java.util.List;

/**
 * [Hexagonal: Application Service] [Clean: Use Cases]
 *
 * <p>R16 (2026-10-13): cada prueba que necesita pedidos se prepara con un boton. Se crea un articulo
 * de prueba propio (marca "Prueba QA", stock 30) y los pedidos salen de los mismos servicios que la
 * pantalla (R8). Solo en la base de QA (R1).
 *
 * <p>R18 (2026-10-13, pedido del dueño: "dar de alta lo que se necesita para las pruebas"): también
 * los modelos y artículos que pide cada prueba (Art-A, Art-200, M-OFF, un modelo agotado...), con el
 * generador del catálogo de prueba y dejados en el estado que pide la prueba. R19: "Preparar todas".
 *
 * <p>R20 (pedido del dueño: "en la venta se pone el nombre exacto de la prueba para que coincida en todos
 * lados"): el cliente de cada pedido se llama como la prueba y la clave ("Prueba 24 K4") y los modelos
 * como el documento ("QA Prueba 17 Art-A"); los nombres salen de {@link NombresDePrueba}.
 *
 * <p>R21 (pedido del dueño: "si sale mal, en el mismo código eliminar lo que se metió y volverlo a meter
 * para reiniciar la prueba"): preparar una prueba primero quita lo de la vez anterior. Los pedidos se
 * cancelan con el servicio real (el stock regresa) y los modelos y artículos se dan de baja; nada se borra,
 * como en el resto del sistema (hay historial y 13 tablas que apuntan a un artículo).
 *
 * <p>R23 (2026-10-14, pedido del dueño: "el código para dar de alta todas las pruebas que vamos a hacer, para
 * poder hacerlas tal cual"): además de catálogo y pedidos, una prueba puede llevar una rifa de prueba, un código
 * de "Agregar mi compra" o un usuario de prueba con un rol limitado. Al reiniciar, las rifas y el usuario se
 * desactivan (nunca se borran).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrepararPruebaService implements PrepararPruebaCasoUso {

    private static final double PRECIO = 150.0;
    private static final int STOCK = 30;

    private final AmbientePort ambiente;
    private final CatalogoPruebaPort catalogo;
    private final PedidosPruebaPort pedidos;
    private final EscenariosPruebaPort escenarios;
    private final RifasPruebaPort rifas;
    private final CuentasPruebaPort cuentas;
    private final ClavesPruebaPort claves;

    @Override
    public List<EscenarioDePrueba> disponibles() {
        return Arrays.asList(EscenarioDePrueba.values());
    }

    @Override
    public EscenarioPreparado preparar(String prueba, int usuarioId) {
        EscenarioDePrueba escenario = EscenarioDePrueba.de(prueba);
        exigirBaseDePruebas();
        EscenarioPreparado listo = reiniciar(escenario, usuarioId);
        escenarios.limpiarCache();
        return listo;
    }

    @Override
    public List<EscenarioPreparado> prepararTodas(int usuarioId) {
        exigirBaseDePruebas();
        List<EscenarioPreparado> todas = new ArrayList<>();
        for (EscenarioDePrueba escenario : EscenarioDePrueba.values()) {
            try {
                todas.add(reiniciar(escenario, usuarioId));
            } catch (RuntimeException e) {
                // R19: una que falla no detiene a las demás; se reporta con su motivo.
                log.warn("Prueba {} no se pudo preparar: {}", escenario.prueba(), e.getMessage(), e);
                todas.add(EscenarioPreparado.conError(escenario, e.getMessage()));
            }
        }
        escenarios.limpiarCache();
        return todas;
    }

    @Override
    public PruebaQuitada quitar(String prueba) {
        EscenarioDePrueba escenario = EscenarioDePrueba.de(prueba);
        exigirBaseDePruebas();
        PruebaQuitada quitada = quitarLoAnterior(escenario);
        escenarios.limpiarCache();
        return quitada;
    }

    @Override
    public List<PruebaQuitada> quitarTodas() {
        exigirBaseDePruebas();
        List<PruebaQuitada> todas = new ArrayList<>();
        for (EscenarioDePrueba escenario : EscenarioDePrueba.values()) {
            try {
                todas.add(quitarLoAnterior(escenario));
            } catch (RuntimeException e) {
                log.warn("Prueba {} no se pudo quitar: {}", escenario.prueba(), e.getMessage(), e);
                todas.add(PruebaQuitada.conError(escenario, e.getMessage()));
            }
        }
        escenarios.limpiarCache();
        return todas;
    }

    private void exigirBaseDePruebas() {
        String base = ambiente.nombreDeLaBase();
        if (!AmbientePort.BASE_DE_PRUEBAS.equals(base)) {
            throw new AmbienteNoPermitidoException(base);
        }
    }

    /** R21: quita lo de la vez anterior y vuelve a crear la prueba. */
    private EscenarioPreparado reiniciar(EscenarioDePrueba escenario, int usuarioId) {
        PruebaQuitada quitada = quitarLoAnterior(escenario);
        return armar(escenario, usuarioId).conQueSeQuito(quitada.resumen());
    }

    /**
     * Cancela los pedidos de la prueba (primero: al cancelar regresa el stock a los artículos que todavía
     * existen) y da de baja sus modelos. Un pedido que no se puede cancelar no detiene a los demás.
     */
    private PruebaQuitada quitarLoAnterior(EscenarioDePrueba escenario) {
        // Primero las rifas: al desactivarlas regresa al artículo la pieza apartada del premio, antes de darlo de baja.
        int otros = rifas.quitarRifasDeLaPrueba(escenario.prueba());
        int cancelados = 0;
        int sinCancelar = 0;
        for (int pedidoId : escenarios.pedidosDeLaPrueba(escenario.prueba())) {
            try {
                escenarios.cancelar(pedidoId);
                cancelados++;
            } catch (RuntimeException e) {
                sinCancelar++;
                log.warn("Prueba {}: no se pudo cancelar el pedido {}: {}", escenario.prueba(), pedidoId, e.getMessage());
            }
        }
        int modelos = escenarios.darDeBajaCatalogoDeLaPrueba(escenario.prueba());
        otros += cuentas.quitarUsuarioDeLaPrueba(escenario.prueba());
        otros += escenarios.quitarCampanasDeLaPrueba(escenario.prueba());
        // Solo la 35 da de alta claves: así las demás pruebas no dependen de la tabla api_key.
        if (escenario == EscenarioDePrueba.P35) {
            otros += claves.quitarClavesDeLaPrueba(escenario.prueba());
        }
        PruebaQuitada quitada = new PruebaQuitada(escenario.prueba(), escenario.titulo(), cancelados, sinCancelar, modelos, otros, null);
        log.info("Prueba {} quitada: {} pedidos cancelados, {} sin cancelar, {} modelos dados de baja, {} rifas o usuarios desactivados",
                escenario.prueba(), cancelados, sinCancelar, modelos, otros);
        return quitada;
    }

    private EscenarioPreparado armar(EscenarioDePrueba escenario, int usuarioId) {
        EscenarioPreparado listo = switch (escenario) {
            case P12 -> prueba12(usuarioId);
            case P14 -> prueba14();
            case P15 -> prueba15();
            case P16 -> prueba16(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P17 -> prueba17();
            case P18 -> prueba18();
            case P19 -> prueba19(usuarioId);
            case P20 -> prueba20(lineaDeUnArticuloNuevo(escenario));
            case P21 -> prueba21(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P22 -> prueba22(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P24 -> prueba24(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P26 -> prueba26(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P27 -> prueba27(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P28 -> prueba28(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P29 -> prueba29(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P30 -> prueba30(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P31 -> prueba31(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P32 -> prueba32(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P33 -> prueba33(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P34 -> prueba34(lineaDeUnArticuloNuevo(escenario), usuarioId);
            case P35 -> prueba35(usuarioId);
            case FL -> pruebaFletes(usuarioId);
        };
        log.info("Prueba {} preparada: pedidos {} catálogo {}", escenario.prueba(), listo.pedidos(), listo.catalogo());
        return listo;
    }

    // ── Pruebas que necesitan catálogo (R18) ───────────────────────────────────

    /** 12.6 y 12.7: Art-200 ($200) para Venta directa, y una venta de contado y un Ir pagando con abono para los tickets. */
    /**
     * Prueba F (fletes): 6 productos de $120 con stock 10 — A, B y C con su flete guardado en «Calcular precio» ($20, $15 y $10 por pieza), D, E y F sin
     * flete guardado —, una campaña APAGADA con los 6 (para probar «Traer los productos de una campaña») y dos ventas anteriores del producto A
     * (2 y 3 piezas) que quedan «sin viaje», para probar «Ligar ventas anteriores» y deshacer ligas. El viaje lo crea la persona: es lo que se prueba.
     */
    private EscenarioPreparado pruebaFletes(int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.FL;
        String[] nombres = {"Con flete A", "Con flete B", "Con flete C", "Sin flete D", "Sin flete E", "Sin flete F"};
        double[] fletes = {20.0, 15.0, 10.0, 0.0, 0.0, 0.0};
        List<ArticuloGuardado> articulos = new java.util.ArrayList<>();
        List<CatalogoPreparado> datos = new java.util.ArrayList<>();
        for (int i = 0; i < nombres.length; i++) {
            ArticuloGuardado a = modeloNuevo(e, nombres[i], i, 120.0, List.of(new ArticuloDePrueba("M", "Negro", 10))).get(0);
            articulos.add(a);
            if (fletes[i] > 0) {
                escenarios.fleteGuardado(a.id(), 60.0, fletes[i]);
            }
            datos.add(dato(nombres[i].substring(nombres[i].length() - 1), CatalogoPreparado.MODELO, a,
                    fletes[i] > 0 ? "Producto con flete guardado de $" + (int) fletes[i] + " por pieza (costo $60)" : "Producto SIN flete guardado (costo $60 del catálogo)"));
        }
        ArticuloGuardado a = articulos.get(0);
        // Dos ventas ANTERIORES a cualquier viaje: quedan «sin viaje» y se pueden ligar a mano.
        int v1 = escenarios.ventaDirecta("NORMAL", e.prueba(), "V1", usuarioId, List.of(new LineaDePedido(a.id(), 2, a.precio())), null, true);
        int v2 = escenarios.ventaDirecta("NORMAL", e.prueba(), "V2", usuarioId, List.of(new LineaDePedido(a.id(), 3, a.precio())), null, true);
        String nombreCampana = NombresDePrueba.prefijoModelos(e.prueba()) + "Campaña de fletes";
        escenarios.campanaDePrueba(nombreCampana, articulos.stream().map(ArticuloGuardado::id).toList(), 99.0);
        datos.add(CatalogoPreparado.otro("Campaña", CatalogoPreparado.CAMPANA, nombreCampana, nombreCampana,
                "Campaña APAGADA con los 6 productos (no toca la campaña real): para «Traer los productos de una campaña» en Fletes"));
        escenarios.limpiarCache();
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "V1", v1, "🛒 Venta de 2 piezas de «Con flete A», anterior a cualquier viaje (se liga a mano)"),
                pedido(e, "V2", v2, "🛒 Venta de 3 piezas de «Con flete A», anterior a cualquier viaje (se liga a mano)")),
                datos,
                "Catálogo → Fletes → Nuevo viaje: en «Traer los productos de una campaña» elige «" + nombreCampana + "» y pulsa Traer: A, B y C llegan con su flete "
                        + "guardado y D, E y F con «sin flete guardado». Prueba «Llenar el flete que falta». Luego guarda el viaje y, con «Ligar ventas anteriores» "
                        + "sobre «Con flete A», liga las ventas «Prueba F V1» y «Prueba F V2».", null);
    }

    private EscenarioPreparado prueba12(int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P12;
        ArticuloGuardado art200 = modeloNuevo(e, "Art-200", 0, 200.0, List.of(new ArticuloDePrueba("M", "Negro", 12))).get(0);
        LineaDePedido linea = new LineaDePedido(art200.id(), 1, art200.precio());
        int t1 = escenarios.ventaDirecta("NORMAL", e.prueba(), "T1", usuarioId, List.of(linea), null, true);
        int t2 = escenarios.ventaDirecta("FIADO", e.prueba(), "T2", usuarioId, List.of(linea), null, true);
        pedidos.abonar(t2, 50.0, usuarioId);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "T1", t1, "🛒 Venta de contado de Art-200, ya cobrada: su ticket (12.7 paso 1)"),
                pedido(e, "T2", t2, "💳 Ir pagando de Art-200 con un abono de $50: ticket de abono (12.7 paso 2)")),
                List.of(dato("Art-200", CatalogoPreparado.ARTICULO, art200, "Artículo de $200 con stock 10, para Venta directa (12.6)")),
                "12.6: en Venta directa escribe \"Art-200\". 12.7: en Mis pedidos escribe \"Prueba 12\" e imprime el ticket de T1 y de T2 desde su tarjeta (🖨).",
                null);
    }

    /** 14-QA: un modelo con stock 3 y un artículo con stock 1 con foto: 🧩 Productos dice "Puedes crear: 2". */
    private EscenarioPreparado prueba14() {
        EscenarioDePrueba e = EscenarioDePrueba.P14;
        ArticuloGuardado a = modeloNuevo(e, "Productos", 0, 150.0, List.of(new ArticuloDePrueba("M", "Negro", 1))).get(0);
        escenarios.stockDelModelo(a.id(), 3);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(),
                List.of(dato("M3", CatalogoPreparado.MODELO, a, "Producto con stock 3 y un artículo con stock 1 con foto")),
                "Catálogo → 🔍 Productos → escribe \"QA Prueba 14\" → 🧩 Artículos. Sigue la 14-QA desde el paso 1.", null);
    }

    /**
     * 15 paso 3 y 4: un artículo habilitado con 4 y uno viejo deshabilitado con 3, en un modelo con stock
     * 5 (al habilitarlo baja a 1) y en otro con stock 10 (se queda con sus 3). De categorías distintas (2b y 2c).
     */
    private EscenarioPreparado prueba15() {
        EscenarioDePrueba e = EscenarioDePrueba.P15;
        List<ArticuloGuardado> m5 = modeloNuevo(e, "M5", 0, 150.0,
                List.of(new ArticuloDePrueba("CH", "Negro", 4), new ArticuloDePrueba("M", "Negro", 3)));
        escenarios.articuloDeshabilitadoConStock(m5.get(1).id(), 3);
        escenarios.stockDelModelo(m5.get(0).id(), 5);
        List<ArticuloGuardado> m10 = modeloNuevo(e, "M10", 1, 150.0,
                List.of(new ArticuloDePrueba("CH", "Negro", 4), new ArticuloDePrueba("M", "Negro", 3)));
        escenarios.articuloDeshabilitadoConStock(m10.get(1).id(), 3);
        escenarios.stockDelModelo(m10.get(0).id(), 10);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(), List.of(
                dato("M5", CatalogoPreparado.MODELO, m5.get(0), "Producto con stock 5: talla CH habilitada con 4"),
                dato("M5-baja", CatalogoPreparado.ARTICULO, m5.get(1), "Talla M deshabilitada que guarda 3 (al habilitarla debe quedar en 1)"),
                dato("M10", CatalogoPreparado.MODELO, m10.get(0), "Producto con stock 10 y otra categoría: talla CH habilitada con 4"),
                dato("M10-baja", CatalogoPreparado.ARTICULO, m10.get(1), "Talla M deshabilitada que guarda 3 (al habilitarla se queda con 3)")),
                "Paso 3: Tienda → filtro No habilitadas → escribe \"QA Prueba 15\". Pasos 2b y 2c: Agregar artículo con \"QA Prueba 15 M5\" y \"QA Prueba 15 M10\".", null);
    }

    /**
     * 17: un modelo con 3 artículos habilitados con stock y uno deshabilitado con stock (filtros), Art-A
     * de $100, uno de $130 que se vende al descuento de $100 (precio mín/máx) y uno con stock 1 (Venta directa).
     */
    private EscenarioPreparado prueba17() {
        EscenarioDePrueba e = EscenarioDePrueba.P17;
        List<ArticuloGuardado> filtros = modeloNuevo(e, "Filtros", 0, 150.0, List.of(
                new ArticuloDePrueba("CH", "Negro", 5), new ArticuloDePrueba("M", "Negro", 5),
                new ArticuloDePrueba("G", "Negro", 5), new ArticuloDePrueba("XL", "Negro", 5)));
        escenarios.articuloDeshabilitadoConStock(filtros.get(3).id(), 5);
        ArticuloGuardado artA = modeloNuevo(e, "Art-A", 0, 100.0, List.of(new ArticuloDePrueba("M", "Negro", 10))).get(0);
        ArticuloGuardado descuento = modeloNuevo(e, "Descuento", 0, 130.0, List.of(new ArticuloDePrueba("M", "Negro", 10))).get(0);
        escenarios.precioDelArticulo(descuento.id(), 130.0, 100.0, true);
        ArticuloGuardado stock1 = modeloNuevo(e, "Stock-1", 0, 120.0, List.of(new ArticuloDePrueba("M", "Negro", 1))).get(0);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(), List.of(
                dato("Filtros", CatalogoPreparado.MODELO, filtros.get(0), "Tallas CH, M y G habilitadas con 5; XL deshabilitada (borde rojo) con 5"),
                dato("Art-A", CatalogoPreparado.ARTICULO, artA, "Artículo de $100 con stock 10"),
                dato("Descuento", CatalogoPreparado.ARTICULO, descuento, "Artículo de $130 que se vende al descuento: la tarjeta dice $100"),
                dato("Stock-1", CatalogoPreparado.ARTICULO, stock1, "Artículo con stock 1, para Venta directa (17.3)"),
                usuarioDePrueba(e, List.of("tienda/buscar"), List.of(new AccionDePantalla("tienda/buscar", "filtro-con-stock")),
                        "Rol con Tienda → Buscar y el filtro \"Con stock\", sin nada de Catálogo (17.11)")),
                "17.1: Tienda → escribe \"QA Prueba 17 Filtros\". 17.2: precio $100 → salen Art-A y Descuento. 17.3: Venta directa → \"Stock-1\". "
                        + "17.11: Sistema → Usuarios → \"qa.prueba17\" → Resetear contraseña y entra con ese usuario.", null);
    }

    /** 18: M-OFF (modelo deshabilitado) y M-0 (habilitado, todo su stock repartido: libre 0). */
    private EscenarioPreparado prueba18() {
        EscenarioDePrueba e = EscenarioDePrueba.P18;
        ArticuloGuardado off = modeloNuevo(e, "M-OFF", 0, 150.0, List.of(new ArticuloDePrueba("M", "Negro", 2))).get(0);
        escenarios.habilitarModelo(off.id(), false);
        ArticuloGuardado cero = modeloNuevo(e, "M-0", 0, 150.0, List.of(new ArticuloDePrueba("M", "Negro", 4))).get(0);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(), List.of(
                dato("M-OFF", CatalogoPreparado.MODELO, off, "Producto deshabilitado (su artículo sigue habilitado)"),
                dato("M-0", CatalogoPreparado.MODELO, cero, "Producto habilitado con stock 4, todo repartido en su artículo: libre 0"),
                usuarioDePrueba(e, List.of("tienda/venta"), List.of(new AccionDePantalla("tienda/venta", "ver-todos-los-modelos")),
                        "Rol con 🧩 Agregar artículo y \"Ver todos los productos\", sin \"Habilitar\" de Productos (18.1 paso 3 y 18.2 paso 6)")),
                "Catálogo → 🧩 Agregar artículo → escribe \"QA Prueba 18 M-OFF\" y \"QA Prueba 18 M-0\". Sigue la 18.1. "
                        + "Para los pasos con otro rol: Sistema → Usuarios → \"qa.prueba18\" → Resetear contraseña.", null);
    }

    /**
     * 19 (errores con su código): una rifa con el plazo de registro vencido (agregar un participante → 409 "El
     * plazo de registro cerró…"), un código de "Agregar mi compra" que ya se usó (→ 409 "Este código ya fue usado")
     * y uno que no se ha usado (para ver que el aviso de "usado" no sale con cualquiera). El modelo M-0 de la 18
     * sirve para el paso de stock.
     */
    private EscenarioPreparado prueba19(int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P19;
        ArticuloGuardado premio = modeloNuevo(e, "Premio", 0, 150.0, List.of(new ArticuloDePrueba("M", "Negro", 3))).get(0);
        String nombreRifa = NombresDePrueba.rifa(e.prueba(), "Rifa cerrada");
        int rifa = rifas.rifaConPremio(nombreRifa, premio.id(), "QAPRUEBA19", LocalDateTime.now().minusMinutes(5));
        LineaDePedido linea = lineaDeUnArticuloNuevo(e);
        CompraConCodigo usado = escenarios.compraConCodigo(e.prueba(), "CU", usuarioId, List.of(linea), true);
        CompraConCodigo libre = escenarios.compraConCodigo(e.prueba(), "CL", usuarioId, List.of(linea), false);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "CU", usado.pedidoId(), "🛒 Venta de contado cuyo código de Agregar mi compra ya se usó"),
                pedido(e, "CL", libre.pedidoId(), "🛒 Venta de contado cuyo código todavía no se usa")),
                List.of(
                        CatalogoPreparado.otro("RC", CatalogoPreparado.RIFA, nombreRifa, null,
                                "Rifa #" + rifa + " (🧪 Prueba, diaria de hoy) con premio y palabra clave QAPRUEBA19; su plazo de registro ya venció"),
                        CatalogoPreparado.otro("CU", CatalogoPreparado.CODIGO, "Agregar mi compra", usado.codigo(),
                                "Código que ya se usó (19.1 paso 4)"),
                        CatalogoPreparado.otro("CL", CatalogoPreparado.CODIGO, "Agregar mi compra", libre.codigo(),
                                "Código sin usar: no lo captures, solo es para comparar")),
                "19.1 paso 2: pantalla 🎰 Rifas → ☀️ Diaria, día de hoy → Rifa #" + rifa + " → 🎡 Ir a ejecución → "
                        + "Participantes → + Agregar. 19.1 paso 4: Agregar mi compra → pega el código de CU.", null);
    }

    /** R23: el usuario "qa.prueba{N}" con un rol que solo tiene esas pantallas y acciones. */
    private CatalogoPreparado usuarioDePrueba(EscenarioDePrueba e, List<String> pantallas, List<AccionDePantalla> acciones,
                                              String queEs) {
        String usuario = cuentas.usuarioConRol(e.prueba(), pantallas, acciones);
        return CatalogoPreparado.otro("Usuario", CatalogoPreparado.USUARIO, usuario, usuario,
                queEs + ". Para entrar: Sistema → Usuarios → \"" + usuario + "\" → Resetear contraseña");
    }

    /**
     * 16: en una zona, dos 🕓 Pendiente de clientes con cuenta (A y B), un Ir pagando con $50 que todavia
     * no se lleva (C) y un Contado que todavia no se lleva (D).
     */
    private EscenarioPreparado prueba16(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P16;
        int zona = escenarios.zonaDePrueba();
        int a = escenarios.pedidoDelCliente(e.prueba(), "A", List.of(linea), zona);
        int b = escenarios.pedidoDelCliente(e.prueba(), "B", List.of(linea), zona);
        int c = escenarios.ventaDirecta("FIADO", e.prueba(), "C", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(c, 50.0, usuarioId);
        int d = escenarios.ventaDirecta("NORMAL", e.prueba(), "D", usuarioId, List.of(linea), zona, false);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "A", a, "🕓 Pendiente, zona \"Zona Prueba QA\""),
                pedido(e, "B", b, "🕓 Pendiente, misma zona"),
                pedido(e, "C", c, "💳 Ir pagando con $50, todavía no se lo lleva, misma zona"),
                pedido(e, "D", d, "🛒 Contado, todavía no se lo lleva, misma zona")),
                "Sigue la 16 desde el paso 1: en Mis pedidos escribe \"Prueba 16\". En el paso 8 elige la zona \"Zona Prueba QA\" (en vez de Tejupilco).");
    }

    /** 20.2: dos pedidos 🕓 Pendiente, para unirlos y cambiar su forma de cobro; y 20.3: un modelo agotado. */
    private EscenarioPreparado prueba20(LineaDePedido linea) {
        EscenarioDePrueba e = EscenarioDePrueba.P20;
        // Con zona: un 🕓 Pendiente con zona no tiene fecha para recoger y el cancelador automático no
        // lo toca (los que recogen en el local se cancelan solos a los 2 días de esa fecha).
        int zona = escenarios.zonaDePrueba();
        int p1 = escenarios.pedidoDelCliente(e.prueba(), "P1", List.of(linea), zona);
        int p2 = escenarios.pedidoDelCliente(e.prueba(), "P2", List.of(linea), zona);
        ArticuloGuardado agotado = modeloNuevo(e, "Agotado", 0, 150.0,
                List.of(new ArticuloDePrueba("M", "Negro", 0))).get(0);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "P1", p1, "🕓 Pendiente, $150"),
                pedido(e, "P2", p2, "🕓 Pendiente, $150")),
                List.of(dato("Agotado", CatalogoPreparado.MODELO, agotado, "Producto con stock 0 (agotado), para la 20.3")),
                "20.2: abre P1 → 🔗 Unir con otros pedidos → escribe \"Prueba 20 P2\" → Unir 2 pedidos. 20.3: Catálogo → 🔍 Productos → \"QA Prueba 20 Agotado\".",
                null);
    }

    /**
     * 21: una zona con dos Apartados que deben (P1 y P3) y un Ir pagando ya pagado que falta entregar (P2), todos sin
     * fecha. Se venden como el dueño los vio fallar (2026-10-13): Venta directa sin registrar al cliente, con su
     * nombre escrito en "nombre del receptor". El pedido queda con la cuenta del administrador y ese nombre; la
     * columna Cliente de Entregas por zona tiene que enseñar el nombre escrito, no el de la cuenta. P3 es el
     * segundo Apartado: sirve para buscarlo por su nombre escrito desde 🔗 Unir de P1 (solo se unen de la misma forma de cobro).
     */
    private EscenarioPreparado prueba21(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P21;
        int zona = escenarios.zonaDePrueba();
        int p1 = escenarios.ventaDirectaConNombreEscrito("APARTADO", e.prueba(), "P1", usuarioId, List.of(linea), zona, false);
        int p2 = escenarios.ventaDirectaConNombreEscrito("FIADO", e.prueba(), "P2", usuarioId, List.of(linea), zona, false);
        int p3 = escenarios.ventaDirectaConNombreEscrito("APARTADO", e.prueba(), "P3", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(p2, linea.subtotal(), usuarioId);
        String escrito = "; nombre escrito en la venta, cuenta del administrador";
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "P1", p1, "📦 Apartado que debe $150, zona \"Zona Prueba QA\", sin fecha" + escrito),
                pedido(e, "P2", p2, "💳 Ir pagando ya pagado completo que falta entregar, misma zona, sin fecha" + escrito),
                pedido(e, "P3", p3, "📦 Apartado que debe $150, misma zona, sin fecha" + escrito)),
                "En Entregas por zona elige la zona \"Zona Prueba QA\" y toca \"Esta semana\": la columna Cliente debe decir \"Prueba 21 P1\", \"Prueba 21 P2\" y \"Prueba 21 P3\", no tu nombre. En Mis pedidos escribe \"Prueba 21\".");
    }

    /** 22: un 🕓 Pendiente (PE), un Apartado que debe (AP) y uno cancelado (CA). */
    private EscenarioPreparado prueba22(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P22;
        int pe = escenarios.pedidoDelCliente(e.prueba(), "PE", List.of(linea), escenarios.zonaDePrueba());
        int ap = escenarios.ventaDirecta("APARTADO", e.prueba(), "AP", usuarioId, List.of(linea), null, false);
        int ca = escenarios.ventaDirecta("APARTADO", e.prueba(), "CA", usuarioId, List.of(linea), null, false);
        escenarios.cancelar(ca);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "PE", pe, "🕓 Pendiente"),
                pedido(e, "AP", ap, "📦 Apartado que debe $150"),
                pedido(e, "CA", ca, "❌ Apartado cancelado (el cliente avisó)")),
                "Abre Mis pedidos, escribe \"Prueba 22\" y sigue la 22.1 (CA sale con ❌ Cancelado).");
    }

    /**
     * 24 (lo de K4/K5/K6 del 2026-10-13): dos Ir pagando que ya se lo llevaron, uno sin dinero (K4) y otro
     * con $40 (K6). Desde el detalle de K4, "Unir" tiene que encontrar a K6.
     */
    private EscenarioPreparado prueba24(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P24;
        int k4 = escenarios.ventaDirecta("FIADO", e.prueba(), "K4", usuarioId, List.of(linea), null, true);
        int k6 = escenarios.ventaDirecta("FIADO", e.prueba(), "K6", usuarioId, List.of(linea), null, true);
        pedidos.abonar(k6, 40.0, usuarioId);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "K4", k4, "💳 Ir pagando sin dinero, debe $150"),
                pedido(e, "K6", k6, "💳 Ir pagando que ya dio $40, debe $110")),
                "Abre K4 → 🔗 Unir con otros pedidos → escribe \"Prueba 24 K6\". Tiene que salir.");
    }

    /**
     * 26 (caché de Mis pedidos, R18 de busquedapedido): un pedido de cada movimiento que tiene que verse al
     * instante en la lista. IP se abona, PE cambia de forma de cobro, PF se entrega (SQL directo) y AP se cancela.
     */
    private EscenarioPreparado prueba26(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P26;
        int zona = escenarios.zonaDePrueba();
        int ip = escenarios.ventaDirecta("FIADO", e.prueba(), "IP", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(ip, 50.0, usuarioId);
        int pe = escenarios.pedidoDelCliente(e.prueba(), "PE", List.of(linea), zona);
        int pf = escenarios.ventaDirecta("NORMAL", e.prueba(), "PF", usuarioId, List.of(linea), zona, false);
        int ap = escenarios.ventaDirecta("APARTADO", e.prueba(), "AP", usuarioId, List.of(linea), zona, false);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "IP", ip, "💳 Ir pagando con $50, debe $100"),
                pedido(e, "PE", pe, "🕓 Pendiente, $150"),
                pedido(e, "PF", pf, "✅ Pagado de contado, falta entregar"),
                pedido(e, "AP", ap, "📦 Apartado que debe $150")),
                "Abre Mis pedidos y escribe \"Prueba 26\": salen las 4 tarjetas. Sigue la 26.1.");
    }

    /**
     * 27 (dinero al cancelar, R-D1 de la doc 162): FA es un Ir pagando con $50 de un cliente sin registro (al cancelar
     * se ofrecen las dos opciones); RE es otro Ir pagando con $50, vendido sin registrar al cliente (cuenta del
     * administrador + nombre escrito), así que solo se puede regresar; SD es un Apartado sin dinero (no se pregunta nada).
     */
    private EscenarioPreparado prueba27(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P27;
        int zona = escenarios.zonaDePrueba();
        int aFavor = escenarios.ventaDirecta("FIADO", e.prueba(), "FA", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(aFavor, 50.0, usuarioId);
        int soloRegresar = escenarios.ventaDirectaConNombreEscrito("FIADO", e.prueba(), "RE", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(soloRegresar, 50.0, usuarioId);
        int sinDinero = escenarios.ventaDirecta("APARTADO", e.prueba(), "SD", usuarioId, List.of(linea), zona, false);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "FA", aFavor, "💳 Ir pagando con $50 de un cliente sin registro: ofrece dejarlo a favor o regresarlo"),
                pedido(e, "RE", soloRegresar, "💳 Ir pagando con $50, venta sin registrar al cliente: solo se puede regresar"),
                pedido(e, "SD", sinDinero, "📦 Apartado sin dinero: no pregunta nada")),
                "Abre Mis pedidos, escribe \"Prueba 27\" y cancela cada tarjeta con ✖ Cancelar.");
    }

    /**
     * Saldo a favor (R8 de dinerodevuelto): el mismo cliente sin registro «Prueba 28 SF» en los tres pedidos. El primero se
     * cancela con $80 pagados y sin elegir, así que quedan a su favor (R4). Con eso se abona el Ir pagando (todo del saldo)
     * y se liquida el Apartado (una parte del saldo y el resto en efectivo).
     */
    private EscenarioPreparado prueba28(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P28;
        int zona = escenarios.zonaDePrueba();
        String mismoCliente = "SF";
        int origenDelSaldo = escenarios.ventaDirecta("FIADO", e.prueba(), mismoCliente, usuarioId, List.of(linea), zona, false);
        pedidos.abonar(origenDelSaldo, 80.0, usuarioId);
        escenarios.cancelar(origenDelSaldo);
        int irPagando = escenarios.ventaDirecta("FIADO", e.prueba(), mismoCliente, usuarioId, List.of(linea), zona, false);
        int apartado = escenarios.ventaDirecta("APARTADO", e.prueba(), mismoCliente, usuarioId, List.of(linea), zona, false);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "Saldo", origenDelSaldo, "✖ Ir pagando cancelado con $80 pagados: esos $80 quedaron a favor del cliente"),
                pedido(e, "IP", irPagando, "💳 Ir pagando de $150 del mismo cliente: abonar $30 todo con el saldo a favor"),
                pedido(e, "AP", apartado, "📦 Apartado de $150 del mismo cliente: liquidar con $50 del saldo y $100 en efectivo")),
                "Abre Mis pedidos y escribe \"Prueba 28\". En el Ir pagando pulsa 💳 Dar abono, escribe 30 y marca «Usar el saldo a favor»: "
                        + "no se cobra nada y el saldo baja a $50. En el Apartado pulsa 💵 Liquidar, marca «Usar el saldo a favor»: salen $50 del "
                        + "saldo y se cobran $100 en efectivo. Si repites la prueba el saldo puede ser mayor: al reiniciar, los pedidos anteriores "
                        + "se cancelan y lo que tenían pagado queda a favor.");
    }

    /**
     * 29 (R-E1 de la doc 162): dos Ir pagando de 2 piezas ($300) ya pagados, con su venta fechada hace 3 días. FA es de un
     * cliente sin registro (al bajar el total se ofrece regresar o dejar a favor el dinero de más); RE es una venta sin
     * registrar al cliente, así que el dinero de más solo se puede regresar.
     */
    private EscenarioPreparado prueba29(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P29;
        int zona = escenarios.zonaDePrueba();
        LineaDePedido dosPiezas = new LineaDePedido(linea.articuloId(), 2, linea.precio());
        double total = dosPiezas.cantidad() * dosPiezas.precio();
        LocalDate haceTresDias = LocalDate.now().minusDays(3);
        int aFavor = escenarios.ventaDirecta("FIADO", e.prueba(), "FA", usuarioId, List.of(dosPiezas), zona, false);
        pedidos.abonar(aFavor, total, usuarioId);
        escenarios.fecharVentaDelPedido(aFavor, haceTresDias);
        int soloRegresar = escenarios.ventaDirectaConNombreEscrito("FIADO", e.prueba(), "RE", usuarioId, List.of(dosPiezas), zona, false);
        pedidos.abonar(soloRegresar, total, usuarioId);
        escenarios.fecharVentaDelPedido(soloRegresar, haceTresDias);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "FA", aFavor, String.format("✅ Ir pagando de 2 piezas ($%.0f) ya pagado, venta del %s: al quitar una pieza "
                        + "sobran $%.0f y se elige regresarlos o dejarlos a favor", total, haceTresDias, linea.precio())),
                pedido(e, "RE", soloRegresar, String.format("✅ Ir pagando de 2 piezas ($%.0f) ya pagado, venta sin registrar al cliente: "
                        + "los $%.0f de más solo se pueden regresar", total, linea.precio()))),
                "Abre Mis pedidos, escribe \"Prueba 29\" y abre el detalle de cada pedido. Baja la cantidad de la línea de 2 a 1 con el "
                        + "botón −: el pedido queda en la mitad, sigue pagado y sale la pregunta de qué hacer con lo que sobra. La venta "
                        + "sigue con la fecha de hace 3 días.");
    }

    /**
     * 30 (R-A1 de la doc 162): en los reportes el dinero cuenta el día que entra. IP es un Ir pagando de una pieza con un abono
     * de $50 de hace 2 días y otro de $50 de ayer; se liquida hoy con el resto, y la ganancia cuenta completa hoy («Al
     * liquidar», decisión del dueño). RG es un Ir pagando con $60 abonados ayer: al cancelarlo y regresar el dinero, ayer sigue
     * con su entrada y hoy sale «Dinero regresado» de $60.
     */
    private EscenarioPreparado prueba30(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P30;
        int zona = escenarios.zonaDePrueba();
        LocalDate haceDosDias = LocalDate.now().minusDays(2);
        LocalDate ayer = LocalDate.now().minusDays(1);
        double abono = 50.0;
        double paraRegresar = 60.0;
        int irPagando = escenarios.ventaDirecta("FIADO", e.prueba(), "IP", usuarioId, List.of(linea), zona, false);
        pedidos.abonarEnElDia(irPagando, abono, usuarioId, haceDosDias);
        pedidos.abonarEnElDia(irPagando, abono, usuarioId, ayer);
        int paraCancelar = escenarios.ventaDirecta("FIADO", e.prueba(), "RG", usuarioId, List.of(linea), zona, false);
        pedidos.abonarEnElDia(paraCancelar, paraRegresar, usuarioId, ayer);
        double resto = linea.precio() - 2 * abono;
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "IP", irPagando, String.format("💳 Ir pagando de $%.0f con $%.0f abonados el %s y $%.0f el %s: liquídalo hoy "
                        + "con $%.0f", linea.precio(), abono, haceDosDias, abono, ayer, resto)),
                pedido(e, "RG", paraCancelar, String.format("💳 Ir pagando con $%.0f abonados el %s: cancélalo y elige regresar el "
                        + "dinero", paraRegresar, ayer))),
                "Antes de tocar nada, abre Reportes de ventas y anota el «Dinero que entró» de hoy, de ayer y de hace 2 días. Luego abre "
                        + "Mis pedidos, escribe \"Prueba 30\", liquida el IP y cancela el RG regresando el dinero. Vuelve a Reportes: "
                        + "hace 2 días subió $" + Math.round(abono) + ", ayer subió $" + Math.round(abono + paraRegresar)
                        + ", y hoy entra el resto del IP, la ganancia del IP cuenta completa hoy y sale «Dinero regresado» de $"
                        + Math.round(paraRegresar) + ".");
    }

    /**
     * 31 (R-G2 de la doc 162): devolver piezas de un pedido ya cobrado. CO es un contado de 3 piezas ($450) ya cobrado, de un
     * cliente sin registro: se devuelven una buena y una dañada (la dañada cuenta como pérdida a lo que costó, $60) y sobran $300.
     * IP es un Ir pagando de 2 piezas ($300) ya liquidado, vendido sin registrar al cliente: al devolver una buena, los $150 que
     * sobran solo se pueden regresar.
     */
    private EscenarioPreparado prueba31(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P31;
        int zona = escenarios.zonaDePrueba();
        LineaDePedido tresPiezas = new LineaDePedido(linea.articuloId(), 3, linea.precio());
        LineaDePedido dosPiezas = new LineaDePedido(linea.articuloId(), 2, linea.precio());
        int contado = escenarios.ventaDirecta("NORMAL", e.prueba(), "CO", usuarioId, List.of(tresPiezas), zona, true);
        int irPagando = escenarios.ventaDirectaConNombreEscrito("FIADO", e.prueba(), "IP", usuarioId, List.of(dosPiezas), zona, true);
        pedidos.abonar(irPagando, dosPiezas.cantidad() * dosPiezas.precio(), usuarioId);
        long costo = Math.round(linea.precio() * 0.4);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "CO", contado, String.format("✅ Contado de 3 piezas ($%.0f) ya cobrado y entregado: devuelve 1 buena y 1 dañada; "
                        + "queda en $%.0f, la dañada es pérdida de $%d y sobran $%.0f para regresar o dejar a favor",
                        3 * linea.precio(), linea.precio(), costo, 2 * linea.precio())),
                pedido(e, "IP", irPagando, String.format("✅ Ir pagando de 2 piezas ($%.0f) ya liquidado, venta sin registrar al cliente: "
                        + "devuelve 1 buena; los $%.0f que sobran solo se pueden regresar", 2 * linea.precio(), linea.precio()))),
                "Antes de tocar nada, abre Reportes de ventas y anota el día de hoy. Abre Mis pedidos, escribe \"Prueba 31\", abre cada "
                        + "detalle y toca ↩ Devolver artículos. Después, en Reportes hoy sale «Pérdida por dañados» de $" + costo
                        + " y «Dinero regresado» con lo que regresaste; el stock del artículo sube con las piezas buenas.");
    }

    /**
     * R-C1: un Apartado de 2 piezas apartado con precio de campaña (60 % del precio) sin prender ninguna campaña. Al pasarlo a Ir pagando
     * el aviso dice cuánto sube; después el total queda al precio normal y el ticket ya no dice «Precio de campaña».
     */
    private EscenarioPreparado prueba32(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P32;
        int zona = escenarios.zonaDePrueba();
        LineaDePedido dosPiezas = new LineaDePedido(linea.articuloId(), 2, linea.precio());
        int apartado = escenarios.ventaDirecta("APARTADO", e.prueba(), "AP", usuarioId, List.of(dosPiezas), zona, false);
        double precioCampana = (double) Math.round(linea.precio() * 0.6);
        escenarios.precioDeCampanaEnPedido(apartado, precioCampana);
        double totalCampana = dosPiezas.cantidad() * precioCampana;
        double totalNormal = dosPiezas.cantidad() * linea.precio();
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "AP", apartado, String.format("✅ Apartado de 2 piezas con precio de campaña ($%.0f cada una, normal $%.0f): "
                        + "al pasarlo a Ir pagando el aviso dice «El total sube $%.2f: pasa de $%.2f a $%.2f»",
                        precioCampana, linea.precio(), totalNormal - totalCampana, totalCampana, totalNormal))),
                "Abre Mis pedidos, escribe \"Prueba 32\" y abre el detalle. Toca 🔁 Cambiar forma de cobro, elige Ir pagando y lee "
                        + "el aviso antes de guardar. Escribe un cobro (por ejemplo $50) para que se pueda imprimir el ticket: "
                        + "un Apartado sin dinero no lo imprime. Al guardar, el total queda en $"
                        + String.format("%.2f", totalNormal) + " y el ticket ya no dice «Precio de campaña».");
    }

    /**
     * R-D1 (R12 de dinerodevuelto): pagar de contado con el saldo a favor. CU es un cliente con cuenta: su primer pedido en línea pasó
     * a Ir pagando con $80 de adelanto y se canceló, así que tiene $80 a favor; su segundo pedido en línea ($150) se cobra en Mis pedidos
     * con $80 del saldo y $70 en efectivo. SR es un cliente sin registro con $60 a favor (Ir pagando con $60 abonados y cancelado): en
     * Venta directa se le vende de contado usando ese saldo.
     */
    private EscenarioPreparado prueba33(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P33;
        int zona = escenarios.zonaDePrueba();
        double saldoDeLaCuenta = 80.0;
        double saldoSinRegistro = 60.0;
        int origenDeLaCuenta = escenarios.pedidoDelCliente(e.prueba(), "CU", List.of(linea), zona);
        escenarios.pasarAIrPagandoConAdelanto(origenDeLaCuenta, saldoDeLaCuenta, usuarioId);
        escenarios.cancelar(origenDeLaCuenta);
        int paraCobrar = escenarios.pedidoDelCliente(e.prueba(), "CU", List.of(linea), zona);
        int origenSinRegistro = escenarios.ventaDirecta("FIADO", e.prueba(), "SR", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(origenSinRegistro, saldoSinRegistro, usuarioId);
        escenarios.cancelar(origenSinRegistro);
        DatosDelModelo modelo = escenarios.datosDelModelo(linea.articuloId());
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "CU-Saldo", origenDeLaCuenta, String.format("✖ Pedido en línea cancelado con $%.0f de adelanto: quedaron a favor "
                        + "de la cuenta", saldoDeLaCuenta)),
                pedido(e, "CU", paraCobrar, String.format("🕓 Pedido en línea de $%.0f de la misma cuenta: cóbralo con $%.0f del saldo y "
                        + "$%.0f en efectivo", linea.precio(), saldoDeLaCuenta, linea.precio() - saldoDeLaCuenta)),
                pedido(e, "SR-Saldo", origenSinRegistro, String.format("✖ Ir pagando cancelado con $%.0f abonados: quedaron a favor del "
                        + "cliente sin registro «%s»", saldoSinRegistro, NombresDePrueba.cliente(e.prueba(), "SR")))),
                "Antes de tocar nada, abre Reportes de ventas y anota el «Dinero que entró» de hoy. Abre Mis pedidos, escribe \"Prueba 33\" "
                        + "y en el pedido CU pulsa Cobrar pedido: marca «Usar el saldo a favor» y cobra el resto en efectivo (con tarjeta no "
                        + "deja). Luego abre Venta directa, agrega el artículo «" + modelo.nombre() + "», elige Contado y el cliente «"
                        + NombresDePrueba.cliente(e.prueba(), "SR") + "», marca «Usar el saldo a favor» y cobra el resto en efectivo. En "
                        + "Reportes, hoy solo sube lo cobrado en efectivo: $" + Math.round(linea.precio() - saldoDeLaCuenta) + " y $"
                        + Math.round(linea.precio() - saldoSinRegistro) + ".");
    }

    /**
     * API keys (2026-12-29): DEBE es un Ir pagando de $150 con $50 abonados (debe $100 y falta entregar) y LISTO una venta de
     * contado ya entregada, para comparar lo que contesta OpenClaw con lo que se ve en pantalla.
     */
    private EscenarioPreparado prueba34(LineaDePedido linea, int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P34;
        int zona = escenarios.zonaDePrueba();
        int debe = escenarios.ventaDirecta("FIADO", e.prueba(), "DEBE", usuarioId, List.of(linea), zona, false);
        pedidos.abonar(debe, 50.0, usuarioId);
        int listo = escenarios.ventaDirecta("NORMAL", e.prueba(), "LISTO", usuarioId, List.of(linea), null, true);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(
                pedido(e, "DEBE", debe, String.format("💳 Ir pagando de $%.0f con $50 abonados: debe $%.0f y falta entregar",
                        linea.precio(), linea.precio() - 50)),
                pedido(e, "LISTO", listo, "🛒 Contado, pagado y entregado")),
                List.of(), "Genera la clave de OpenClaw (34.1) y pregúntale «¿Cuánto debe Prueba 34 DEBE?».", null);
    }

    /** API keys (2026-12-29): una clave en cada estado y el usuario qa.prueba35, que solo ve Créditos / Abonos. */
    private EscenarioPreparado prueba35(int usuarioId) {
        EscenarioDePrueba e = EscenarioDePrueba.P35;
        String usuario = cuentas.usuarioConRol(e.prueba(), List.of("abonos"), List.of());
        String perfil = NombresDePrueba.rol(e.prueba());
        claves.clavesEnCadaEstado(e.prueba(), perfil, usuarioId);
        return new EscenarioPreparado(e.prueba(), e.titulo(), List.of(), List.of(
                CatalogoPreparado.otro("Vencida", CatalogoPreparado.CLAVE, NombresDePrueba.cliente(e.prueba(), "Vencida"),
                        "", "Venció ayer"),
                CatalogoPreparado.otro("Por vencer", CatalogoPreparado.CLAVE,
                        NombresDePrueba.cliente(e.prueba(), "Por vencer"), "", "Vence en 5 días"),
                CatalogoPreparado.otro("Revocada", CatalogoPreparado.CLAVE,
                        NombresDePrueba.cliente(e.prueba(), "Revocada"), "", "Ya revocada"),
                CatalogoPreparado.otro("Usuario", CatalogoPreparado.USUARIO, usuario, usuario,
                        "Perfil " + perfil + ": solo ve Créditos / Abonos")),
                "Abre Sistema → API keys. Para 35.5: Sistema → Usuarios → " + usuario + " → Resetear contraseña.", null);
    }

    /** Un modelo de prueba con un solo articulo y stock suficiente para todos los pedidos de la prueba. */
    private LineaDePedido lineaDeUnArticuloNuevo(EscenarioDePrueba escenario) {
        ArticuloGuardado articulo = modeloNuevo(escenario, "", 0, PRECIO,
                List.of(new ArticuloDePrueba("M", "Negro", STOCK))).get(0);
        return new LineaDePedido(articulo.id(), 1, articulo.precio());
    }

    /**
     * Un modelo de prueba nuevo con el nombre exacto de la prueba ("QA Prueba 17 Art-A", R20; marca "Prueba QA",
     * foto real de QA si hay, R7) con sus artículos, en el orden en que se piden. Regresa los artículos guardados.
     */
    private List<ArticuloGuardado> modeloNuevo(EscenarioDePrueba escenario, String etiqueta, int categoria,
                                               double precio, List<ArticuloDePrueba> articulos) {
        List<String> categorias = CatalogoAleatorio.categorias();
        catalogo.asegurarCategorias(categorias);
        long numero = catalogo.siguienteNumero();
        ModeloDePrueba modelo = new ModeloDePrueba(
                CatalogoAleatorio.codigoBarras(numero), NombresDePrueba.modelo(escenario.prueba(), etiqueta),
                "Para la prueba " + escenario.prueba() + (etiqueta.isBlank() ? "" : " (" + etiqueta + ")") + " — datos de prueba",
                categorias.get(categoria % categorias.size()), "Negro", Math.round(precio * 0.4), precio, 0.0, articulos);
        return catalogo.guardarLote(List.of(modelo));
    }

    private PedidoPreparado pedido(EscenarioDePrueba escenario, String clave, int pedidoId, String queEs) {
        return new PedidoPreparado(clave, pedidoId, queEs, NombresDePrueba.cliente(escenario.prueba(), clave));
    }

    private CatalogoPreparado dato(String clave, String tipo, ArticuloGuardado articulo, String queEs) {
        DatosDelModelo m = escenarios.datosDelModelo(articulo.id());
        return new CatalogoPreparado(clave, tipo, m.modeloId(), articulo.id(), m.nombre(), m.codigoBarras(), queEs);
    }
}
