package com.ventas.key.hexagonal.cinta.dominio.modelo;

import com.ventas.key.hexagonal.cinta.dominio.excepcion.FraseDeCintaInvalidaException;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Las reglas de la cinta de anuncios (pedido del dueño, 2026-12-16):
 * <ul>
 *   <li>C1: una frase sin liga se ve mientras esté encendida (como siempre).</li>
 *   <li>C2: una frase ligada a la campaña o a un descuento por cantidad se ve SOLO mientras esa promoción esté activa hoy (encendida y
 *       dentro de sus fechas). Si la promoción se apaga, se vence o se borra, la frase deja de verse sola, sin que nadie la toque.</li>
 *   <li>C3: el texto y la explicación no llevan código (etiquetas o {@code javascript:}); el texto cabe en 120 y la explicación en 300.</li>
 *   <li>C4: una frase de un descuento por cantidad nunca le dice «grupo» al cliente (al dueño no le gusta esa palabra en la tienda).</li>
 * </ul>
 */
public final class ReglasDeLaCinta {

    public static final int LARGO_MAXIMO_DEL_TEXTO = 120;
    public static final int LARGO_MAXIMO_DE_LA_EXPLICACION = 300;
    /** Cuántos productos de un descuento se listan al darle clic; los demás se cuentan («y 5 más»). */
    public static final int MAXIMO_DE_ARTICULOS_A_MOSTRAR = 12;

    /** Algo que parece una etiqueta HTML ({@code <b>}, {@code <script}, {@code </}, {@code <!}) o un {@code javascript:}. Mismo criterio que grupos y campañas. */
    private static final Pattern ETIQUETA_O_SCRIPT = Pattern.compile("<\\s*[a-zA-Z!/?]|javascript\\s*:", Pattern.CASE_INSENSITIVE);
    private static final Pattern CARACTER_DE_CONTROL = Pattern.compile("\\p{Cntrl}");
    /** En la explicación sí se valen los saltos de línea; cualquier otro carácter de control no. */
    private static final Pattern CONTROL_QUE_NO_ES_SALTO_DE_LINEA = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r]]");
    private static final Pattern PALABRA_GRUPO = Pattern.compile("\\bgrupos?\\b");
    private static final Pattern MARCAS_DE_ACENTO = Pattern.compile("\\p{M}");

    private ReglasDeLaCinta() {
    }

    /** C3 y C4. Se exige al crear o cambiar una frase; lanza {@link FraseDeCintaInvalidaException} con el primer problema. */
    public static void exigirFraseValida(FraseDeCinta frase) {
        String texto = frase.texto();
        if (texto == null || texto.isBlank()) {
            throw new FraseDeCintaInvalidaException("Escribe el texto de la frase.");
        }
        if (texto.length() > LARGO_MAXIMO_DEL_TEXTO) {
            throw new FraseDeCintaInvalidaException("El texto no puede pasar de " + LARGO_MAXIMO_DEL_TEXTO + " caracteres.");
        }
        if (CARACTER_DE_CONTROL.matcher(texto).find()) {
            throw new FraseDeCintaInvalidaException("El texto tiene caracteres no permitidos (saltos de línea o tabuladores).");
        }
        if (ETIQUETA_O_SCRIPT.matcher(texto).find()) {
            throw new FraseDeCintaInvalidaException("El texto no puede llevar código. Escribe solo la frase.");
        }
        String explicacion = frase.explicacion();
        if (explicacion != null) {
            if (explicacion.length() > LARGO_MAXIMO_DE_LA_EXPLICACION) {
                throw new FraseDeCintaInvalidaException("La explicación no puede pasar de " + LARGO_MAXIMO_DE_LA_EXPLICACION + " caracteres.");
            }
            if (CONTROL_QUE_NO_ES_SALTO_DE_LINEA.matcher(explicacion).find()) {
                throw new FraseDeCintaInvalidaException("La explicación tiene caracteres no permitidos (tabuladores u otros invisibles).");
            }
            if (ETIQUETA_O_SCRIPT.matcher(explicacion).find()) {
                throw new FraseDeCintaInvalidaException("La explicación no puede llevar código. Escribe solo el texto.");
            }
        }
        if (frase.liga().esDescuentoPorCantidad() && (diceGrupo(texto) || diceGrupo(explicacion))) {
            throw new FraseDeCintaInvalidaException("En la tienda no se usa la palabra «grupo». Escribe, por ejemplo, «Llevando 3 piezas, cada una a $99».");
        }
    }

    /** ¿El texto dice «grupo» o «grupos», con o sin acento y en mayúsculas o minúsculas? */
    public static boolean diceGrupo(String texto) {
        if (texto == null) {
            return false;
        }
        String sinAcentos = MARCAS_DE_ACENTO.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return PALABRA_GRUPO.matcher(sinAcentos.toLowerCase(java.util.Locale.ROOT)).find();
    }

    /**
     * C1 y C2: de las frases encendidas (ya en su orden), las que se ven hoy. {@code campanaVigente} es la campaña que vale hoy, si hay;
     * {@code descuentosVigentes} son los descuentos por cantidad que valen hoy, por id.
     */
    public static List<FraseVisible> visibles(List<FraseDeCinta> encendidas, Optional<PromocionVigente> campanaVigente,
                                              Map<Integer, PromocionVigente> descuentosVigentes) {
        List<FraseVisible> salida = new ArrayList<>();
        for (FraseDeCinta frase : encendidas) {
            if (!frase.encendida()) {
                continue;
            }
            LigaDeFrase liga = frase.liga();
            if (!liga.estaLigada()) {
                salida.add(new FraseVisible(frase.id(), frase.texto(), frase.orden(), frase.explicacion(), null));
                continue;
            }
            Optional<PromocionVigente> promocion = liga.tipo() == TipoDePromocion.CAMPANA
                    ? campanaVigente.filter(campana -> Objects.equals(liga.promocionId(), campana.id()))
                    : Optional.ofNullable(descuentosVigentes.get(liga.promocionId()));
            promocion.ifPresent(p -> salida.add(new FraseVisible(frase.id(), frase.texto(), frase.orden(), frase.explicacion(), p)));
        }
        return salida;
    }
}
