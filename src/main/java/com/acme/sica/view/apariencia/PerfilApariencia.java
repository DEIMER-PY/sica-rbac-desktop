package com.acme.sica.view.apariencia;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Perfil de apariencia con nombre, como un perfil de la terminal de Ubuntu: agrupa el tema oscuro, el tema
 * claro, el modo activo, el acento, el tamaño de texto, la densidad, las esquinas y el movimiento.
 * Es inmutable; los cambios se hacen con los métodos {@code con*}.
 *
 * @param nombre             nombre visible y clave del perfil
 * @param predefinido        los perfiles de serie se pueden ajustar y restablecer, no renombrar ni borrar
 * @param oscuro             tema usado en modo oscuro
 * @param claro              tema usado en modo claro
 * @param modoOscuro         modo activo; Ctrl+T alterna entre {@code oscuro} y {@code claro}
 * @param acento             color de acento
 * @param texto              tamaño base del texto en píxeles (11 – 22)
 * @param densidad           espaciado de menú, tarjetas y tablas
 * @param esquinas           radio de tarjetas, botones y campos
 * @param movimientoReducido sin transiciones ni animaciones decorativas
 */
public record PerfilApariencia(String nombre, boolean predefinido, TemaBase oscuro, TemaBase claro,
                               boolean modoOscuro, Acento acento, double texto, Densidad densidad,
                               Esquinas esquinas, boolean movimientoReducido) {

    public static final double TEXTO_MIN = 11;
    public static final double TEXTO_MAX = 22;

    /** Espaciado general. */
    public enum Densidad {
        COMODA("Cómoda"), COMPACTA("Compacta");

        private final String nombre;

        Densidad(String nombre) {
            this.nombre = nombre;
        }

        public String nombre() {
            return nombre;
        }
    }

    /** Radio de las esquinas. */
    public enum Esquinas {
        REDONDEADAS("Redondeadas"), SUAVES("Suaves"), RECTAS("Rectas");

        private final String nombre;

        Esquinas(String nombre) {
            this.nombre = nombre;
        }

        public String nombre() {
            return nombre;
        }
    }

    public PerfilApariencia {
        nombre = nombre == null || nombre.isBlank() ? "Sin nombre" : nombre.strip();
        oscuro = oscuro == null || !oscuro.oscuro() ? TemaBase.NOCHE : oscuro;
        claro = claro == null || claro.oscuro() ? TemaBase.DIA : claro;
        acento = acento == null ? Acento.SENAL : acento;
        texto = limitarTexto(texto);
        densidad = densidad == null ? Densidad.COMODA : densidad;
        esquinas = esquinas == null ? Esquinas.REDONDEADAS : esquinas;
    }

    /** Perfil de la aplicación: Noche/Día con el azul señal. */
    public static PerfilApariencia porDefecto() {
        return new PerfilApariencia("Sala de control", true, TemaBase.NOCHE, TemaBase.DIA, true, Acento.SENAL,
                14, Densidad.COMODA, Esquinas.REDONDEADAS, false);
    }

    /** Perfiles de serie. */
    public static List<PerfilApariencia> predefinidos() {
        return List.of(
                porDefecto(),
                new PerfilApariencia("Ubuntu", true, TemaBase.YARU, TemaBase.YARU_CLARO, true, Acento.NARANJA,
                        14, Densidad.COMODA, Esquinas.SUAVES, false),
                new PerfilApariencia("Oficina", true, TemaBase.GRAFITO, TemaBase.NIEBLA, false, Acento.AZUL,
                        14, Densidad.COMODA, Esquinas.REDONDEADAS, false),
                new PerfilApariencia("Portería", true, TemaBase.GRAFITO, TemaBase.NIEBLA, true, Acento.VIRIDIANA,
                        16, Densidad.COMODA, Esquinas.SUAVES, false),
                new PerfilApariencia("Analista", true, TemaBase.GRAFITO, TemaBase.NIEBLA, true, Acento.VIOLETA,
                        13, Densidad.COMPACTA, Esquinas.SUAVES, false),
                new PerfilApariencia("Proyector", true, TemaBase.NOCHE, TemaBase.YARU_CLARO, false, Acento.PETROLEO,
                        18, Densidad.COMODA, Esquinas.RECTAS, true));
    }

    /** Tema efectivo según el modo activo. */
    public TemaBase temaActivo() {
        return modoOscuro ? oscuro : claro;
    }

    public PerfilApariencia conNombre(String valor) {
        return new PerfilApariencia(valor, false, oscuro, claro, modoOscuro, acento, texto, densidad, esquinas,
                movimientoReducido);
    }

    /** Elige un tema y pasa a su modo (claro u oscuro). */
    public PerfilApariencia conTema(TemaBase tema) {
        return tema.oscuro()
                ? new PerfilApariencia(nombre, predefinido, tema, claro, true, acento, texto, densidad, esquinas,
                movimientoReducido)
                : new PerfilApariencia(nombre, predefinido, oscuro, tema, false, acento, texto, densidad, esquinas,
                movimientoReducido);
    }

    public PerfilApariencia conModoOscuro(boolean valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, valor, acento, texto, densidad, esquinas,
                movimientoReducido);
    }

    public PerfilApariencia conAcento(Acento valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, modoOscuro, valor, texto, densidad, esquinas,
                movimientoReducido);
    }

    public PerfilApariencia conTexto(double valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, modoOscuro, acento, valor, densidad, esquinas,
                movimientoReducido);
    }

    public PerfilApariencia conDensidad(Densidad valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, modoOscuro, acento, texto, valor, esquinas,
                movimientoReducido);
    }

    public PerfilApariencia conEsquinas(Esquinas valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, modoOscuro, acento, texto, densidad, valor,
                movimientoReducido);
    }

    public PerfilApariencia conMovimientoReducido(boolean valor) {
        return new PerfilApariencia(nombre, predefinido, oscuro, claro, modoOscuro, acento, texto, densidad, esquinas,
                valor);
    }

    /** Resumen legible: «Noche / Día · Azul señal · 14 px · Cómoda · Redondeadas». */
    public String resumen() {
        return oscuro.nombre() + " / " + claro.nombre() + " · " + acento.nombre() + " · "
                + Math.round(texto) + " px · " + densidad.nombre() + " · " + esquinas.nombre()
                + (movimientoReducido ? " · Sin animaciones" : "");
    }

    /** Pares clave/valor: formato de las preferencias y del archivo exportado. */
    public Map<String, String> aMapa() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("nombre", nombre);
        m.put("predefinido", String.valueOf(predefinido));
        m.put("oscuro", oscuro.id());
        m.put("claro", claro.id());
        m.put("modoOscuro", String.valueOf(modoOscuro));
        m.put("acento", acento.id());
        m.put("texto", String.format(Locale.ROOT, "%.0f", texto));
        m.put("densidad", densidad.name());
        m.put("esquinas", esquinas.name());
        m.put("movimientoReducido", String.valueOf(movimientoReducido));
        return m;
    }

    /** Reconstruye un perfil tolerando claves ausentes o valores inválidos (toma los del perfil por defecto). */
    public static PerfilApariencia deMapa(Map<String, String> m) {
        Objects.requireNonNull(m);
        PerfilApariencia d = porDefecto();
        return new PerfilApariencia(
                m.getOrDefault("nombre", d.nombre()),
                Boolean.parseBoolean(m.getOrDefault("predefinido", "false")),
                TemaBase.deId(m.get("oscuro"), d.oscuro()),
                TemaBase.deId(m.get("claro"), d.claro()),
                Boolean.parseBoolean(m.getOrDefault("modoOscuro", String.valueOf(d.modoOscuro()))),
                Acento.deId(m.get("acento"), d.acento()),
                numero(m.get("texto"), d.texto()),
                enumerado(Densidad.class, m.get("densidad"), d.densidad()),
                enumerado(Esquinas.class, m.get("esquinas"), d.esquinas()),
                Boolean.parseBoolean(m.getOrDefault("movimientoReducido", "false")));
    }

    static double limitarTexto(double px) {
        if (Double.isNaN(px) || px <= 0) {
            return 14;
        }
        return Math.max(TEXTO_MIN, Math.min(TEXTO_MAX, Math.round(px)));
    }

    private static double numero(String valor, double porDefecto) {
        try {
            return valor == null ? porDefecto : Double.parseDouble(valor.replace(',', '.'));
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    private static <E extends Enum<E>> E enumerado(Class<E> tipo, String valor, E porDefecto) {
        if (valor == null) {
            return porDefecto;
        }
        try {
            return Enum.valueOf(tipo, valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return porDefecto;
        }
    }
}
