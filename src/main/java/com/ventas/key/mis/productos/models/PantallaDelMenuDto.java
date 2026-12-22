package com.ventas.key.mis.productos.models;

// Una pantalla que la persona con sesión puede ver, con el grupo del menú en el que va
// (2026-12-14, falla 1.1.3 de QA de Perfiles y menús). El menú izquierdo del front es una lista
// fija; con esto pinta también los menús y pantallas que se den de alta en Gestión de menús.
// grupo / grupoIcono / grupoOrden son null cuando la pantalla no tiene grupo (va suelta).
// descripcion (2026-12-22) es el texto que sale al pasar el mouse sobre la pantalla en el menú.
public record PantallaDelMenuDto(
        String nombre,
        String ruta,
        String icono,
        Integer orden,
        Integer grupoId,
        String grupo,
        String grupoIcono,
        Integer grupoOrden,
        String descripcion) {
}
