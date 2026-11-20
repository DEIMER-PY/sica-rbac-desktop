package com.acme.sica.gateway;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Utilidades HTTP del adaptador: respuestas seguras, lectura acotada de formularios y IP del cliente. */
final class Http {

    static final String JSON = "application/json; charset=utf-8";
    static final String HTML = "text/html; charset=utf-8";
    private static final int MAX_BODY = 4096;

    private Http() {
    }

    /** Cabeceras de endurecimiento aplicadas a todas las respuestas. */
    static void seguridad(HttpExchange ex) {
        Headers h = ex.getResponseHeaders();
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Referrer-Policy", "no-referrer");
        h.set("X-Frame-Options", "DENY");
        h.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        h.set("Content-Security-Policy", "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
                + "script-src 'self' 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'self'");
    }

    static void enviar(HttpExchange ex, int status, String contentType, byte[] cuerpo) throws IOException {
        seguridad(ex);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        boolean head = "HEAD".equalsIgnoreCase(ex.getRequestMethod());
        ex.sendResponseHeaders(status, head || cuerpo.length == 0 ? -1 : cuerpo.length);
        if (!head && cuerpo.length > 0) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(cuerpo);
            }
        }
        ex.close();
    }

    static void json(HttpExchange ex, int status, String json) throws IOException {
        enviar(ex, status, JSON, json.getBytes(StandardCharsets.UTF_8));
    }

    /** Lee un formulario x-www-form-urlencoded rechazando cuerpos mayores a 4 KB. */
    static Map<String, String> formulario(HttpExchange ex) throws IOException {
        byte[] datos;
        try (InputStream in = ex.getRequestBody()) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[1024];
            int n;
            while ((n = in.read(b)) > 0) {
                buf.write(b, 0, n);
                if (buf.size() > MAX_BODY) {
                    throw new IllegalArgumentException("Solicitud demasiado grande");
                }
            }
            datos = buf.toByteArray();
        }
        return parsear(new String(datos, StandardCharsets.UTF_8));
    }

    static Map<String, String> query(HttpExchange ex) {
        String q = ex.getRequestURI().getRawQuery();
        return q == null ? Map.of() : parsear(q);
    }

    private static Map<String, String> parsear(String s) {
        Map<String, String> m = new HashMap<>();
        for (String par : s.split("&")) {
            if (par.isEmpty()) {
                continue;
            }
            int i = par.indexOf('=');
            String k = URLDecoder.decode(i < 0 ? par : par.substring(0, i), StandardCharsets.UTF_8);
            String v = i < 0 ? "" : URLDecoder.decode(par.substring(i + 1), StandardCharsets.UTF_8);
            m.put(k, v.trim());
        }
        return m;
    }

    static String ip(HttpExchange ex) {
        // Detrás de un túnel (Cloudflare) la IP real llega en esta cabecera
        String cf = ex.getRequestHeaders().getFirst("CF-Connecting-IP");
        return cf != null ? cf : ex.getRemoteAddress().getAddress().getHostAddress();
    }
}
