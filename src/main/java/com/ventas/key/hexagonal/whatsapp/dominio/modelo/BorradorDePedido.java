package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * El pedido ya validado por el sistema y a la espera de que el cliente conteste «sí» (regla R16). Todo lo que trae
 * (nombres de artículos, precios, lugar) salió de la base; lo único que viene del cliente son sus datos de contacto.
 *
 * @param telefono       10 dígitos
 * @param lugar          null cuando recoge en el local y el catálogo no tiene esa fila
 * @param urlWhatsapp    liga directa a su WhatsApp ({@code https://wa.me/<número>})
 * @param resumenEnviadoEn hora en que el resumen SALIÓ al cliente (null = todavía no salió: un borrador así no se guarda)
 * @param aceptaPrivacidad aceptó el aviso de privacidad (R25): con campaña vigente se le crea su QR
 * @param irPagando      dijo que quiere ir pagando: el pedido igual es Apartado, con una nota para el dueño
 */
public record BorradorDePedido(List<LineaDePedido> lineas, String nombre, String telefono, String correo,
                               String recibe, String direccion, LugarDeEntrega lugar, boolean recogerEnLocal,
                               String observacionesCliente, boolean irPagando, String telefonoWhatsapp,
                               String urlWhatsapp, Instant creadoEn, Instant resumenEnviadoEn,
                               boolean aceptaPrivacidad, String segundoNombre, String apellidoPaterno,
                               String apellidoMaterno, AvanceEnCampana campana) {

    /** Sin el avance de campaña. */
    public BorradorDePedido(List<LineaDePedido> lineas, String nombre, String telefono, String correo,
                            String recibe, String direccion, LugarDeEntrega lugar, boolean recogerEnLocal,
                            String observacionesCliente, boolean irPagando, String telefonoWhatsapp,
                            String urlWhatsapp, Instant creadoEn, Instant resumenEnviadoEn,
                            boolean aceptaPrivacidad, String segundoNombre, String apellidoPaterno, String apellidoMaterno) {
        this(lineas, nombre, telefono, correo, recibe, direccion, lugar, recogerEnLocal, observacionesCliente, irPagando,
                telefonoWhatsapp, urlWhatsapp, creadoEn, resumenEnviadoEn, aceptaPrivacidad, segundoNombre, apellidoPaterno,
                apellidoMaterno, null);
    }

    /** Sin los datos opcionales del cliente. */
    public BorradorDePedido(List<LineaDePedido> lineas, String nombre, String telefono, String correo,
                            String recibe, String direccion, LugarDeEntrega lugar, boolean recogerEnLocal,
                            String observacionesCliente, boolean irPagando, String telefonoWhatsapp,
                            String urlWhatsapp, Instant creadoEn, Instant resumenEnviadoEn, boolean aceptaPrivacidad) {
        this(lineas, nombre, telefono, correo, recibe, direccion, lugar, recogerEnLocal, observacionesCliente, irPagando,
                telefonoWhatsapp, urlWhatsapp, creadoEn, resumenEnviadoEn, aceptaPrivacidad, null, null, null, null);
    }

    public BorradorDePedido {
        lineas = List.copyOf(lineas);
    }

    public BorradorDePedido conResumenEnviado(Instant cuando) {
        return new BorradorDePedido(lineas, nombre, telefono, correo, recibe, direccion, lugar, recogerEnLocal,
                observacionesCliente, irPagando, telefonoWhatsapp, urlWhatsapp, creadoEn, cuando, aceptaPrivacidad,
                segundoNombre, apellidoPaterno, apellidoMaterno, campana);
    }

    /** Nombre, segundo nombre y apellidos que haya dado (R35), para el resumen. */
    public String nombreCompleto() {
        StringBuilder sb = new StringBuilder();
        for (String p : new String[]{nombre, segundoNombre, apellidoPaterno, apellidoMaterno}) {
            if (p != null && !p.isBlank()) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(p.trim());
            }
        }
        return sb.toString();
    }

    public double total() {
        return lineas.stream().mapToDouble(LineaDePedido::subtotal).sum();
    }

    /** El total que se le muestra al cliente (con precio de campaña en las líneas que le toca). */
    public double totalMostrado() {
        return lineas.stream().mapToDouble(LineaDePedido::subtotalMostrado).sum();
    }

    public boolean vigente(Instant ahora, Duration duracion) {
        return creadoEn != null && ahora.isBefore(creadoEn.plus(duracion));
    }

    /** Lo que se guarda en «observaciones» del pedido (regla R19). */
    public String observaciones() {
        StringBuilder sb = new StringBuilder("Pedido hecho por WhatsApp +").append(telefonoWhatsapp);
        if (observacionesCliente != null && !observacionesCliente.isBlank()) {
            sb.append(" | Nota del cliente: ").append(observacionesCliente.trim());
        }
        if (campana != null && campana.hayMeta()) {
            sb.append(" | ").append(campana.texto());
        }
        if (irPagando) {
            sb.append(" | Pedido Ir pagando: sin precio de campaña; acordar entrega y abonos con el cliente");
        }
        return sb.toString();
    }
}
