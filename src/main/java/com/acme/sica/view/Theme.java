package com.acme.sica.view;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import com.acme.sica.config.AppConfig;
import com.acme.sica.view.apariencia.Acento;
import com.acme.sica.view.apariencia.PerfilApariencia;
import com.acme.sica.view.apariencia.TemaBase;
import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.text.Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Apariencia y accesibilidad. El modelo copia los perfiles de la terminal de Ubuntu: cada
 * {@link PerfilApariencia} guarda tema oscuro, tema claro, acento, texto, densidad y esquinas; el usuario elige
 * uno, lo ajusta, lo duplica o lo exporta. El alto contraste es aparte porque es una necesidad, no un gusto.
 *
 * <p>Hojas de cada escena, en este orden: {@code sica.css} (componentes, solo variables), el tema
 * ({@code css/temas/<id>.css}) y {@code acentos.css}. En la raíz quedan las clases {@code dark|light},
 * {@code acento-<id>}, {@code densidad-compacta}, {@code esquinas-<tipo>} y {@code movimiento-reducido}.
 */
public final class Theme {

    private static final Logger log = LoggerFactory.getLogger(Theme.class);
    private static final Preferences PREFS_VIEJAS = Preferences.userNodeForPackage(Theme.class);
    private static final Preferences PREFS = PREFS_VIEJAS.node("apariencia");
    private static final String CSS = recurso("/css/sica.css");
    private static final String ACENTOS = recurso("/css/acentos.css");

    private static final ObservableList<PerfilApariencia> PERFILES = FXCollections.observableArrayList();
    private static final ObjectProperty<PerfilApariencia> ACTIVO = new SimpleObjectProperty<>();
    private static final BooleanProperty DARK = new SimpleBooleanProperty();
    private static final BooleanProperty HIGH_CONTRAST = new SimpleBooleanProperty(PREFS_VIEJAS.getBoolean("contrast", false));

    static {
        cargar();
        DARK.set(ACTIVO.get().modoOscuro());
        ACTIVO.addListener((o, a, b) -> DARK.set(b.modoOscuro()));
    }

    private Theme() {
    }

    /** Tipografías incluidas (SIL OFL): Atkinson Hyperlegible para lectura y Overpass, de señalética vial, para títulos. */
    private static final String[] FUENTES = {"AtkinsonHyperlegible-Regular", "AtkinsonHyperlegible-Bold",
            "Overpass-SemiBold", "Overpass-Bold", "Overpass-ExtraBold"};

    public static void applyInitial() {
        for (String f : FUENTES) {
            try (InputStream in = Theme.class.getResourceAsStream("/fonts/" + f + ".ttf")) {
                if (in != null) {
                    Font.loadFont(in, 14);
                }
            } catch (IOException ignored) {
                // sin la fuente se usa la del sistema: la UI sigue siendo funcional
            }
        }
        applyBase();
    }

    private static void applyBase() {
        Application.setUserAgentStylesheet(DARK.get()
                ? new PrimerDark().getUserAgentStylesheet()
                : new PrimerLight().getUserAgentStylesheet());
    }

    // ------------------------------------------------------------------ escenas

    /** Aplica las hojas del perfil activo a una escena y la mantiene al día cuando el perfil cambia. */
    public static void style(Scene scene) {
        Runnable refresh = () -> {
            if (scene.getRoot() != null) {
                aplicar(scene.getStylesheets(), scene.getRoot());
            }
        };
        refresh.run();
        ACTIVO.addListener((o, a, b) -> refresh.run());
        HIGH_CONTRAST.addListener((o, a, b) -> refresh.run());
        scene.rootProperty().addListener((o, a, b) -> refresh.run());
    }

    /** Diálogos nativos (formularios): mismas hojas, tema, contraste y tamaño de letra que la app. */
    public static void estilizar(DialogPane pane) {
        aplicar(pane.getStylesheets(), pane);
        if (!pane.getStyleClass().contains("sica-dialogo")) {
            pane.getStyleClass().add("sica-dialogo");
        }
    }

    private static void aplicar(List<String> hojas, Parent raiz) {
        PerfilApariencia p = ACTIVO.get();
        String tema = recurso(p.temaActivo().hoja());
        hojas.removeIf(h -> h.contains("/css/temas/"));
        if (!hojas.contains(CSS)) {
            hojas.add(0, CSS);
        }
        hojas.remove(ACENTOS);
        hojas.add(tema);
        hojas.add(ACENTOS);

        List<String> clases = raiz.getStyleClass();
        clases.removeIf(c -> c.equals("dark") || c.equals("light") || c.equals("high-contrast")
                || c.startsWith("acento-") || c.startsWith("densidad-") || c.startsWith("esquinas-")
                || c.equals("movimiento-reducido"));
        clases.add(p.modoOscuro() ? "dark" : "light");
        clases.add(p.acento().claseCss());
        clases.add("densidad-" + p.densidad().name().toLowerCase());
        clases.add("esquinas-" + p.esquinas().name().toLowerCase());
        if (p.movimientoReducido()) {
            clases.add("movimiento-reducido");
        }
        if (HIGH_CONTRAST.get()) {
            clases.add("high-contrast");
        }
        raiz.setStyle("-fx-font-size: " + p.texto() + "px;");
    }

