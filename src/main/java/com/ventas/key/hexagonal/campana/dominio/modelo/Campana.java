package com.ventas.key.hexagonal.campana.dominio.modelo;

import com.ventas.key.hexagonal.campana.dominio.excepcion.CampanaInvalidaException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>Una campaña de juguetes (diseño en {@code PLAN_CAMPANAS_Y_PRECIOS.md}): un evento con nombre y fechas, una meta de monto y los productos
 * con su precio de campaña. Solo una campaña puede estar activa a la vez (lo cuida quien guarda). Está <b>vigente</b> cuando está encendida y hoy
 * cae dentro de sus fechas (los dos extremos incluidos): solo entonces aparece algo en Venta directa.
 *
 * @param id        {@code null} mientras no se guarda
 * @param metaMonto lo que tiene que juntar una persona comprando en el evento (sin contar los juguetes de la campaña) para ser recurrente; 0 = sin meta
 */
public record Campana(Integer id, String nombre, LocalDate fechaInicio, LocalDate fechaFin, boolean activa, BigDecimal metaMonto,
                      List<PrecioDeCampana> precios, String descripcion) {

    /** Sin descripción (como eran las campañas antes de que existiera ese campo). */
    public Campana(Integer id, String nombre, LocalDate fechaInicio, LocalDate fechaFin, boolean activa, BigDecimal metaMonto,
                   List<PrecioDeCampana> precios) {
        this(id, nombre, fechaInicio, fechaFin, activa, metaMonto, precios, null);
    }

    public Campana {
        if (nombre == null || nombre.isBlank()) {
            throw new CampanaInvalidaException("La campaña necesita un nombre.");
        }
        nombre = nombre.trim();
        if (nombre.length() > LARGO_MAXIMO_NOMBRE) {
            // La columna es VARCHAR(100): sin esto la base lo rechazaba con un mensaje que hablaba de productos repetidos.
            throw new CampanaInvalidaException("El nombre de la campaña no puede pasar de " + LARGO_MAXIMO_NOMBRE + " letras.");
        }
        if (fechaInicio == null || fechaFin == null) {
            throw new CampanaInvalidaException("La campaña necesita fecha de inicio y fecha de fin.");
        }
        if (fechaInicio.isAfter(fechaFin)) {
            throw new CampanaInvalidaException("La fecha de inicio no puede ser después de la fecha de fin.");
        }
        if (metaMonto == null) {
            metaMonto = BigDecimal.ZERO;
        }
        if (metaMonto.signum() < 0) {
            throw new CampanaInvalidaException("La meta de monto no puede ser negativa.");
        }
        metaMonto = metaMonto.setScale(2, java.math.RoundingMode.HALF_UP);
        if (metaMonto.compareTo(MONTO_MAXIMO) > 0) {
            throw new CampanaInvalidaException("La meta de monto es demasiado grande.");
        }
        // Puede quedar sin productos si el catálogo los borró; para guardarla con cambios, el caso de uso exige al menos uno.
        precios = precios == null ? List.of() : precios;
        Set<Integer> vistos = new HashSet<>();
        for (PrecioDeCampana p : precios) {
            if (!vistos.add(p.productoId())) {
                throw new CampanaInvalidaException("El producto " + (p.nombre() == null ? p.productoId() : "«" + p.nombre() + "»") + " está repetido en la campaña.");
            }
        }
        precios = List.copyOf(precios);
        // La descripción la escribe el dueño con sus palabras y es lo ÚNICO que el bot de WhatsApp dice sobre de qué trata la campaña.
        descripcion = descripcion == null || descripcion.isBlank() ? null : descripcion.trim();
        if (descripcion != null && descripcion.length() > LARGO_MAXIMO_DESCRIPCION) {
            throw new CampanaInvalidaException("La descripción de la campaña no puede pasar de " + LARGO_MAXIMO_DESCRIPCION + " letras.");
        }
    }

    /** Largo de la columna {@code campana.nombre}. */
    public static final int LARGO_MAXIMO_NOMBRE = 100;
    /** Largo de la descripción (columna TEXT; tope para que el aviso del bot no se vuelva enorme). */
    public static final int LARGO_MAXIMO_DESCRIPCION = 3000;

    /** Lo más que cabe en una columna DECIMAL(10,2). */
    public static final BigDecimal MONTO_MAXIMO = new BigDecimal("99999999.99");

    /** Saltos de línea, tabuladores y demás caracteres de control: en el nombre no van (se ve en una sola línea en la lista y en el bot). */
    private static final Pattern CARACTER_DE_CONTROL = Pattern.compile("\\p{Cntrl}");
    /** En la descripción sí van saltos de línea y tabuladores (el dueño escribe párrafos); el resto de los caracteres de control no. */
    private static final Pattern CARACTER_DE_CONTROL_SIN_SALTOS = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");
    /** Una etiqueta HTML ({@code <b>}, {@code <script>}, {@code </x>}, {@code <!--}) o un enlace {@code javascript:}: la misma regla que el buscador. */
    private static final Pattern ETIQUETA_O_SCRIPT = Pattern.compile("<\\s*[a-zA-Z!/?]|javascript\\s*:", Pattern.CASE_INSENSITIVE);

    /**
     * Reglas de texto al CREAR o CAMBIAR una campaña (2026-12-15). No van en el constructor: una campaña vieja con un nombre que hoy ya no se
     * aceptaría se sigue listando, apagando y borrando; solo no se puede guardar así. La descripción es lo único que el bot de WhatsApp dice de la
     * campaña, por eso tampoco lleva código.
     */
    public void exigirTextosValidos() {
        if (CARACTER_DE_CONTROL.matcher(nombre).find()) {
            throw new CampanaInvalidaException("El nombre de la campaña tiene caracteres no permitidos (saltos de línea o tabuladores).");
        }
        if (ETIQUETA_O_SCRIPT.matcher(nombre).find()) {
            throw new CampanaInvalidaException("El nombre de la campaña no puede llevar código. Escribe solo el nombre.");
        }
        if (descripcion == null) {
            return;
        }
        if (CARACTER_DE_CONTROL_SIN_SALTOS.matcher(descripcion).find()) {
            throw new CampanaInvalidaException("La descripción de la campaña tiene caracteres no permitidos.");
        }
        if (ETIQUETA_O_SCRIPT.matcher(descripcion).find()) {
            throw new CampanaInvalidaException("La descripción de la campaña no puede llevar código. Escribe solo el texto.");
        }
    }

    /** ¿Aparece hoy en Venta directa? Encendida y dentro de sus fechas. */
    public boolean vigenteEn(LocalDate hoy) {
        return activa && !hoy.isBefore(fechaInicio) && !hoy.isAfter(fechaFin);
    }

    public Optional<PrecioDeCampana> precioDe(int productoId) {
        return precios.stream().filter(p -> p.productoId() == productoId).findFirst();
    }
}
