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

    public static void applyInitial() {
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