    // ------------------------------------------------------------------ atajos de siempre

    /** Ctrl+T: alterna entre el tema oscuro y el claro del perfil activo. */
    public static void toggleDark() {
        actualizar(p -> p.conModoOscuro(!p.modoOscuro()));
    }

    public static void toggleHighContrast() {
        HIGH_CONTRAST.set(!HIGH_CONTRAST.get());
        PREFS_VIEJAS.putBoolean("contrast", HIGH_CONTRAST.get());
    }

    public static void zoom(double delta) {
        actualizar(p -> p.conTexto(p.texto() + delta));
    }

    public static BooleanProperty darkProperty() {
        return DARK;
    }

    public static BooleanProperty highContrastProperty() {
        return HIGH_CONTRAST;
    }

    /** Sin transiciones decorativas (preferencia del perfil). */
    public static boolean movimientoReducido() {
        return ACTIVO.get().movimientoReducido();
    }

    // ------------------------------------------------------------------ perfiles

    public static ObservableList<PerfilApariencia> perfiles() {
        return FXCollections.unmodifiableObservableList(PERFILES);
    }

    public static ReadOnlyObjectProperty<PerfilApariencia> activoProperty() {
        return ACTIVO;
    }

    public static PerfilApariencia activo() {
        return ACTIVO.get();
    }

    /** Cambia el perfil activo (tema, acento, texto…): se aplica al instante y se guarda. */
    public static void actualizar(UnaryOperator<PerfilApariencia> cambio) {
        PerfilApariencia antes = ACTIVO.get();
        PerfilApariencia despues = cambio.apply(antes);
        if (despues.equals(antes)) {
            return;
        }
        int i = PERFILES.indexOf(antes);
        if (i >= 0) {
            PERFILES.set(i, despues);
        }
        boolean cambiaModo = despues.modoOscuro() != antes.modoOscuro();
        ACTIVO.set(despues);
        if (cambiaModo) {
            applyBase();
        }
        guardar();
    }

    public static void activar(PerfilApariencia perfil) {
        if (!PERFILES.contains(perfil) || perfil.equals(ACTIVO.get())) {
            return;
        }
        boolean cambiaModo = perfil.modoOscuro() != ACTIVO.get().modoOscuro();
        ACTIVO.set(perfil);
        if (cambiaModo) {
            applyBase();
        }
        guardar();
    }

    /** Nuevo perfil propio a partir del activo. */
    public static PerfilApariencia crear(String nombre) {
        validarNombre(nombre, null);
        PerfilApariencia nuevo = ACTIVO.get().conNombre(nombre);
        PERFILES.add(nuevo);
        activar(nuevo);
        return nuevo;
    }

    public static void renombrar(String nombre) {
        PerfilApariencia p = ACTIVO.get();
        if (p.predefinido()) {
            throw new IllegalArgumentException("Los perfiles de serie no se renombran: duplíquelo y ponga otro nombre.");
        }
        validarNombre(nombre, p);
        actualizar(x -> x.conNombre(nombre));
    }

    public static void eliminar() {
        PerfilApariencia p = ACTIVO.get();
        if (p.predefinido()) {
            throw new IllegalArgumentException("Los perfiles de serie no se pueden eliminar.");
        }
        PerfilApariencia siguiente = PERFILES.get(0);
        activar(siguiente);
        PERFILES.remove(p);
        guardar();
    }

    /** Devuelve un perfil de serie a sus valores originales; uno propio vuelve a los del perfil por defecto. */
    public static void restablecer() {
        PerfilApariencia p = ACTIVO.get();
        PerfilApariencia original = PerfilApariencia.predefinidos().stream()
                .filter(x -> x.nombre().equals(p.nombre()))
                .findFirst()
                .orElseGet(() -> PerfilApariencia.porDefecto().conNombre(p.nombre()));
        actualizar(x -> original);
    }

