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
        atras.clear();
        adelante.clear();
        Parent conCapas = Avisos.envolver(root);
        if (scene == null) {
            scene = new Scene(conCapas, 1280, 800);
            Theme.style(scene);
            stage.setScene(scene);
        } else {
            scene.setRoot(conCapas);
        }
        animarEntrada(root, 0);
    }

    private final java.util.Deque<View> atras = new java.util.ArrayDeque<>();
    private final java.util.Deque<View> adelante = new java.util.ArrayDeque<>();
    private final javafx.beans.property.BooleanProperty puedeVolver = new javafx.beans.property.SimpleBooleanProperty();
    private final javafx.beans.property.BooleanProperty puedeAvanzar = new javafx.beans.property.SimpleBooleanProperty();

    /** Vuelve al módulo anterior (Alt+←, botón «atrás» del ratón). */
    public void atras() {
        if (!atras.isEmpty() && current.get() != null) {
            adelante.push(current.get());
            abrir(atras.pop());
        }
    }

    /** Rehace la navegación deshecha (Alt+→). */
    public void adelante() {
        if (!adelante.isEmpty() && current.get() != null) {
            atras.push(current.get());
            abrir(adelante.pop());
        }
    }

    public javafx.beans.property.ReadOnlyBooleanProperty puedeVolverProperty() {
        return puedeVolver;
    }

    public javafx.beans.property.ReadOnlyBooleanProperty puedeAvanzarProperty() {
        return puedeAvanzar;
    }

    /** El shell registra aquí el área donde se pintan los módulos. */
    public void setContentArea(StackPane area) {
        this.contentArea = area;
    }

    public void go(View view) {
        if (view.permiso() != null && !context.session().puede(view.permiso())) {
            Avisos.advertencia("No tiene acceso a " + view.titulo(),
                    "Su rol no incluye el permiso «" + view.permiso() + "». Pida acceso a un administrador.");
            return;
        }
        if (view == current.get()) {
            return;
        }
        if (current.get() != null) {
            atras.push(current.get());
            adelante.clear();
        }
        abrir(view);
    }

    private void abrir(View view) {
        disposeCurrent();
        ViewFactory.Loaded<Object> loaded = factory.load(view.fxmlPath());
        currentController = loaded.controller();
        Fx.fechasSeguras(loaded.root());
        contentArea.getChildren().setAll(loaded.root());
        animarEntrada(loaded.root(), 24);
        current.set(view);
        puedeVolver.set(!atras.isEmpty());
        puedeAvanzar.set(!adelante.isEmpty());
        // Accesibilidad: al cambiar de módulo el foco entra al contenido nuevo (no se queda en el menú)
        javafx.application.Platform.runLater(() -> {
            Node foco = scene == null ? null : scene.getFocusOwner();
            if (foco != null && foco.getScene() != null && !esDelMenu(foco)) {
                return;
            }
            loaded.root().lookupAll("*").stream()
                    .filter(n -> n.isFocusTraversable() && n.isVisible() && !n.isDisabled())
                    .findFirst().ifPresent(Node::requestFocus);
        });
    }

    private static boolean esDelMenu(Node n) {
        for (Node p = n; p != null; p = p.getParent()) {
            if (p.getStyleClass().contains("sidebar") || p.getStyleClass().contains("palette")) {
                return true;
            }
        }
        return false;
    }

    private void disposeCurrent() {
        if (currentController instanceof Disposable d) {
            d.dispose();
        }
        currentController = null;
    }

    private static void animarEntrada(Node node, double desplazamiento) {
        if (Theme.movimientoReducido()) {
            node.setOpacity(1);
            node.setTranslateY(0);
            return;
        }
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
