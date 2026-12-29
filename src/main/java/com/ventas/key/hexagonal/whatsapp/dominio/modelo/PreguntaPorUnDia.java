package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * R72: «¿Abren el 1 de enero?», «¿trabajan los domingos?», «¿a qué hora abren mañana?». Java puro: sin Spring ni base.
 *
 * <p>La IA contestaba con lo de ahorita («está cerrado») o daba el horario sin decir si ese día se abre. Los festivos se abren con el horario
 * que toca según el día de la semana (decisión del dueño, 2026-12-25), así que la respuesta siempre sale del horario del negocio. Solo cuenta
 * cuando el mensaje ENTERO es esa pregunta, de un solo día; lo demás sigue con la IA.</p>
 */
public final class PreguntaPorUnDia {

    private PreguntaPorUnDia() {
    }

    private static final Locale ES = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter DIA_Y_FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final DateTimeFormatter DIA_FECHA_Y_ANO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter SOLO_EL_DIA = DateTimeFormatter.ofPattern("EEEE", ES);
    /** Más lejos que esto la fecha se dice con su año («sábado 25 de diciembre de 2027»). */
    private static final int DIAS_PARA_DECIR_EL_ANO = 180;

    // ─────────────── cómo se dice un día (texto sin acentos ni signos) ───────────────

    private static final List<String> MESES = List.of("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre",
            "octubre", "noviembre", "diciembre");
    private static final List<String> DIAS = List.of("lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo");

    /** Días con nombre y fecha fija. */
    private static final Map<String, MonthDay> CON_NOMBRE = new LinkedHashMap<>();
    static {
        CON_NOMBRE.put("fin de ano|ultimo dia del ano|noche ?vieja|vispera de ano nuevo", MonthDay.of(12, 31));
        CON_NOMBRE.put("(?:dia de )?ano nuevo|primero de ano|primer dia del ano", MonthDay.of(1, 1));
        CON_NOMBRE.put("(?:dia de )?(?:los )?reyes(?: magos)?", MonthDay.of(1, 6));
        CON_NOMBRE.put("(?:dia de )?(?:la )?candelaria", MonthDay.of(2, 2));
        CON_NOMBRE.put("(?:dia de )?san valentin|dia del amor(?: y la amistad)?", MonthDay.of(2, 14));
        CON_NOMBRE.put("dia del nino", MonthDay.of(4, 30));
        CON_NOMBRE.put("dia del trabajo", MonthDay.of(5, 1));
        CON_NOMBRE.put("dia de las? (?:madres?|mamas?)", MonthDay.of(5, 10));
        CON_NOMBRE.put("dia de la independencia", MonthDay.of(9, 16));
        CON_NOMBRE.put("(?:dia de )?(?:los )?muertos", MonthDay.of(11, 2));
        CON_NOMBRE.put("dia de la virgen(?: de guadalupe)?", MonthDay.of(12, 12));
        CON_NOMBRE.put("noche ?buena", MonthDay.of(12, 24));
        CON_NOMBRE.put("(?:dia de )?navidad", MonthDay.of(12, 25));
    }

    private static final String DIA_DE_LA_SEMANA = "(?:lunes|martes|miercoles|jueves|viernes|sabados?|domingos?)";
    /** «El lunes» es uno; «los lunes» y «sábados» son todos. */
    private static final String UNO_DE_LA_SEMANA = "(?:los )?" + DIA_DE_LA_SEMANA + "(?: que viene| proximo)?";
    private static final String FECHA = "(?:\\d{1,2}|primero|1ro|1ero|uno)(?: del?)? (?:" + String.join("|", MESES) + "|setiembre)(?: (?:del? )?20\\d\\d)?";
    /** Días que cambian de fecha o son varios: se dice el horario completo. */
    private static final String FESTIVO = "(?:dias? )?(?:festivos?|feriados?)|dias? de (?:asueto|descanso)|puentes?|semana santa|dia de la (?:revolucion|constitucion)";
    private static final String UN_DIA = "(?:(?:para|en|el|los|este|estos|ese|proximo|dia|dias) )*?(?<dia>"
            + "(?:hoy|pasado manana|manana)(?: (?:que es )?" + DIA_DE_LA_SEMANA + ")?(?: (?:que es )?" + FECHA + ")?"
            + "|(?:" + DIA_DE_LA_SEMANA + " )?" + FECHA
            + "|(?:el|dia) \\d{1,2}"
            + "|sabados?(?: y| ni| o) (?:el |los |en )?domingos?|fin(?:es)? de semana|entre semana"
            + "|" + UNO_DE_LA_SEMANA
            + "|" + FESTIVO
            + "|" + String.join("|", CON_NOMBRE.keySet()) + ")";

