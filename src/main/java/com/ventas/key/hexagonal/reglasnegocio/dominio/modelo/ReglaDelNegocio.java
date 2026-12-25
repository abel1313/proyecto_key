package com.ventas.key.hexagonal.reglasnegocio.dominio.modelo;

import com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion.ReglaInvalidaException;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>Cada número o texto del negocio que antes estaba escrito en el código (pedido del dueño 2026-12-22: «que todo lo que
 * tenemos sea configurable»). Cada regla trae su valor de fábrica, que es el que tenía el código: mientras nadie la cambie,
 * la app hace lo mismo que antes. Reglas del dominio:
 * <ul>
 *   <li><b>RN1</b> — Un número entero va entre su mínimo y su máximo.</li>
 *   <li><b>RN2</b> — Un sí/no solo acepta «true» o «false».</li>
 *   <li><b>RN3</b> — Un texto no va vacío ni pasa de su máximo de letras; se le quitan los espacios de las orillas.</li>
 *   <li><b>RN4</b> — Las presentaciones de los bots siguen diciendo que son un asistente virtual o automático, no una
 *   persona (regla de CLAUDE.md y lo pide Meta).</li>
 *   <li><b>RN5</b> — Si no hay valor guardado, o el guardado ya no cumple la regla, vale el de fábrica.</li>
 *   <li><b>RN6</b> — Solo las reglas marcadas como públicas las lee el front sin sesión.</li>
 * </ul>
 */
public enum ReglaDelNegocio {

    DIAS_PARA_RECOGER(GrupoDeReglas.PEDIDOS, TipoDeValor.ENTERO,
            "Días para recoger en tienda",
            "El cliente elige el día para recoger entre hoy y estos días. Si no elige, se queda el último.",
            "3", 1, 30, true, null),
    DIAS_PARA_ATRASAR_SIN_FECHA(GrupoDeReglas.PEDIDOS, TipoDeValor.ENTERO,
            "Días para que un pedido sin fecha cuente como atrasado",
            "Un pedido pendiente sin fecha para recoger sale como atrasado a partir de estos días de hecho.",
            "2", 1, 60, false, null),
    MESES_PARA_CANCELAR_PENDIENTE(GrupoDeReglas.PEDIDOS, TipoDeValor.ENTERO,
            "Meses para cancelar solo un pedido pendiente",
            "Se cuenta desde su fecha para recoger, o desde que se hizo si no tiene. Al cancelarse, el stock regresa.",
            "1", 1, 12, false, null),
    PORCENTAJE_ANTICIPO_FLORES(GrupoDeReglas.PEDIDOS, TipoDeValor.ENTERO,
            "Anticipo sugerido de flores eternas (%)",
            "Porcentaje del precio que se sugiere como anticipo al apartar un ramo.",
            "50", 0, 100, true, null),
    PAGO_EN_LINEA_CLIENTES(GrupoDeReglas.PEDIDOS, TipoDeValor.SI_NO,
            "Los clientes pueden pagar con tarjeta en línea",
            "Apagado: solo el administrador cobra con tarjeta. Prendido: al cliente le sale el cobro con tarjeta al hacer su pedido y en Mis pedidos.",
            "false", 0, 0, true, null),

    DIAS_AVISO_SIN_ENTREGAR(GrupoDeReglas.REVISION, TipoDeValor.ENTERO,
            "Días de un pedido pagado sin entregar para avisar",
            "Revisión de ventas avisa de los pedidos ya pagados que llevan estos días sin entregarse.",
            "14", 1, 365, false, null),
    DIAS_DEUDA_VENCIDA(GrupoDeReglas.REVISION, TipoDeValor.ENTERO,
            "Días sin abonar para que una deuda cuente como vencida",
            "Un Ir pagando sin abonos en estos días sale como deuda vencida en Revisión de ventas.",
            "30", 1, 365, false, null),
    DIAS_REVISION_POR_DEFECTO(GrupoDeReglas.REVISION, TipoDeValor.ENTERO,
            "Días que revisa Revisión de ventas si no eliges fechas",
            "Cuántos días hacia atrás revisa cuando dejas las fechas en blanco.",
            "90", 1, 730, false, null),

    MINUTOS_CERRAR_CHAT_INACTIVO(GrupoDeReglas.AUTOMATICOS, TipoDeValor.ENTERO,
            "Minutos sin mensajes para cerrar un chat en vivo",
            "El chat de la tienda se cierra solo después de estos minutos sin mensajes. El historial no se borra.",
            "5", 1, 240, false, null),
    SEGUNDOS_ESPERA_CHAT_HUMANO(GrupoDeReglas.AUTOMATICOS, TipoDeValor.ENTERO,
            "Segundos que el bot espera a que contestes en el chat en vivo",
            "Cuando atiendes tú el chat, el bot contesta si pasan estos segundos sin tu respuesta.",
            "25", 5, 600, false, null),

