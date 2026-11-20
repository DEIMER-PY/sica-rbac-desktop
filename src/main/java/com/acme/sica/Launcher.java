package com.acme.sica;

import javafx.application.Application;

/**
 * Punto de entrada. Se separa de {@link SicaApp} para que el JAR ejecutable funcione en cualquier
 * sistema operativo con JavaFX en el classpath (sin module-path).
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(SicaApp.class, args);
    }
}