    // ─────────────── la pregunta ───────────────

    private static final String QUIEN = "(?:(?:ustedes|la tienda|el local|el negocio|la tienda fisica|si|tambien|no) )*";
    private static final String A_QUE_HORA = "(?:(?:y )?(?:a|hasta|desde|de) que hora(?: a que hora)? |(?:en|con) que horario |que horario )?";
    private static final String ABREN = "(?:(?:(?:van|va) a |piensan |pueden )?(?:abrir|trabajar|atender|laborar|cerrar|descansar)"
            + "|(?:abren|abre|abriran|abrira|trabajan|trabajaran|laboran|laboraran|atienden|atenderan|cierran|cierra|cerraran|cerrara|descansan)"
            + "|(?:(?:estan|esta|estaran|estara|(?:van|va) a estar|tienen|tendran) )(?:abiert[oa]s?|cerrad[oa]s?|atendiendo|trabajando|laborando)"
            + "|(?:hay|habra|va a haber|tienen|tendran) (?:servicio|atencion))";
    private static final String HORARIO = "(?:(?:cual|cuales) (?:es|seria|sera|son) |que |tienen |hay )?(?:(?:el|su|un) )?horarios?(?: (?:tienen|tiene|tendran|tendra|hay|habra|manejan|es|sera|de|del|la tienda|atencion))*";
    private static final String AL_FINAL = "(?: (?:o no|o cierran|o descansan|o esta cerrado|o estan cerrados|o estara cerrado|o estaran cerrados|tambien|normal|normalmente|verdad|ustedes|la tienda|el local|el negocio))*";

    private static final Pattern DIA_AL_FINAL = PreguntasDelNegocio.entero(QUIEN + "(?:" + A_QUE_HORA + QUIEN + ABREN + "(?: (?:ustedes|la tienda|el local|el negocio))?|" + HORARIO + ") " + UN_DIA + AL_FINAL);
    private static final Pattern DIA_AL_PRINCIPIO = PreguntasDelNegocio.entero(QUIEN + UN_DIA + " " + QUIEN + "(?:" + A_QUE_HORA + QUIEN + ABREN + "|" + HORARIO + ")" + AL_FINAL);

    /** El día tal como lo escribió, o vacío si el mensaje no es esta pregunta. */
    private static Optional<String> loQueDijo(String clave) {
        for (Pattern p : List.of(DIA_AL_FINAL, DIA_AL_PRINCIPIO)) {
            Matcher m = p.matcher(clave);
            if (m.matches()) {
                return Optional.of(m.group("dia"));
            }
        }
        return Optional.empty();
    }

    /** ¿El mensaje entero pregunta si abren (o a qué hora) un día? */
    static boolean es(String clave) {
        return loQueDijo(clave).isPresent();
    }

    // ─────────────── la respuesta ───────────────

    /**
     * Sirve igual para «¿abren?», «¿cierran?» y «¿a qué hora abren?»: dice que ese día sí se abre y su horario. Vacío si no es esta pregunta o si
     * esa fecha no existe o ya pasó.
     */
    public static Optional<String> respuesta(String texto, HorarioDeAtencion horario, Instant ahora) {
        return loQueDijo(TextosDePedido.clave(texto)).flatMap(dia -> respuestaDelDia(dia, horario, ahora));
    }

