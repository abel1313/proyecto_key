package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * El cliente contesta con un número solo («5», «5 piezas», «mil») y el artículo es el que el bot le acaba de enseñar. Java puro: aquí solo se lee el
 * número y el código de barras que venía escrito; el artículo y su stock los revisa el sistema (R45, R78).
 */
public final class CantidadSuelta {

    private static final Pattern SOLO_UN_NUMERO = Pattern.compile("(\\d{1,5}|mil)\\s?(?:piezas?|pzs?|unidades)?\\s?[.!]{0,3}", Pattern.CASE_INSENSITIVE);
    /** «código de barras: LCC-368», «código de barras [LCC-368]», «cód. barras: *0910202634359*». Un código siempre trae algún número. */
    private static final Pattern CODIGO_DE_BARRAS = Pattern.compile("c[óo]d(?:igo|\\.)?(?: de)? barras\\s*:?[\\s*_\\[(«]{0,4}(?=[a-z#/_.-]{0,20}\\d)([a-z0-9#](?:[a-z0-9#/_.-]*[a-z0-9#])?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern NOMBRA_UN_CODIGO = Pattern.compile("\\bc[óo]d(?:igo\\b|\\.)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** La última pregunta le pide la cantidad, o le ofrece apartarlo o llevárselo: un número ahí son las piezas. */
    private static final Pattern PIDE_CUANTAS = Pattern.compile("cu[áa]nt[oa]s|apart|llev|agreg|anot|pedir", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private CantidadSuelta() {
    }

    /** Las piezas, si TODO el mensaje es un número de 1 o más; vacío si dice algo más. */
    public static Optional<Integer> leer(String texto) {
        Matcher m = SOLO_UN_NUMERO.matcher(texto == null ? "" : texto.strip());
        if (!m.matches()) {
            return Optional.empty();
        }
        int piezas = "mil".equalsIgnoreCase(m.group(1)) ? 1000 : Integer.parseInt(m.group(1));
        return piezas < 1 ? Optional.empty() : Optional.of(piezas);
    }

    /** El último código de barras escrito en ese mensaje del bot. */
    public static Optional<String> codigoEscrito(String delBot) {
        Matcher m = CODIGO_DE_BARRAS.matcher(delBot == null ? "" : delBot);
        String codigo = null;
        while (m.find()) {
            codigo = m.group(1);
        }
        return Optional.ofNullable(codigo);
    }

    /** El código del ÚNICO artículo que enseñó, si además terminó preguntando cuántas o si lo aparta. Con varios a la vista no se adivina de cuál son. */
    public static Optional<String> codigoDelQuePreguntaCuantas(String delBot) {
        if (delBot == null || NOMBRA_UN_CODIGO.matcher(delBot).results().count() != 1 || !PIDE_CUANTAS.matcher(ultimaPregunta(delBot)).find()) {
            return Optional.empty();
        }
        return codigoEscrito(delBot);
    }

    private static String ultimaPregunta(String delBot) {
        String antes = delBot.substring(0, Math.max(0, delBot.lastIndexOf('?')));
        int inicio = Math.max(Math.max(antes.lastIndexOf('?'), antes.lastIndexOf('.')), Math.max(antes.lastIndexOf('!'), antes.lastIndexOf('\n')));
        return antes.substring(inicio + 1);
    }
}
