package com.acme.sica.gateway;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Conexión Server-Sent Events abierta con un navegador. El hilo que la crea retorna enseguida;
 * los mensajes se escriben después desde el hilo que recibe el evento de dominio.
 */
final class SseCanal {

    private final HttpExchange exchange;
    private final OutputStream out;
    private volatile boolean abierto = true;

    private SseCanal(HttpExchange exchange) {
        this.exchange = exchange;
        this.out = exchange.getResponseBody();
    }

    static SseCanal abrir(HttpExchange ex) throws IOException {
        Http.seguridad(ex);
        ex.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-cache, no-transform");
        ex.getResponseHeaders().set("X-Accel-Buffering", "no");
        ex.sendResponseHeaders(200, 0);   // 0 = cuerpo de longitud indefinida (chunked)
        SseCanal c = new SseCanal(ex);
        c.escribir("retry: 3000\n\n");      // el navegador reconecta solo si se cae la red
        return c;
    }

    boolean abierto() {
        return abierto;
    }

    boolean enviar(String evento, String datosJson) {
        return escribir("event: " + evento + "\ndata: " + datosJson + "\n\n");
    }

    boolean latido() {
        return escribir(": ping\n\n");
    }

    private synchronized boolean escribir(String texto) {
        if (!abierto) {
            return false;
        }
        try {
            out.write(texto.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        } catch (IOException e) {   // el cliente cerró la pestaña o perdió conexión
            cerrar();
            return false;
        }
    }

    synchronized void cerrar() {
        if (abierto) {
            abierto = false;
            try {
                out.close();
            } catch (IOException ignored) {
                // ya estaba cerrada
            }
            exchange.close();
        }
    }
}
