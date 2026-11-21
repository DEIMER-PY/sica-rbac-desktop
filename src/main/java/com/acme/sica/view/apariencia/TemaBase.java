package com.acme.sica.view.apariencia;

/**
 * Paletas de superficies y texto. Cada una vive en {@code /css/temas/<id>.css} y solo define colores
 * neutros y de estado: el color de acento se elige aparte ({@link Acento}), como en Ubuntu.
 * Los cuatro colores de muestra pintan la miniatura del tema en Ajustes.
 */
public enum TemaBase {
    NOCHE("noche", "Noche", "Azul medianoche: la sala de control original", true,
            "#0c1322", "#111a2c", "#e7ecf5", "#24324d"),
    GRAFITO("grafito", "Grafito", "Gris pizarra neutro, cómodo para muchas horas", true,
            "#101216", "#15181e", "#e8eaef", "#2b303b"),
    YARU("yaru", "Yaru", "El gris carbón de Ubuntu", true,
            "#262626", "#2a2a2a", "#f6f6f6", "#3d3d3d"),
    DIA("dia", "Día", "Claro gris azulado, la versión diurna de Noche", false,
            "#ffffff", "#f2f4f8", "#111827", "#d6dce6"),
    NIEBLA("niebla", "Niebla", "Claro neutro de baja saturación", false,
            "#eceef1", "#ffffff", "#1f2328", "#d0d7de"),
    YARU_CLARO("yaru-claro", "Yaru claro", "El blanco cálido de Ubuntu", false,
            "#ebebeb", "#ffffff", "#262626", "#d6d6d6");

    private final String id;
    private final String nombre;
    private final String descripcion;
    private final boolean oscuro;
    private final String muestraMenu;
    private final String muestraTarjeta;
    private final String muestraTexto;
    private final String muestraBorde;

    TemaBase(String id, String nombre, String descripcion, boolean oscuro,
             String muestraMenu, String muestraTarjeta, String muestraTexto, String muestraBorde) {
        this.id = id;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.oscuro = oscuro;
        this.muestraMenu = muestraMenu;
        this.muestraTarjeta = muestraTarjeta;
        this.muestraTexto = muestraTexto;
        this.muestraBorde = muestraBorde;
    }

    public String id() {
        return id;
    }

    public String nombre() {
        return nombre;
    }

    public String descripcion() {
        return descripcion;
    }

    public boolean oscuro() {
        return oscuro;
    }

    public String hoja() {
        return "/css/temas/" + id + ".css";
    }

    public String muestraMenu() {
        return muestraMenu;
    }

    public String muestraTarjeta() {
        return muestraTarjeta;
    }

    public String muestraTexto() {
        return muestraTexto;
    }

    public String muestraBorde() {
        return muestraBorde;
    }

    /** Busca por identificador; devuelve {@code porDefecto} si no existe (p. ej. un valor guardado antiguo). */
    public static TemaBase deId(String id, TemaBase porDefecto) {
        for (TemaBase t : values()) {
            if (t.id.equalsIgnoreCase(id) || t.name().equalsIgnoreCase(id)) {
                return t;
            }
        }
        return porDefecto;
    }
}
