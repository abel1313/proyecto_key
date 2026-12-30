package com.ventas.key.hexagonal.apikey.dominio.modelo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Máximo 60 peticiones por minuto por clave (R9), contadas en la memoria de este servidor. */
public class LimiteDePeticiones {

    public static final int POR_MINUTO = 60;
    private static final long UN_MINUTO_MS = 60_000L;

    private final Map<Integer, Deque<Long>> recientes = new ConcurrentHashMap<>();

    /** Cuenta la petición y dice si todavía cabe. Las rechazadas no cuentan. */
    public boolean cabeOtra(int apiKeyId, long ahoraMs) {
        Deque<Long> momentos = recientes.computeIfAbsent(apiKeyId, sinUso -> new ArrayDeque<>());
        synchronized (momentos) {
            while (!momentos.isEmpty() && ahoraMs - momentos.peekFirst() >= UN_MINUTO_MS) {
                momentos.pollFirst();
            }
            if (momentos.size() >= POR_MINUTO) {
                return false;
            }
            momentos.addLast(ahoraMs);
            return true;
        }
    }
}