    public static void exportar(Path archivo) {
        Properties props = new Properties();
        PerfilApariencia p = ACTIVO.get();
        p.aMapa().forEach(props::setProperty);
        props.setProperty("predefinido", "false");
        try (Writer w = Files.newBufferedWriter(archivo, StandardCharsets.UTF_8)) {
            props.store(w, "Perfil de apariencia de SICA");
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el perfil en " + archivo, e);
        }
    }

    /** Importa un perfil exportado; si el nombre ya existe se le añade un número. */
    public static PerfilApariencia importar(Path archivo) {
        Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            props.load(r);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + archivo, e);
        }
        Map<String, String> m = new LinkedHashMap<>();
        props.stringPropertyNames().forEach(k -> m.put(k, props.getProperty(k)));
        m.put("predefinido", "false");
        PerfilApariencia leido = PerfilApariencia.deMapa(m);
        String nombre = leido.nombre();
        for (int n = 2; existe(nombre, null); n++) {
            nombre = leido.nombre() + " " + n;
        }
        PerfilApariencia nuevo = leido.conNombre(nombre);
        PERFILES.add(nuevo);
        activar(nuevo);
        return nuevo;
    }

    private static void validarNombre(String nombre, PerfilApariencia propio) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Escriba un nombre para el perfil.");
        }
        if (nombre.strip().length() > 40) {
            throw new IllegalArgumentException("El nombre del perfil admite hasta 40 caracteres.");
        }
        if (existe(nombre.strip(), propio)) {
            throw new IllegalArgumentException("Ya existe un perfil llamado «" + nombre.strip() + "».");
        }
    }

    private static boolean existe(String nombre, PerfilApariencia excepto) {
        return PERFILES.stream().anyMatch(p -> p != excepto && p.nombre().equalsIgnoreCase(nombre));
    }

    // ------------------------------------------------------------------ persistencia (java.util.prefs)

    private static void cargar() {
        List<PerfilApariencia> leidos = new ArrayList<>();
        int total = PREFS.getInt("total", 0);
        for (int i = 0; i < total; i++) {
            String texto = PREFS.get("perfil." + i, null);
            if (texto != null) {
                leidos.add(PerfilApariencia.deMapa(deTexto(texto)));
            }
        }
        // los de serie siempre están (ajustados si el usuario los cambió) y van primero
        List<PerfilApariencia> todos = new ArrayList<>();
        for (PerfilApariencia serie : PerfilApariencia.predefinidos()) {
            todos.add(leidos.stream().filter(p -> p.predefinido() && p.nombre().equals(serie.nombre()))
                    .findFirst().orElse(serie));
        }
        leidos.stream().filter(p -> !p.predefinido()).forEach(todos::add);
        PERFILES.setAll(todos);

        String activo = PREFS.get("activo", null);
        PerfilApariencia elegido = todos.stream().filter(p -> p.nombre().equals(activo)).findFirst().orElse(null);
        if (elegido == null) {
            // primera vez: respeta las preferencias anteriores (tema y tamaño de letra) y la configuración
            boolean oscuro = PREFS_VIEJAS.getBoolean("dark",
                    "dark".equalsIgnoreCase(AppConfig.get().value("sica.ui.theme", "dark")));
            PerfilApariencia base = todos.get(0);
            elegido = base.conModoOscuro(oscuro).conTexto(PREFS_VIEJAS.getDouble("font", base.texto()));
            todos.set(0, elegido);
            PERFILES.set(0, elegido);
        }
        ACTIVO.set(elegido);
    }

    private static void guardar() {
        try {
            PREFS.clear();
            PREFS.putInt("total", PERFILES.size());
            for (int i = 0; i < PERFILES.size(); i++) {
                PREFS.put("perfil." + i, aTexto(PERFILES.get(i).aMapa()));
            }
            PREFS.put("activo", ACTIVO.get().nombre());
            PREFS.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            log.warn("No se pudieron guardar las preferencias de apariencia: {}", e.getMessage());
        }
    }

    private static String aTexto(Map<String, String> m) {
        Properties p = new Properties();
        m.forEach(p::setProperty);
        StringWriter w = new StringWriter();
        try {
            p.store(w, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return w.toString();
    }

    private static Map<String, String> deTexto(String texto) {
        Properties p = new Properties();
        try {
            p.load(new StringReader(texto));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, String> m = new LinkedHashMap<>();
        p.stringPropertyNames().forEach(k -> m.put(k, p.getProperty(k)));
        return m;
    }

    private static String recurso(String ruta) {
        return Objects.requireNonNull(Theme.class.getResource(ruta), ruta).toExternalForm();
    }

    /** Para pruebas y herramientas: los temas y acentos disponibles. */
    public static List<TemaBase> temas() {
        return List.of(TemaBase.values());
    }

    public static List<Acento> acentos() {
        return List.of(Acento.values());
    }
}