    private static Optional<String> respuestaDelDia(String dia, HorarioDeAtencion horario, Instant ahora) {
        ZonedDateTime local = ahora.atZone(HorarioDeAtencion.ZONA_DEL_NEGOCIO);
        LocalDate hoy = local.toLocalDate();
        if (dia.matches(FESTIVO)) {
            return Optional.of(siAbrimos(dia.equals("semana santa") ? "En Semana Santa" : "En días festivos", "con el horario de siempre: de " + horario.aTexto()));
        }
        if (dia.matches("sabado.+domingos?|fin(?:es)? de semana")) {
            return Optional.of(siAbrimos("Los sábados y domingos", "de " + horario.deUnDia(DayOfWeek.SATURDAY)));
        }
        if (dia.equals("entre semana")) {
            return Optional.of(siAbrimos("De lunes a viernes", "de " + horario.deUnDia(DayOfWeek.MONDAY)));
        }
        if (dia.startsWith("pasado manana")) {
            return Optional.of(conSuDia("Pasado mañana ", hoy.plusDays(2), horario));
        }
        if (dia.startsWith("manana")) {
            return Optional.of(conSuDia("Mañana ", hoy.plusDays(1), horario));
        }
        if (dia.matches(UNO_DE_LA_SEMANA)) {
            String nombre = dia.replaceFirst("^los ", "").split(" ")[0];
            String singular = nombre.replaceAll("^(sabado|domingo)s$", "$1");
            DayOfWeek cual = DayOfWeek.of(DIAS.indexOf(singular) + 1);
            boolean todos = dia.startsWith("los ") || !nombre.equals(singular);
            String escrito = SOLO_EL_DIA.format(cual);
            return Optional.of(siAbrimos(todos ? "Los " + escrito + (escrito.endsWith("s") ? "" : "s") : "El " + escrito, "de " + horario.deUnDia(cual)));
        }
        return (dia.startsWith("hoy") ? Optional.of(hoy) : fecha(dia, hoy)).map(f -> f.equals(hoy) ? deHoy(horario, local)
                : siAbrimos("El " + (ChronoUnit.DAYS.between(hoy, f) > DIAS_PARA_DECIR_EL_ANO ? DIA_FECHA_Y_ANO : DIA_Y_FECHA).format(f),
                "de " + horario.deUnDia(f.getDayOfWeek())));
    }

    private static String conSuDia(String cuando, LocalDate fecha, HorarioDeAtencion horario) {
        return siAbrimos(cuando + SOLO_EL_DIA.format(fecha), "de " + horario.deUnDia(fecha.getDayOfWeek()));
    }

    /** Si hoy todavía no abre, lo dice; si ya abrió o ya cerró, la respuesta es la de «¿están abiertos ahorita?» (R67). */
    private static String deHoy(HorarioDeAtencion horario, ZonedDateTime local) {
        boolean faltaParaAbrir = !horario.abiertoEn(local.toInstant()) && local.toLocalTime().isBefore(horario.aperturaDe(local.getDayOfWeek()));
        return faltaParaAbrir ? siAbrimos("Hoy", "de " + horario.deUnDia(local.getDayOfWeek())) : PreguntasDelNegocio.siEstaAbierto(horario, local.toInstant());
    }

    private static String siAbrimos(String cuando, String horario) {
        return cuando + " sí abrimos, " + horario + " 😊 Por aquí te ayudo a cualquier hora 💖";
    }

    /** La siguiente vez que toca esa fecha (hoy cuenta); vacío si no existe («30 de febrero») o si dijo un año que ya pasó. */
    private static Optional<LocalDate> fecha(String dia, LocalDate hoy) {
        for (Map.Entry<String, MonthDay> e : CON_NOMBRE.entrySet()) {
            if (dia.matches(e.getKey())) {
                return Optional.of(siguiente(e.getValue(), hoy));
            }
        }
        Matcher m = Pattern.compile("(?:" + DIA_DE_LA_SEMANA + " )?(\\d{1,2}|primero|1ro|1ero|uno)(?: del?)? (\\p{L}+)(?: (?:del? )?(20\\d\\d))?").matcher(dia);
        try {
            if (m.matches()) {
                int numero = Character.isDigit(m.group(1).charAt(0)) ? Integer.parseInt(m.group(1).replaceAll("\\D", "")) : 1;
                int mes = MESES.indexOf(m.group(2).replace("setiembre", "septiembre")) + 1;
                if (m.group(3) == null) {
                    return Optional.of(siguiente(MonthDay.of(mes, numero), hoy));
                }
                return Optional.of(LocalDate.of(Integer.parseInt(m.group(3)), mes, numero)).filter(f -> !f.isBefore(hoy));
            }
            // «el 1», «el día 15»: el siguiente mes que tenga ese día.
            int numero = Integer.parseInt(dia.replaceAll("\\D", ""));
            for (int i = 0; i < 12; i++) {
                YearMonth mes = YearMonth.from(hoy).plusMonths(i);
                if (mes.isValidDay(numero) && !mes.atDay(numero).isBefore(hoy)) {
                    return Optional.of(mes.atDay(numero));
                }
            }
        } catch (DateTimeException | NumberFormatException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static LocalDate siguiente(MonthDay dia, LocalDate hoy) {
        int ano = hoy.getYear();
        while (!dia.isValidYear(ano) || dia.atYear(ano).isBefore(hoy)) { // 29 de febrero: el siguiente año bisiesto
            ano++;
        }
        return dia.atYear(ano);
    }
}
