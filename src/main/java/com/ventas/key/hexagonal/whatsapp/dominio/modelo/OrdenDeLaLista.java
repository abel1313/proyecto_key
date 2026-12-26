package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Qué va primero y qué no va en una lista que arma el sistema para «ver» artículos (R59). Java puro: sin Spring ni base.
 * <ul>
 *   <li>«bolsa»: primero lo que se LLAMA bolsa («BOLSA GUESS») y después lo que solo la menciona («ESCURRIDOR BOLSA»).</li>
 *   <li>«niño» solo dice PARA QUIÉN es, no qué artículo: dentro de una categoría vale toda ella, sin lo que diga «niña».</li>
 * </ul>
 */
public final class OrdenDeLaLista {

    private static final Set<String> DE_EL = Set.of("nino", "ninos", "nene", "nenes", "hombre", "hombres", "caballero", "caballeros");
    private static final Set<String> DE_ELLA = Set.of("nina", "ninas", "nena", "nenas", "mujer", "mujeres", "dama", "damas");
    private static final Set<String> SOLO_PARA_QUIEN = Set.of("bebe", "bebes", "chico", "chicos", "chica", "chicas");

    private OrdenDeLaLista() {
    }

    private static List<String> palabras(String texto) {
        return Arrays.stream(BusquedaDeArticulos.normalizar(texto).split(" ")).filter(w -> !w.isEmpty()).toList();
    }

    /** ¿El nombre del artículo EMPIEZA con lo que pidió? «BOLSA GUESS» con «bolsas» sí; «ESCURRIDOR BOLSA» no. */
    public static boolean empiezaConEso(String loQuePidio, String nombre) {
        List<String> pedido = palabras(BusquedaDeArticulos.ancla(loQuePidio));
        List<String> delNombre = palabras(nombre);
        return !pedido.isEmpty() && !delNombre.isEmpty() && pedido.stream().anyMatch(w -> BusquedaDeArticulos.puntaje(w, delNombre.get(0)) >= 1.0);
    }

    /**
     * ¿Lo que pidió solo dice para quién es («niño», «niña de 5 años», «bebé», «juguete niño»), sin decir qué artículo? Así no se busca esa
     * palabra en los nombres (salían «IRON NIÑA» y termos para un niño): se enseña lo de la categoría.
     */
    public static boolean soloDiceParaQuien(String loQuePidio) {
        List<String> pedido = palabras(loQuePidio);
        boolean paraQuien = pedido.stream().anyMatch(w -> DE_EL.contains(w) || DE_ELLA.contains(w) || SOLO_PARA_QUIEN.contains(w));
        String ancla = BusquedaDeArticulos.ancla(loQuePidio);
        return paraQuien && palabras(ancla).stream().allMatch(w -> w.equals("anos") || w.equals("ano") || w.equals("meses") || w.equals("para"));
    }

    private static final Set<String> SUELEN_PEDIR_PARA_EL = Set.of("carro", "carros", "carrito", "carritos", "coche", "camioneta", "camionetas", "camion", "camiones",
            "truck", "trailer", "tractor", "moto", "motos", "motocicleta", "patrulla", "ambulancia", "bomberos", "lancha", "barco", "avion", "helicoptero", "dron", "tren",
            "pista", "hot", "wheels", "hotwheels", "robot", "dinosaurio", "dinosaurios", "maquina", "construccion", "balon", "nino", "ninos");
    private static final Set<String> SUELEN_PEDIR_PARA_ELLA = Set.of("muneca", "munecas", "barbie", "princesa", "princesas", "unicornio", "unicornios", "unicorns",
            "moana", "cocina", "cocinita", "maquillaje", "casita", "nina", "ninas");

    /**
     * R71: ¿es de lo que más se pide para un niño (o una niña)? Solo sirve para enseñarlo PRIMERO: lo demás de la categoría va después y nada se
     * esconde. Si pidió para los dos, para bebé o no dijo, no hay preferencia.
     */
    public static boolean sueleSerPara(String loQuePidio, String nombre) {
        List<String> pedido = palabras(loQuePidio);
        boolean pidioDeEl = pedido.stream().anyMatch(DE_EL::contains);
        boolean pidioDeElla = pedido.stream().anyMatch(DE_ELLA::contains);
        if (pidioDeEl == pidioDeElla) {
            return false;
        }
        Set<String> suelen = pidioDeEl ? SUELEN_PEDIR_PARA_EL : SUELEN_PEDIR_PARA_ELLA;
        return palabras(nombre).stream().anyMatch(suelen::contains);
    }

    /** ¿El artículo dice que es para el otro? Pidió para «niño» y se llama «IRON NIÑA». Si dice los dos («niño y niña») o ninguno, no. */
    public static boolean esParaElOtro(String loQuePidio, String nombre) {
        List<String> pedido = palabras(loQuePidio);
        List<String> delNombre = palabras(nombre);
        boolean pidioDeEl = pedido.stream().anyMatch(DE_EL::contains);
        boolean pidioDeElla = pedido.stream().anyMatch(DE_ELLA::contains);
        boolean esDeEl = delNombre.stream().anyMatch(DE_EL::contains);
        boolean esDeElla = delNombre.stream().anyMatch(DE_ELLA::contains);
        return pidioDeEl != pidioDeElla && esDeEl != esDeElla && pidioDeEl != esDeEl;
    }
}
