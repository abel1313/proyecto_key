package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/** Fase C — Los pasos fijos con los que el SISTEMA pide el resto de los datos del pedido (después de la identidad), en este orden. */
public enum PasoDeDatos {
    /** Lugar de entrega: lista numerada del catálogo (o recoger en el local). */
    LUGAR,
    /** Forma de pago: 1 Apartado, 2 Ir pagando. */
    FORMA_DE_PAGO,
    /** Teléfono: el mismo número de WhatsApp («sí») o 10 dígitos. */
    TELEFONO,
    /** Correo electrónico. */
    CORREO,
    /** «Anoté tal correo, ¿está bien?» (sí / no). */
    CONFIRMAR_CORREO,
    /** Nota opcional para el pedido. */
    NOTA,
    /** Aviso de privacidad (sí / no). */
    PRIVACIDAD
}
