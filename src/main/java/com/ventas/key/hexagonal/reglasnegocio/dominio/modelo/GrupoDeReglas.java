package com.ventas.key.hexagonal.reglasnegocio.dominio.modelo;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Las secciones de la pantalla «Reglas del negocio».
 */
public enum GrupoDeReglas {
    PEDIDOS("Plazos y reglas de pedidos"),
    REVISION("Revisión de ventas"),
    AUTOMATICOS("Tareas automáticas"),
    TEXTOS("Textos del ticket y de los bots");

    private final String titulo;

    GrupoDeReglas(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }
}
