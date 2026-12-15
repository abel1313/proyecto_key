package com.ventas.key.mis.productos.models;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lo que devuelve GET /v1/productos/findById/{id} (pantalla Detalle de producto,
 * Actualizar y el modal Independizar de artículos).
 *
 * 2026-12-15: el precio se llamaba {@code getPrecioVenta}, así que el JSON salía como
 * "getPrecioVenta" y el Detalle mostraba el precio vacío. Ahora es {@code precioVenta}.
 * También se agregan marca y contenido, que el Detalle no podía mostrar.
 */
@Setter
@Getter
@NoArgsConstructor
public class ProductoResumen {
    private int idProducto;
    private String nombre;
    private String descripcion;
    private int stock;
    private Double precioVenta;
    private String codigoBarras;
    private String marca;
    private String contenido;
    private boolean habilitado;
    private PalabraClaveResumenDto palabraClave;

    public ProductoResumen(int idProducto, String nombre, String descripcion, int stock,
                           Double precioVenta, String codigoBarras,
                           String marca, String contenido, char habilitado,
                           Integer pkId, String pkNombre) {
        this.idProducto = idProducto;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.stock = stock;
        this.precioVenta = precioVenta;
        this.codigoBarras = codigoBarras;
        this.marca = marca;
        this.contenido = contenido;
        this.habilitado = habilitado == '1';
        this.palabraClave = pkId != null ? new PalabraClaveResumenDto(pkId, pkNombre) : null;
    }
}
