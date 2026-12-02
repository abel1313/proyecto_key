package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Lo que ESTE mismo número de WhatsApp dio en un pedido anterior hecho por el bot (regla R17). Al modelo solo se le
 * muestra enmascarado; el dato real lo pone el sistema cuando el cliente confirma que lo quiere usar.
 *
 * @param direccion puede ser null
 */
public record DatosConocidos(String nombre, String correo, String direccion, String segundoNombre, String apellidoPaterno, String apellidoMaterno) {

    public DatosConocidos(String nombre, String correo, String direccion) {
        this(nombre, correo, direccion, null, null, null);
    }

    /**
     * Fase F: ¿el nombre que escribió el cliente es el de ese pedido anterior? Mismo primer nombre y todo lo que escribió está entre el nombre,
     * el segundo nombre y los apellidos de entonces (sin acentos ni mayúsculas). Solo así se le OFRECE reutilizar sus datos, sin enseñar ninguno.
     */
    public boolean coincideCon(String escrito) {
        java.util.List<String> dicho = palabras(escrito);
        java.util.List<String> propio = palabras(nombre);
        if (dicho.isEmpty() || propio.isEmpty() || !dicho.get(0).equals(propio.get(0))) {
            return false;
        }
        java.util.Set<String> todas = new java.util.HashSet<>(propio);
        todas.addAll(palabras(segundoNombre));
        todas.addAll(palabras(apellidoPaterno));
        todas.addAll(palabras(apellidoMaterno));
        return todas.containsAll(dicho);
    }

    private static java.util.List<String> palabras(String t) {
        if (t == null) {
            return java.util.List.of();
        }
        String n = java.text.Normalizer.normalize(t.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim();
        return n.isEmpty() ? java.util.List.of() : java.util.Arrays.asList(n.split("\\s+"));
    }

    /** {@code ana@correo.com} → {@code a***@correo.com}. */
    public String correoEnmascarado() {
        if (correo == null) {
            return "";
        }
        int arroba = correo.indexOf('@');
        if (arroba <= 0) {
            return "***";
        }
        return correo.charAt(0) + "***" + correo.substring(arroba);
    }

    /** Solo el inicio de la dirección: «Calle Hid***». */
    public String direccionParcial() {
        if (direccion == null || direccion.isBlank()) {
            return "";
        }
        String d = direccion.trim();
        return (d.length() <= 6 ? d.substring(0, Math.max(1, d.length() / 2)) : d.substring(0, 6)) + "***";
    }
}
