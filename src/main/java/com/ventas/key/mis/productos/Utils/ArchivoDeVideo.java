package com.ventas.key.mis.productos.Utils;

/**
 * Revisa por los primeros bytes (no por la extensión ni el Content-Type, que el navegador
 * adivina por el nombre) que un archivo sea de verdad un video que Facebook, Instagram y
 * TikTok aceptan: MP4, MOV, M4V y 3GP (caja "ftyp" y parientes), WebM/MKV y AVI.
 *
 * QA 2026-12-24: en "Publicar en redes" se podía elegir un .txt con "haz clic para buscarlo"
 * y el servidor lo mandaba tal cual a Meta/TikTok como si fuera video.
 */
public final class ArchivoDeVideo {

    private ArchivoDeVideo() {
    }

    public static boolean esVideoAceptado(byte[] bytes) {
        if (bytes == null || bytes.length < 12) {
            return false;
        }
        return esContenedorIsoMp4OMov(bytes) || esWebmOMkv(bytes) || esAvi(bytes);
    }

    // MP4, MOV, M4V y 3GP: los bytes 4 a 7 nombran la primera caja. Casi siempre es "ftyp";
    // los MOV viejos de cámara pueden empezar con "moov", "mdat", "wide" o "free".
    private static boolean esContenedorIsoMp4OMov(byte[] bytes) {
        String primeraCaja = new String(bytes, 4, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
        return primeraCaja.equals("ftyp") || primeraCaja.equals("moov") || primeraCaja.equals("mdat")
                || primeraCaja.equals("wide") || primeraCaja.equals("free");
    }

    private static boolean esWebmOMkv(byte[] bytes) {
        return (bytes[0] & 0xFF) == 0x1A && (bytes[1] & 0xFF) == 0x45
                && (bytes[2] & 0xFF) == 0xDF && (bytes[3] & 0xFF) == 0xA3;
    }

    private static boolean esAvi(byte[] bytes) {
        return bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'A' && bytes[9] == 'V' && bytes[10] == 'I' && bytes[11] == ' ';
    }
}
