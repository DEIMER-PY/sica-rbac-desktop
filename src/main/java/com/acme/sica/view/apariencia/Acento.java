package com.acme.sica.view.apariencia;

/**
 * Colores de acento: los diez de Ubuntu más el azul señal y el ámbar de SICA. Los valores por modo, con
 * contraste AA verificado, están en {@code /css/acentos.css} (generado por {@code scripts/gen-acentos.py}).
 */
public enum Acento {
    NARANJA("naranja", "Naranja", "#E95420"),
    ROJO("rojo", "Rojo", "#DA3450"),
    MAGENTA("magenta", "Magenta", "#B34CB3"),
    VIOLETA("violeta", "Violeta", "#7764D8"),
    AZUL("azul", "Azul", "#0073E5"),
    SENAL("senal", "Azul señal", "#4F7CFF"),
    PETROLEO("petroleo", "Petróleo", "#308280"),
    VIRIDIANA("viridiana", "Viridiana", "#03875B"),
    OLIVA("oliva", "Oliva", "#4B8501"),
    SALVIA("salvia", "Salvia", "#657B69"),
    CORTEZA("corteza", "Corteza", "#787859"),
    AMBAR("ambar", "Ámbar", "#F5B301");

    private final String id;
    private final String nombre;
    private final String muestra;

    Acento(String id, String nombre, String muestra) {
        this.id = id;
        this.nombre = nombre;
        this.muestra = muestra;
    }

    public String id() {
        return id;
    }

    public String nombre() {
        return nombre;
    }

    /** Color base, para la muestra en Ajustes. */
    public String muestra() {
        return muestra;
    }

    public String claseCss() {
        return "acento-" + id;
    }

    public static Acento deId(String id, Acento porDefecto) {
        for (Acento a : values()) {
            if (a.id.equalsIgnoreCase(id) || a.name().equalsIgnoreCase(id)) {
                return a;
            }
        }
        return porDefecto;
    }
}
