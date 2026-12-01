package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/** R35 — Los pasos fijos con los que el sistema pregunta quién hace el pedido y quién lo recibe, en este orden. */
public enum PasoDeIdentidad {
    /** «¿Tú haces el pedido y tú mismo lo recibes?» (sí / no). */
    MISMO_QUE_RECIBE,
    /** «¿Cómo se llama la persona que lo recibe?» (un solo texto libre → «Nombre de quien recibe»). */
    NOMBRE_DE_QUIEN_RECIBE,
    /** «¿Cuál es tu nombre?» (solo el primer nombre). */
    NOMBRE,
    /** Solo si escribió varias palabras: «¿ahí ya vienen tus apellidos?» (sí / no). Así no se adivina cómo partirlo. */
    NOMBRE_TRAE_APELLIDOS,
    /** «¿Tienes segundo nombre?» (sí / no, o lo escribe directo). */
    TIENE_SEGUNDO_NOMBRE,
    /** «¿Cuál es tu segundo nombre?» */
    SEGUNDO_NOMBRE,
    /** «¿Quieres darnos tus apellidos?» (opcional). */
    QUIERE_APELLIDOS,
    /** «¿Cuál es tu apellido paterno?» */
    APELLIDO_PATERNO,
    /** «¿Y tu apellido materno?» */
    APELLIDO_MATERNO
}
