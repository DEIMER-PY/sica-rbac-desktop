package com.acme.sica.gateway;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Limitador de ventana deslizante por clave (IP): evita que un participante sature el sistema durante la demo. */
public final class RateLimiter {

    private final int maximo;
    private final long ventanaMs;
    private final Clock reloj;
    private final Map<String, Deque<Long>> accesos = new ConcurrentHashMap<>();

    public RateLimiter(int maximo, long ventanaMs, Clock reloj) {
        this.maximo = maximo;
        this.ventanaMs = ventanaMs;
        this.reloj = reloj;
    }

    /** @return true si la petición se permite y queda contabilizada. */
    public boolean permitir(String clave) {
        long ahora = reloj.millis();
        Deque<Long> cola = accesos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (cola) {
            while (!cola.isEmpty() && ahora - cola.peekFirst() >= ventanaMs) {
                cola.pollFirst();
            }
            if (cola.size() >= maximo) {
                return false;
            }
            cola.addLast(ahora);
            return true;
        }
    }
}
