package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.dto.ResultadoCargaDto;
import com.ventas.key.mis.productos.entity.CodigoBarra;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.ICodigoBarrasRepository;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.service.api.ISubirDocumentosService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class SubirDocumentosServiceImpl implements ISubirDocumentosService {

    private static final List<String> LIST_HEADER_PRODUCTO = List.of(
            "codigoBarras", "nombreProducto", "piezas", "precioCompra",
            "PrecioVenta", "precioDescuento", "piezas", "descripcion",
            "stock", "color", "marca", "contenidoNeta"
    );

    private static final List<String> LIST_HEADER_VARIANTES = List.of(
            "talla", "color", "presentacion", "marca", "stock", "contenidoNeta", "descripcion"
    );

    // Índices dentro de LIST_HEADER_PRODUCTO
    private static final int IDX_CODIGO_BARRAS  = 0;
    private static final int IDX_NOMBRE         = 1;
    private static final int IDX_PIEZAS         = 2;
    private static final int IDX_PRECIO_COSTO   = 3;
    private static final int IDX_PRECIO_VENTA   = 4;
    private static final int IDX_PRECIO_REBAJA  = 5;
    private static final int IDX_DESCRIPCION    = 7;
    private static final int IDX_STOCK          = 8;
    private static final int IDX_COLOR          = 9;
    private static final int IDX_MARCA          = 10;
    private static final int IDX_CONTENIDO      = 11;

    /**
     * Tope de artículos que puede crear una sola fila (cada pieza del stock es un artículo).
     * QA 2026-12-17: sin tope, una fila con stock 1 000 000 creaba un millón de artículos de una vez.
     */
    static final int STOCK_MAXIMO_POR_FILA = 500;
    /** Tope de filas por archivo, por la misma razón. */
    static final int FILAS_MAXIMAS_POR_ARCHIVO = 2000;

    private final ICodigoBarrasRepository codigoBarrasRepository;
    private final IProductosRepository productosRepository;
    private final IVarianteRepository varianteRepository;
    private final TransactionTemplate transaccion;

    /**
     * Cada fila se valida y se guarda en su propia transacción: una fila mala se reporta y se salta,
     * y las demás sí se guardan. QA 2026-12-17: antes todo el archivo era una sola transacción y
     * cualquier error de base de datos (ej. una fila sin nombre) tiraba el archivo completo con
     * «Transaction silently rolled back…», sin guardar ni las filas buenas.
     */
    @Override
    public ResultadoCargaDto procesarExcelProductos(MultipartFile archivo) {
        validarExtension(archivo);

        int insertados = 0;
        int omitidos = 0;
        List<String> errores = new ArrayList<>();

        try (Workbook libro = abrirLibro(archivo)) {
            Sheet hoja = libro.getSheetAt(0);
            if (hoja.getLastRowNum() > FILAS_MAXIMAS_POR_ARCHIVO) {
                throw new ExceptionErrorInesperado("El archivo tiene más de " + FILAS_MAXIMAS_POR_ARCHIVO
                        + " filas. Pártelo en varios archivos más chicos.");
            }

            for (int indiceDeFila = 1; indiceDeFila <= hoja.getLastRowNum(); indiceDeFila++) {
                Row fila = hoja.getRow(indiceDeFila);
                if (fila == null || esFilaVacia(fila)) continue;
                int numeroDeFila = indiceDeFila + 1;

                try {
                    String codigoBarras = leerTexto(fila, IDX_CODIGO_BARRAS);
                    if (codigoBarras == null || codigoBarras.isBlank()) {
                        errores.add("Fila " + numeroDeFila + ": código de barras vacío, se omite.");
                        omitidos++;
                        continue;
                    }
                    int stockNuevo = stockDeLaFila(fila);
                    TextoSinCodigo.rechazarSiLlevaCodigo(codigoBarras, "El código de barras", "el código");

                    boolean yaExiste = codigoBarrasRepository.findByCodigoBarras(codigoBarras).isPresent();
                    if (yaExiste) {
                        transaccion.executeWithoutResult(estado ->
                                sumarStockAlProductoExistente(codigoBarras, stockNuevo, numeroDeFila));
                    } else {
                        rechazarFilaNuevaNoValida(fila);
                        transaccion.executeWithoutResult(estado ->
                                guardarProductoNuevo(fila, codigoBarras, stockNuevo, numeroDeFila));
                    }
                    insertados++;

                } catch (ExceptionErrorInesperado filaRechazada) {
                    errores.add("Fila " + numeroDeFila + ": " + filaRechazada.getMessage());
                    omitidos++;
                } catch (Exception errorAlGuardar) {
                    log.error("Error guardando la fila {} del Excel: {}", numeroDeFila, errorAlGuardar.getMessage());
                    errores.add("Fila " + numeroDeFila + ": no se pudo guardar. Revisa que los textos no sean muy largos y que los números estén bien.");
                    omitidos++;
                }
            }

        } catch (IOException archivoIlegible) {
            throw new ExceptionErrorInesperado(MENSAJE_ARCHIVO_NO_ES_EXCEL);
        }

        return ResultadoCargaDto.builder()
                .insertados(insertados)
                .omitidos(omitidos)
                .errores(errores)
                .build();
    }

    private static final String MENSAJE_ARCHIVO_NO_ES_EXCEL =
            "El archivo no es un Excel válido. Ábrelo en Excel y guárdalo de nuevo como .xlsx.";

    /** Abre el libro; si el archivo no es un Excel de verdad (solo tiene la extensión), responde en español. */
    private Workbook abrirLibro(MultipartFile archivo) throws IOException {
        try {
            return WorkbookFactory.create(archivo.getInputStream());
        } catch (IOException | RuntimeException archivoNoEsExcel) {
            log.warn("Archivo de carga que no es Excel: {}", archivoNoEsExcel.getMessage());
            throw new ExceptionErrorInesperado(MENSAJE_ARCHIVO_NO_ES_EXCEL);
        }
    }

    /** Stock de la fila: vacío o 0 cuenta como 1; negativo o arriba del tope se rechaza. */
    private int stockDeLaFila(Row fila) {
        Double stockEscrito = leerNumerico(fila, IDX_STOCK);
        if (stockEscrito == null || stockEscrito == 0) return 1;
        if (stockEscrito < 0) {
            throw new ExceptionErrorInesperado("el stock no puede ser negativo.");
        }
        if (stockEscrito > STOCK_MAXIMO_POR_FILA) {
            throw new ExceptionErrorInesperado("el stock no puede pasar de " + STOCK_MAXIMO_POR_FILA
                    + " por fila. Si de verdad son más, sepáralo en varias filas o súbelo después.");
        }
        return stockEscrito.intValue();
    }

    /**
     * Un producto nuevo sale publicado, así que tiene que traer lo mínimo para venderse y ningún
     * texto con código (misma regla que el alta de producto y la carga rápida).
     */
    private void rechazarFilaNuevaNoValida(Row fila) {
        String nombre = leerTexto(fila, IDX_NOMBRE);
        if (nombre == null || nombre.isBlank()) {
            throw new ExceptionErrorInesperado("falta el nombre del producto.");
        }
        TextoSinCodigo.rechazarSiLlevaCodigo(nombre, "El nombre", "el texto");
        TextoSinCodigo.rechazarSiLlevaCodigo(leerTexto(fila, IDX_DESCRIPCION), "La descripción", "el texto");
        TextoSinCodigo.rechazarSiLlevaCodigo(leerTexto(fila, IDX_COLOR), "El color", "el color");
        TextoSinCodigo.rechazarSiLlevaCodigo(leerTexto(fila, IDX_MARCA), "La marca", "la marca");
        TextoSinCodigo.rechazarSiLlevaCodigo(leerTexto(fila, IDX_CONTENIDO), "El contenido", "el contenido");

        rechazarSiEsNegativo(leerNumerico(fila, IDX_PIEZAS), "las piezas");
        rechazarSiEsNegativo(leerNumerico(fila, IDX_PRECIO_COSTO), "el precio de compra");
        Double precioVenta = leerNumerico(fila, IDX_PRECIO_VENTA);
        Double precioRebaja = leerNumerico(fila, IDX_PRECIO_REBAJA);
        rechazarSiEsNegativo(precioRebaja, "el precio de descuento");
        if (precioVenta == null || precioVenta <= 0) {
            throw new ExceptionErrorInesperado("el precio de venta tiene que ser mayor a $0.");
        }
        if (precioRebaja != null && precioRebaja > 0 && precioRebaja >= precioVenta) {
            throw new ExceptionErrorInesperado("el precio de descuento tiene que ser menor al de venta. Déjalo en 0 si no lleva descuento.");
        }
    }

    private void rechazarSiEsNegativo(Double valor, String queCampo) {
        if (valor != null && valor < 0) {
            throw new ExceptionErrorInesperado(queCampo + " no puede ser negativo.");
        }
    }

    /** El código ya existe: suma el stock al producto y crea un artículo por pieza. */
    private void sumarStockAlProductoExistente(String codigoBarras, int stockNuevo, int numeroDeFila) {
        Producto producto = productosRepository.findByCodigoBarras_CodigoBarrasIgnoreCase(codigoBarras)
                .orElseThrow(() -> new ExceptionErrorInesperado(
                        "el código '" + codigoBarras + "' existe pero no tiene producto, se omite."));
        int stockAnterior = producto.getStock() != null ? producto.getStock() : 0;
        producto.setStock(stockAnterior + stockNuevo);
        producto = productosRepository.save(producto);
        crearArticulosDelProducto(producto, stockNuevo);
        log.info("Fila {}: producto '{}' actualizado, stock {} → {}, {} artículo(s) nuevo(s).",
                numeroDeFila, producto.getNombre(), stockAnterior, producto.getStock(), stockNuevo);
    }

    /** Código nuevo: guarda el código, el producto publicado y un artículo por pieza. */
    private void guardarProductoNuevo(Row fila, String codigoBarras, int stockNuevo, int numeroDeFila) {
        CodigoBarra codigoNuevo = new CodigoBarra();
        codigoNuevo.setCodigoBarras(codigoBarras);
        codigoNuevo = codigoBarrasRepository.save(codigoNuevo);

        Producto producto = new Producto();
        producto.setCodigoBarras(codigoNuevo);
        producto.setNombre(leerTexto(fila, IDX_NOMBRE));
        producto.setPiezas(leerNumerico(fila, IDX_PIEZAS));
        producto.setPrecioCosto(leerNumerico(fila, IDX_PRECIO_COSTO));
        producto.setPrecioVenta(leerNumerico(fila, IDX_PRECIO_VENTA));
        producto.setPrecioRebaja(leerNumerico(fila, IDX_PRECIO_REBAJA));
        producto.setDescripcion(leerTexto(fila, IDX_DESCRIPCION));
        producto.setStock(stockNuevo);
        producto.setColor(leerTexto(fila, IDX_COLOR));
        producto.setMarca(leerTexto(fila, IDX_MARCA));
        producto.setContenido(leerTexto(fila, IDX_CONTENIDO));
        producto.setHabilitado('1');
        producto = productosRepository.save(producto);
        crearArticulosDelProducto(producto, stockNuevo);
        log.info("Fila {}: producto '{}' insertado con {} artículo(s).", numeroDeFila, producto.getNombre(), stockNuevo);
    }

    private void crearArticulosDelProducto(Producto producto, int cuantos) {
        for (int numeroDeArticulo = 0; numeroDeArticulo < cuantos; numeroDeArticulo++) {
            Variantes articulo = new Variantes();
            articulo.setProducto(producto);
            articulo.setColor(producto.getColor());
            articulo.setMarca(producto.getMarca());
            articulo.setContenidoNeto(producto.getContenido());
            articulo.setDescripcion(producto.getDescripcion());
            articulo.setPalabraClave(producto.getPalabraClave());
            articulo.setStock(1);
            articulo.setTalla(null);
            articulo.setPresentacion(null);
            varianteRepository.save(articulo);
        }
    }

    private void validarExtension(MultipartFile archivo) {
        String nombre = archivo.getOriginalFilename();
        if (nombre == null ||
                (!nombre.toLowerCase().endsWith(".xls") && !nombre.toLowerCase().endsWith(".xlsx"))) {
            throw new ExceptionErrorInesperado("Solo se aceptan archivos .xls o .xlsx.");
        }
    }

    private boolean esFilaVacia(Row fila) {
        for (Cell celda : fila) {
            if (celda.getCellType() != CellType.BLANK) return false;
        }
        return true;
    }

    private String leerTexto(Row fila, int columna) {
        Cell celda = fila.getCell(columna, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (celda == null) return null;

        CellType tipo = celda.getCellType() == CellType.FORMULA
                ? celda.getCachedFormulaResultType()
                : celda.getCellType();

        switch (tipo) {
            case NUMERIC -> { return String.valueOf((long) celda.getNumericCellValue()); }
            case STRING  -> {
                String val = celda.getStringCellValue().trim();
                return val.isBlank() ? null : val;
            }
            default -> { return null; }
        }
    }

    private Double leerNumerico(Row fila, int columna) {
        Cell celda = fila.getCell(columna, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (celda == null) return null;

        CellType tipo = celda.getCellType() == CellType.FORMULA
                ? celda.getCachedFormulaResultType()
                : celda.getCellType();

        switch (tipo) {
            case NUMERIC -> { return celda.getNumericCellValue(); }
            case STRING  -> {
                try {
                    String val = celda.getStringCellValue().trim();
                    return val.isBlank() ? null : Double.parseDouble(val);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            default -> { return null; }
        }
    }
}