    TEXTO_GRACIAS_TICKET(GrupoDeReglas.TEXTOS, TipoDeValor.TEXTO,
            "Despedida del ticket",
            "Sale al final del ticket impreso y del que se manda por WhatsApp.",
            "¡Gracias por tu compra!", 1, 80, true, null),
    TEXTO_GARANTIA_TICKET(GrupoDeReglas.TEXTOS, TipoDeValor.TEXTO,
            "Garantía en el ticket",
            "Sale con letra chica debajo de la despedida del ticket impreso.",
            "Garantía de 90 días desde que lo recibes", 1, 120, true, null),
    PRESENTACION_WHATSAPP(GrupoDeReglas.TEXTOS, TipoDeValor.TEXTO,
            "Presentación del bot de WhatsApp",
            "Va después de «¡Hola!» en el primer mensaje. Tiene que decir que es una asistente virtual.",
            "Te atiende Jade, la asistente virtual de Novedades Jade 💖", 1, 150, false, "virtual"),
    PRESENTACION_REDES(GrupoDeReglas.TEXTOS, TipoDeValor.TEXTO,
            "Presentación del bot en Facebook e Instagram",
            "Va en el primer mensaje directo. Tiene que decir que es un asistente automático o virtual (lo pide Meta).",
            "Soy el asistente automático de Novedades Jade.", 1, 150, false, "automatic|virtual"),
    AVISO_CHAT_EN_VIVO(GrupoDeReglas.TEXTOS, TipoDeValor.TEXTO,
            "Aviso del chat en vivo cuando te pasa la conversación",
            "Lo lee el cliente de la tienda cuando el bot ya no puede seguir y te avisa a ti.",
            "En un momento te atendemos por aquí mismo 💖", 1, 150, false, null);

    private final GrupoDeReglas grupo;
    private final TipoDeValor tipo;
    private final String etiqueta;
    private final String ayuda;
    private final String valorDeFabrica;
    private final int minimo;
    private final int maximo;
    private final boolean publica;
    /** RN4: palabras (sin acentos, separadas por «|») de las que el texto tiene que llevar al menos una. */
    private final String palabraObligatoria;

    ReglaDelNegocio(GrupoDeReglas grupo, TipoDeValor tipo, String etiqueta, String ayuda, String valorDeFabrica,
                    int minimo, int maximo, boolean publica, String palabraObligatoria) {
        this.grupo = grupo;
        this.tipo = tipo;
        this.etiqueta = etiqueta;
        this.ayuda = ayuda;
        this.valorDeFabrica = valorDeFabrica;
        this.minimo = minimo;
        this.maximo = maximo;
        this.publica = publica;
        this.palabraObligatoria = palabraObligatoria;
    }

    public static Optional<ReglaDelNegocio> deClave(String clave) {
        if (clave == null) {
            return Optional.empty();
        }
        for (ReglaDelNegocio regla : values()) {
            if (regla.name().equalsIgnoreCase(clave.trim())) {
                return Optional.of(regla);
            }
        }
        return Optional.empty();
    }

    /** RN1 a RN4: devuelve el valor como se guarda, o lanza {@link ReglaInvalidaException} con lo que está mal. */
    public String validar(String valorNuevo) {
        if (valorNuevo == null || valorNuevo.isBlank()) {
            throw new ReglaInvalidaException("«" + etiqueta + "» no puede quedar vacío");
        }
        String valor = valorNuevo.trim();
        return switch (tipo) {
            case ENTERO -> validarEntero(valor);
            case SI_NO -> validarSiNo(valor);
            case TEXTO -> validarTexto(valor);
        };
    }

    /** RN5: el valor guardado si cumple la regla; si no, el de fábrica. */
    public String valorQueVale(String valorGuardado) {
        if (valorGuardado == null) {
            return valorDeFabrica;
        }
        try {
            return validar(valorGuardado);
        } catch (ReglaInvalidaException e) {
            return valorDeFabrica;
        }
    }

    private String validarEntero(String valor) {
        int numero;
        try {
            numero = Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new ReglaInvalidaException("«" + etiqueta + "» tiene que ser un número entero, sin decimales");
        }
        if (numero < minimo || numero > maximo) {
            throw new ReglaInvalidaException(String.format("«%s» va de %d a %d; pusiste %d", etiqueta, minimo, maximo, numero));
        }
        return Integer.toString(numero);
    }

    private String validarSiNo(String valor) {
        String minusculas = valor.toLowerCase(Locale.ROOT);
        if (!minusculas.equals("true") && !minusculas.equals("false")) {
            throw new ReglaInvalidaException("«" + etiqueta + "» solo puede ser sí o no");
        }
        return minusculas;
    }

    private String validarTexto(String valor) {
        int letras = valor.codePointCount(0, valor.length());
        if (letras > maximo) {
            throw new ReglaInvalidaException(String.format("«%s» mide %d letras y el máximo es %d", etiqueta, letras, maximo));
        }
        if (palabraObligatoria != null && !llevaAlgunaPalabra(valor)) {
            throw new ReglaInvalidaException("«" + etiqueta + "» tiene que decir que es un asistente "
                    + (palabraObligatoria.contains("automatic") ? "automático o virtual" : "virtual")
                    + ", no una persona");
        }
        return valor;
    }

    private boolean llevaAlgunaPalabra(String valor) {
        String sinAcentos = Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        for (String palabra : palabraObligatoria.split("\\|")) {
            if (sinAcentos.contains(palabra)) {
                return true;
            }
        }
        return false;
    }

    public GrupoDeReglas grupo() {
        return grupo;
    }

    public TipoDeValor tipo() {
        return tipo;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public String ayuda() {
        return ayuda;
    }

    public String valorDeFabrica() {
        return valorDeFabrica;
    }

    public int minimo() {
        return minimo;
    }

    public int maximo() {
        return maximo;
    }

    public boolean publica() {
        return publica;
    }
}
