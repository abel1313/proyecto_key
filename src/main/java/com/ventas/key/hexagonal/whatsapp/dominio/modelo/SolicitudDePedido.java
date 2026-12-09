package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.List;

/**
 * Lo que el modelo de IA escribió en la marca {@code ##PEDIDO{...}##} cuando ya tiene los datos del cliente.
 * Todo es texto sin validar: puede venir incompleto, mal escrito o inventado (regla R16). El precio NO viaja aquí
 * a propósito: nunca lo decide el modelo.
 *
 * @param usarTelefonoDeWhatsapp el cliente confirmó que lo contacten al número desde el que escribe
 * @param recogerEnLocal         el cliente recoge en el local (no hay lugar de entrega ni dirección)
 * @param irPagando              el cliente dijo que quiere ir pagando o dar un enganche (el pedido igual nace Apartado)
 * @param usarDatosPrevios       el cliente confirmó usar el nombre y el correo (y la dirección si no escribió otra) que ya dio
 *                               antes desde ESTE número: el modelo solo los ve enmascarados, el sistema pone los reales
 * @param aceptaPrivacidad       el cliente contestó que acepta el aviso de privacidad (R25): solo con esto se le crea su QR de campaña
 */
public record SolicitudDePedido(List<LineaSolicitada> articulos, String nombre, boolean usarTelefonoDeWhatsapp,
                                String telefono, String correo, String recibe, String direccion, String lugar,
                                boolean recogerEnLocal, String observaciones, boolean irPagando,
                                boolean usarDatosPrevios, boolean aceptaPrivacidad,
                                String segundoNombre, String apellidoPaterno, String apellidoMaterno) {

    /** Sin los datos opcionales del cliente (segundo nombre y apellidos). */
    public SolicitudDePedido(List<LineaSolicitada> articulos, String nombre, boolean usarTelefonoDeWhatsapp,
                             String telefono, String correo, String recibe, String direccion, String lugar,
                             boolean recogerEnLocal, String observaciones, boolean irPagando,
                             boolean usarDatosPrevios, boolean aceptaPrivacidad) {
        this(articulos, nombre, usarTelefonoDeWhatsapp, telefono, correo, recibe, direccion, lugar, recogerEnLocal, observaciones,
                irPagando, usarDatosPrevios, aceptaPrivacidad, null, null, null);
    }

    public SolicitudDePedido {
        articulos = articulos == null ? List.of() : List.copyOf(articulos);
    }

    /**
     * R35: la misma solicitud con la identidad que preguntó el SISTEMA. Lo que haya escrito la IA en nombre, segundo nombre, apellidos
     * y quién recibe se reemplaza (la IA no los puede cambiar ni borrar).
     */
    public SolicitudDePedido conIdentidad(IdentidadDelPedido id) {
        return new SolicitudDePedido(articulos, id.nombre(), usarTelefonoDeWhatsapp, telefono, correo, id.quienRecibe(), direccion, lugar,
                recogerEnLocal, observaciones, irPagando, usarDatosPrevios, aceptaPrivacidad, id.segundoNombreONada(),
                id.apellidoPaternoONada(), id.apellidoMaternoONada());
    }

    /** La misma solicitud con la forma de pago que ELIGIÓ el cliente (la recuerda el sistema, no la IA). */
    public SolicitudDePedido conIrPagando(boolean ir) {
        return new SolicitudDePedido(articulos, nombre, usarTelefonoDeWhatsapp, telefono, correo, recibe, direccion, lugar,
                recogerEnLocal, observaciones, ir, usarDatosPrevios, aceptaPrivacidad, segundoNombre, apellidoPaterno, apellidoMaterno);
    }

    /** La misma solicitud con otros artículos (los de la venta en curso cuando el modelo no los repite en la marca). */
    public SolicitudDePedido conArticulos(List<LineaSolicitada> nuevos) {
        return new SolicitudDePedido(nuevos, nombre, usarTelefonoDeWhatsapp, telefono, correo, recibe, direccion, lugar,
                recogerEnLocal, observaciones, irPagando, usarDatosPrevios, aceptaPrivacidad, segundoNombre, apellidoPaterno, apellidoMaterno);
    }
}
