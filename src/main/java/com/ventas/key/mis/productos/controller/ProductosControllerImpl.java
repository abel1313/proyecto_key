package com.ventas.key.mis.productos.controller;

import com.ventas.key.hexagonal.busqueda.dominio.modelo.TextoDeBusqueda;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.models.*;
import com.ventas.key.mis.productos.service.ProductosServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Map;

@RestController
@RequestMapping("/v1/productos")
@RequiredArgsConstructor
@Slf4j
public class ProductosControllerImpl {

    private final ProductosServiceImpl pServiceImpl;

    @GetMapping("obtenerProductos")
    public ResponseEntity<PginaDto<List<ProductoDTO>>> obtenerProductos(
            @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "1") int page) {
        log.info("obtener productos cahce size {} page {}", size, page);
        return ResponseEntity.status(HttpStatus.OK).body(this.pServiceImpl.getAll(Math.min(Math.max(size, 1), 200), Math.max(page, 1)) );
    }

    @GetMapping("buscarNombreOrCodigoBarra")
    public ResponseEntity<PginaDto<List<ProductoDTO>>> buscarNombreOrCodigoBarra(
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam String nombre,
            // Agregar articulo: tambien sin stock, deshabilitados y dados de baja (permiso
            // "ver-todos-los-modelos" en tienda/venta, o admin). Sin el permiso no cambia nada.
            @RequestParam(defaultValue = "false") boolean todos) {
        // X4 (QA 2026-12-12) y 2026-12-15: largo maximo, caracteres de control y codigo (etiquetas,
        // javascript:) se rechazan con 400 antes de llegar a la consulta. Reglas en hexagonal/busqueda.
        TextoDeBusqueda textoBuscado = TextoDeBusqueda.de(nombre);
        log.info("buscarNombreOrCodigoBarras {} page {} nombre {} todos {}", size, page, textoBuscado.valor(), todos);
        return ResponseEntity.status(HttpStatus.OK).body(this.pServiceImpl.findNombreOrCodigoBarra(Math.min(Math.max(size, 1), 200), Math.max(page, 1), textoBuscado.valor(), todos) );
    }

    @PostMapping("save")
    public ResponseEntity<Producto> save(@RequestBody ProductoDetalle producto) throws Exception{
        log.info("Inicia el guardado del producto {}", producto);
        return ResponseEntity.status(HttpStatus.OK).body(this.pServiceImpl.saveProductoLote(producto) );
    }

    @PutMapping("update")
    public ResponseEntity<Producto> update(@RequestBody ProductoDetalle producto) throws IOException {
        log.info("se actualizo el producto {}", producto);
        return ResponseEntity.status(HttpStatus.OK).body(this.pServiceImpl.saveProductoLote(producto));
    }

    @GetMapping("findById/{id}")
    public ResponseEntity<Optional<ProductoResumen>> update(@PathVariable int id){
        log.info("Se busca producto por ID {}",id);
        return ResponseEntity.status(HttpStatus.OK).body(this.pServiceImpl.getResumen(id) );
    }

    @DeleteMapping("deleteBy/{id}")
    public ResponseEntity<Optional<ProductoResumen>> eliminarProductoById(@PathVariable int id){
        log.info("Eliminar producto por ID {}",id);
        this.pServiceImpl.deleteByIdProducto(id);
        log.info("Se elimino el producto con el ID {}",id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("admin/no-habilitados")
    public ResponseEntity<PginaDto<List<ProductoDTO>>> getProductosNoHabilitados(
            @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "1") int page) {
        log.info("Admin: obtener productos no habilitados page={} size={}", page, size);
        return ResponseEntity.ok(this.pServiceImpl.getProductosNoHabilitados(size, page));
    }

    /**
     * Todas las categorías asignadas a productos no internos (incluye productos sin artículos o deshabilitados), para el filtro de Productos →
     * Buscar. Arreglo JSON plano de strings en MAYÚSCULAS, sin repetidos y ordenado: {@code ["BOLSAS","JUGUETES"]}. Vacío: {@code []}.
     */
    @GetMapping("admin/categorias")
    public ResponseEntity<List<String>> categoriasAsignadas() {
        return ResponseEntity.ok(this.pServiceImpl.categoriasAsignadas());
    }

    @GetMapping("admin/sin-stock")
    public ResponseEntity<PginaDto<List<ProductoDTO>>> getProductosSinStock(
            @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "1") int page) {
        log.info("Admin: obtener productos sin stock page={} size={}", page, size);
        return ResponseEntity.ok(this.pServiceImpl.getProductosSinStock(size, page));
    }

    // Filtro combinado de admin: nombreOCodigo + conStock + conImagenes + habilitado +
    // codigoGenerado son todos opcionales e independientes entre si (AND). Cada uno es tri-estado
    // via Boolean nullable: null = cualquiera, true/false = con/sin. codigoGenerado=true trae los
    // productos cuyo codigo de barras sigue siendo el autogenerado de la carga rapida.
    @GetMapping("admin/filtrar")
    public ResponseEntity<PginaDto<List<ProductoDTO>>> filtrarProductosAdmin(
            @RequestParam(required = false) String nombreOCodigo,
            @RequestParam(required = false) Boolean conStock,
            @RequestParam(required = false) Boolean conImagenes,
            @RequestParam(required = false) Boolean habilitado,
            @RequestParam(required = false) Boolean codigoGenerado,
            // true = el admin marco "Codigo generado" y "Codigo real" a la vez: trae los dos (sin esto,
            // codigoGenerado nulo esconde los generados BRD-). QA 2026-12-24.
            @RequestParam(required = false) Boolean todosLosCodigos,
            // Filtro por fecha de creacion (dia calendario, formato yyyy-MM-dd). Pensado sobre
            // todo para encontrar borradores de la carga rapida de imagenes, que nacen con un
            // codigo de barras al azar (BRD-XXXXXXXXXXXX) -- buscar "los de hoy" es la unica via
            // practica cuando hay muchos productos. fechaDesde=fechaHasta=hoy = "solo hoy".
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            // Categoria (palabra clave) del producto, sin importar mayusculas. Omitida = todas.
            @RequestParam(required = false) String categoria,
            // true = solo productos SIN categoria ("Otros"). Tiene prioridad sobre `categoria`.
            @RequestParam(required = false) Boolean sinCategoria,
            // true = los productos con stock > 0 primero y los agotados al final (el resto del orden no cambia).
            @RequestParam(required = false) Boolean stockPrimero,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "1") int page) {
        // 2026-12-15: el buscador de Productos (admin) pasa por las mismas reglas que el publico.
        String nombreOCodigoRevisado = TextoDeBusqueda.de(nombreOCodigo).valorONulo();
        String categoriaRevisada = TextoDeBusqueda.de(categoria).valorONulo();
        log.info("Admin: filtrar productos nombreOCodigo={} conStock={} conImagenes={} habilitado={} codigoGenerado={} todosLosCodigos={} fechaDesde={} fechaHasta={} page={} size={}",
                nombreOCodigoRevisado, conStock, conImagenes, habilitado, codigoGenerado, todosLosCodigos, fechaDesde, fechaHasta, page, size);
        return ResponseEntity.ok(this.pServiceImpl.filtrarProductosAdmin(
                nombreOCodigoRevisado, conStock, conImagenes, habilitado, codigoGenerado, todosLosCodigos, fechaDesde, fechaHasta, categoriaRevisada, sinCategoria, stockPrimero,
                Math.min(Math.max(size, 1), 200), Math.max(page, 1)));
    }

    @PutMapping("{id}/habilitar")
    public ResponseEntity<Map<String, Object>> habilitarDeshabilitarProducto(
            @PathVariable Integer id,
            @RequestParam boolean habilitar) {
        log.info("Cambiar estado habilitado del producto id={} habilitar={}", id, habilitar);
        this.pServiceImpl.habilitarDeshabilitarProducto(id, habilitar);
        return ResponseEntity.ok(Map.of(
                "id", id,
                "habilitado", habilitar,
                "mensaje", habilitar ? "Producto habilitado correctamente" : "Producto deshabilitado correctamente"
        ));
    }

    @PutMapping("admin/habilitar-lote")
    public ResponseEntity<ResponseGeneric<String>> habilitarDeshabilitarProductosLote(
            @Validated @RequestBody HabilitarLoteRequest request) {
        log.info("Admin: habilitar/deshabilitar productos en lote ids={} habilitar={}", request.getIds(), request.isHabilitar());
        this.pServiceImpl.habilitarDeshabilitarProductosLote(request.getIds(), request.isHabilitar());
        String mensaje = request.isHabilitar()
                ? "Productos habilitados correctamente"
                : "Productos deshabilitados correctamente";
        return ResponseEntity.ok(new ResponseGeneric<>(mensaje));
    }

    @GetMapping("admin/diagnostico-imagenes/{productoId}")
    public ResponseEntity<DiagnosticoImagenProductoDto> diagnosticarImagenesProducto(@PathVariable Integer productoId) {
        log.info("Diagnóstico de imágenes para producto id={}", productoId);
        return ResponseEntity.ok(this.pServiceImpl.diagnosticarImagenesProducto(productoId));
    }

    // sin-articulos es el nombre nuevo (renombre variante -> articulo, 2026-10-01); sin-variantes
    // sigue vivo. Las dos tienen la misma regla en SecurityConfig (accion descargar-excel).
    @GetMapping({"admin/sin-variantes/reporte", "admin/sin-articulos/reporte"})
    public ResponseEntity<byte[]> getReporteProductosSinVariantes() throws IOException {
        log.info("Admin: generar reporte de productos sin articulos");
        byte[] excel = this.pServiceImpl.generarReporteProductosSinVariantes();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDispositionFormData("attachment", "productos_sin_articulos.xlsx");
        return ResponseEntity.ok().headers(headers).body(excel);
    }

    // compartir-imagenes-articulos es el nombre nuevo (renombre variante -> articulo, 2026-10-01).
    @PostMapping({"/compartir-imagenes-variantes", "/compartir-imagenes-articulos"})
    public ResponseEntity<CompartirImagenesVarianteDto> diagnosticarImagenesProducto(@RequestBody CompartirImagenesVarianteDto compartirImagenesVarianteDto) {
        log.info("Compartir imagenes a articulos {}", compartirImagenesVarianteDto);
        return ResponseEntity.ok(this.pServiceImpl.compartirImagenesVarianteDto(compartirImagenesVarianteDto));
    }


}
