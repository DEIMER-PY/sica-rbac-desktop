package com.acme.sica.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Constructor/lector JSON mínimo para el campo {@code detalles} de la bitácora (sin dependencias externas). */
public final class Json {

    private final Map<String, Object> values = new LinkedHashMap<>();

    private Json() {
    }

    public static Json obj() {
        return new Json();
    }

    public Json put(String key, Object value) {
        if (value != null) {
            values.put(key, value);
        }
        return this;
    }

    @Override
    public String toString() {
        return values.entrySet().stream()
                .map(e -> quote(e.getKey()) + ":" + render(e.getValue()))
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static String render(Object v) {
        if (v instanceof Number || v instanceof Boolean || v instanceof Json) {
            return v.toString();
        }
        if (v instanceof java.util.Collection<?> c) {
            return c.stream().map(Json::render).collect(Collectors.joining(",", "[", "]"));
        }
        return quote(String.valueOf(v));
    }

    /** Serializa una colección como arreglo JSON (objetos {@link Json}, números o textos). */
    public static String array(java.util.Collection<?> items) {
        return render(items);
    }

    public static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /** Extrae el valor (texto o número) de una clave de primer nivel. */
    public static Optional<String> extract(String json, String key) {
        if (json == null) {
            return Optional.empty();
        }
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|[-0-9.]+|true|false)");
        Matcher m = p.matcher(json);
        if (!m.find()) {
            return Optional.empty();
        }
        String raw = m.group(2) != null ? m.group(2) : m.group(1);
        return Optional.of(raw.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\"));
    }
}
