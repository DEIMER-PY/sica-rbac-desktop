package com.acme.sica.view;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import com.acme.sica.config.AppConfig;
import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Scene;
import javafx.scene.text.Font;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.prefs.Preferences;

/**
 * Apariencia y accesibilidad: tema claro/oscuro (AtlantaFX Primer), alto contraste y escala de fuente.
 * Las preferencias del usuario se recuerdan entre sesiones.
 */
public final class Theme {

    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);
    private static final BooleanProperty DARK = new SimpleBooleanProperty(
            PREFS.getBoolean("dark", "dark".equalsIgnoreCase(AppConfig.get().value("sica.ui.theme", "dark"))));
    private static final BooleanProperty HIGH_CONTRAST = new SimpleBooleanProperty(PREFS.getBoolean("contrast", false));
    private static final DoubleProperty FONT_SIZE = new SimpleDoubleProperty(PREFS.getDouble("font", 14));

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

    /** Aplica hoja de estilos propia, escala de fuente y alto contraste a una escena. */
    public static void style(Scene scene) {
        String css = Objects.requireNonNull(Theme.class.getResource("/css/sica.css")).toExternalForm();
        if (!scene.getStylesheets().contains(css)) {
            scene.getStylesheets().add(css);
        }
        Runnable refresh = () -> {
            scene.getRoot().setStyle("-fx-font-size: " + FONT_SIZE.get() + "px;");
            scene.getRoot().getStyleClass().removeAll("high-contrast", "dark", "light");
            scene.getRoot().getStyleClass().add(DARK.get() ? "dark" : "light");
            if (HIGH_CONTRAST.get()) {
                scene.getRoot().getStyleClass().add("high-contrast");
            }
        };
        refresh.run();
        FONT_SIZE.addListener((o, a, b) -> refresh.run());
        HIGH_CONTRAST.addListener((o, a, b) -> refresh.run());
        DARK.addListener((o, a, b) -> refresh.run());
        scene.rootProperty().addListener((o, a, b) -> refresh.run());
    }

    /** Diálogos nativos (formularios): misma hoja de estilos, tema, contraste y tamaño de letra que la app. */
    public static void estilizar(javafx.scene.control.DialogPane pane) {
        String css = Objects.requireNonNull(Theme.class.getResource("/css/sica.css")).toExternalForm();
        if (!pane.getStylesheets().contains(css)) {
            pane.getStylesheets().add(css);
        }
        pane.getStyleClass().removeAll("high-contrast", "dark", "light");
        pane.getStyleClass().addAll(DARK.get() ? "dark" : "light", "sica-dialogo");
        if (HIGH_CONTRAST.get()) {
            pane.getStyleClass().add("high-contrast");
        }
        pane.setStyle("-fx-font-size: " + FONT_SIZE.get() + "px;");
    }

    public static void toggleDark() {
        DARK.set(!DARK.get());
        PREFS.putBoolean("dark", DARK.get());
        applyBase();
    }

    public static void toggleHighContrast() {
        HIGH_CONTRAST.set(!HIGH_CONTRAST.get());
        PREFS.putBoolean("contrast", HIGH_CONTRAST.get());
    }

    public static void zoom(double delta) {
        FONT_SIZE.set(Math.max(11, Math.min(22, FONT_SIZE.get() + delta)));
        PREFS.putDouble("font", FONT_SIZE.get());
    }

    public static BooleanProperty darkProperty() {
        return DARK;
    }
}
