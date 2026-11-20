package com.acme.sica.view;

import com.acme.sica.config.AppContext;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Controla la navegación de la aplicación con transiciones animadas (fade + slide).
 * Verifica el permiso de cada vista antes de mostrarla y libera los recursos de la vista anterior.
 */
public class Navigator {

    private final Stage stage;
    private final AppContext context;
    private final ViewFactory factory;
    private final ObjectProperty<View> current = new SimpleObjectProperty<>();
    private StackPane contentArea;
    private Object currentController;
    private Scene scene;

    public Navigator(Stage stage, AppContext context) {
        this.stage = stage;
        this.context = context;
        this.factory = new ViewFactory(context, this);
    }

    public void showLogin() {
        disposeCurrent();
        current.set(null);
        setRoot(factory.load("/fxml/login.fxml").root());
    }

    public void showShell() {
        setRoot(factory.load("/fxml/shell.fxml").root());
    }

    private void setRoot(Parent root) {
        if (scene == null) {
            scene = new Scene(root, 1280, 800);
            Theme.style(scene);
            stage.setScene(scene);
        } else {
            scene.setRoot(root);
        }
        animarEntrada(root, 0);
    }

    /** El shell registra aquí el área donde se pintan los módulos. */
    public void setContentArea(StackPane area) {
        this.contentArea = area;
    }

    public void go(View view) {
        if (view.permiso() != null && !context.session().puede(view.permiso())) {
            Fx.info("Acceso restringido", "Su rol no tiene el permiso '" + view.permiso() + "' para abrir " + view.titulo() + ".");
            return;
        }
        disposeCurrent();
        ViewFactory.Loaded<Object> loaded = factory.load(view.fxmlPath());
        currentController = loaded.controller();
        contentArea.getChildren().setAll(loaded.root());
        animarEntrada(loaded.root(), 24);
        current.set(view);
    }

    private void disposeCurrent() {
        if (currentController instanceof Disposable d) {
            d.dispose();
        }
        currentController = null;
    }

    private static void animarEntrada(Node node, double desplazamiento) {
        FadeTransition fade = new FadeTransition(Duration.millis(260), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(260), node);
        slide.setFromY(desplazamiento);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(fade, slide).play();
    }

    public ObjectProperty<View> currentProperty() {
        return current;
    }

    public Stage stage() {
        return stage;
    }
}
