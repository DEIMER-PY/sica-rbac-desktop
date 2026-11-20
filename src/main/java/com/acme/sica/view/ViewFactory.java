package com.acme.sica.view;

import com.acme.sica.config.AppContext;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;

/**
 * Patrón Factory: crea cada vista (FXML) junto con su controlador, inyectando el {@link AppContext}
 * por constructor. Los controladores no saben cómo se construyen los servicios (DIP).
 */
public class ViewFactory {

    /** Vista cargada: nodo raíz + controlador. */
    public record Loaded<C>(Parent root, C controller) {
    }

    private final AppContext context;
    private final Navigator navigator;

    public ViewFactory(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
    }

    public <C> Loaded<C> load(String fxmlPath) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        loader.setControllerFactory(this::crearControlador);
        try {
            Parent root = loader.load();
            return new Loaded<>(root, loader.getController());
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar la vista " + fxmlPath, e);
        }
    }

    private Object crearControlador(Class<?> type) {
        try {
            for (Constructor<?> c : type.getConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 2 && p[0] == AppContext.class && p[1] == Navigator.class) {
                    return c.newInstance(context, navigator);
                }
                if (p.length == 1 && p[0] == AppContext.class) {
                    return c.newInstance(context);
                }
            }
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("No se pudo crear el controlador " + type.getName(), e);
        }
    }
}
