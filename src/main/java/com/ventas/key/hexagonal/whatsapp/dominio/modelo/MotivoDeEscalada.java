package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/** Por qué una conversación necesita a una persona (va en el aviso por correo). */
public enum MotivoDeEscalada {
    /** El cliente lo pidió («quiero hablar con una persona», o un «sí» a «¿quieres que te atienda una persona?»): el bot se aparta (R10). */
    PIDIO_UNA_PERSONA("El cliente pidió hablar con una persona"),
    /**
     * La IA no supo algo (costo de envío, una política, su clave de rastreo…) y el cliente NO pidió una persona: se le avisa que una
     * persona se lo confirma, la conversación queda marcada y el bot NO se aparta (sigue contestando lo demás). Hallazgo #3 del 2026-12-03.
     */
    PREGUNTA_PARA_UNA_PERSONA("El cliente preguntó algo que el asistente no sabe contestar (o que una persona debe revisar); "
            + "al cliente se le avisó que una persona se lo confirma y el asistente sigue contestando lo demás"),
    /**
     * El cliente preguntó por un pedido que YA se hizo («cuánto debo», «dónde está mi pedido», «cuándo me lo entregan», «quiero cancelar mi pedido»).
     * El bot no sabe nada de pedidos hechos: se le dice con cortesía que un administrador se comunica con él y se avisa al administrador
     * (pantalla y correo). El bot NO se aparta (2026-12-11, pedido del dueño).
     */
    PREGUNTO_POR_SU_PEDIDO("El cliente preguntó por un pedido que ya hizo (saldo, entrega, cancelarlo o cambiarlo); "
            + "el asistente no sabe de pedidos hechos: al cliente se le avisó que un administrador se comunica con él"),
    MANDO_UN_ADJUNTO("El cliente mandó una foto, audio u otro archivo que el asistente no puede leer"),
    FALLO_EL_ASISTENTE("El asistente no pudo contestar (falló o dijo algo que no debe decir)");

    private final String descripcion;

    MotivoDeEscalada(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
