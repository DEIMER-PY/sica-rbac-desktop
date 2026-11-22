package com.acme.sica.view;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;

/**
 * Avisos emergentes de SICA (sustituyen a las notificaciones de ControlsFX):
 * <ul>
 *   <li>Viven dentro de la ventana, arriba a la derecha, con el tema de la aplicación.</li>
 *   <li>El tiempo en pantalla depende del largo del texto y se pausa al pasar el cursor; una barra lo muestra.</li>
 *   <li>Errores y alertas críticas no se cierran solos: hay que descartarlos.</li>
 *   <li>Todo aviso queda en un historial (la campana), para recuperar lo que desapareció.</li>
 * </ul>
 */
public final class Avisos {

    public enum Tipo {
        EXITO(Feather.CHECK_CIRCLE, "exito"),
        INFO(Feather.INFO, "info"),
        ADVERTENCIA(Feather.ALERT_TRIANGLE, "advertencia"),
        ERROR(Feather.X_OCTAGON, "error"),
        ALERTA(Feather.ALERT_OCTAGON, "alerta");

        final Ikon icono;
        final String clase;

        Tipo(Ikon icono, String clase) {
            this.icono = icono;
            this.clase = clase;
        }

        boolean persistente() {
            return this == ERROR || this == ALERTA;
        }
    }

    /** Entrada del historial de avisos. */
    public record Registro(Tipo tipo, String titulo, String texto, LocalDateTime fecha) { }

    private static final int MAX_VISIBLES = 4;
    private static final int MAX_HISTORIAL = 40;
    private static final ObservableList<Registro> HISTORIAL = FXCollections.observableArrayList();
    private static final IntegerProperty SIN_LEER = new SimpleIntegerProperty();
    private static final VBox PILA = new VBox(10);

    static {
        PILA.getStyleClass().add("avisos-pila");
        PILA.setAlignment(Pos.TOP_RIGHT);
        PILA.setPickOnBounds(false);
        PILA.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        PILA.setPadding(new Insets(84, 22, 0, 0));
        StackPane.setAlignment(PILA, Pos.TOP_RIGHT);
    }

    private Avisos() {
    }

    /** Envuelve la raíz de la escena con la capa de avisos y la de diálogos. */
    public static Parent envolver(Parent raiz) {
        PILA.getChildren().clear();
        // anclada arriba a la izquierda: si la ventana es más pequeña que el mínimo del contenido, se recorta abajo
        // (como antes) en lugar de centrarse y cortar la barra superior
        StackPane.setAlignment(raiz, Pos.TOP_LEFT);
        StackPane capa = new StackPane(raiz, PILA, Dialogos.capa());
        capa.getStyleClass().add("raiz-app");
        return capa;
    }

    public static void exito(String titulo, String texto) {
        mostrar(Tipo.EXITO, titulo, texto, null, null);
    }

    public static void info(String titulo, String texto) {
        mostrar(Tipo.INFO, titulo, texto, null, null);
    }

    public static void advertencia(String titulo, String texto) {
        mostrar(Tipo.ADVERTENCIA, titulo, texto, null, null);
    }

    public static void error(String titulo, String texto) {
        mostrar(Tipo.ERROR, titulo, texto, null, null);
    }

    /** Aviso con un botón de acción (p. ej. «Ver solicitud»). */
    public static void mostrar(Tipo tipo, String titulo, String texto, String accion, Runnable alPulsar) {
        Fx.ui(() -> pintar(tipo, titulo, texto, accion, alPulsar));
    }

    public static ObservableList<Registro> historial() {
        return HISTORIAL;
    }

    public static IntegerProperty sinLeerProperty() {
        return SIN_LEER;
    }

    public static void marcarLeidos() {
        SIN_LEER.set(0);
    }

    private static void pintar(Tipo tipo, String titulo, String texto, String accion, Runnable alPulsar) {
        HISTORIAL.add(0, new Registro(tipo, titulo, texto, LocalDateTime.now()));
        if (HISTORIAL.size() > MAX_HISTORIAL) {
            HISTORIAL.remove(MAX_HISTORIAL, HISTORIAL.size());
        }
        SIN_LEER.set(SIN_LEER.get() + 1);

        StackPane icono = new StackPane(new FontIcon(tipo.icono));
        icono.getStyleClass().add("aviso-icono");
        Label t = new Label(titulo);
        t.getStyleClass().add("aviso-titulo");
        t.setWrapText(true);
        VBox textos = new VBox(3, t);
        if (texto != null && !texto.isBlank()) {
            Label x = new Label(texto);
            x.getStyleClass().add("aviso-texto");
            x.setWrapText(true);
            textos.getChildren().add(x);
        }
        HBox.setHgrow(textos, Priority.ALWAYS);
        Button cerrar = new Button(null, new FontIcon(Feather.X));
        cerrar.getStyleClass().addAll("button-icon", "flat", "aviso-cerrar");
        cerrar.setAccessibleText("Descartar aviso");
        HBox fila = new HBox(12, icono, textos, cerrar);
        fila.setAlignment(Pos.TOP_LEFT);

        Region tiempo = new Region();
        tiempo.getStyleClass().add("aviso-tiempo");
        VBox tarjeta = new VBox(10, fila);
        if (accion != null && alPulsar != null) {
            Button b = new Button(accion);
            b.getStyleClass().addAll("small", "aviso-accion");
            b.setOnAction(e -> {
                alPulsar.run();
                quitar(tarjeta);
            });
            HBox acciones = new HBox(b);
            acciones.setPadding(new Insets(0, 0, 0, 44));
            tarjeta.getChildren().add(acciones);
        }
        tarjeta.getChildren().add(tiempo);
        tarjeta.getStyleClass().addAll("aviso", tipo.clase);
        tarjeta.setMaxWidth(400);
        tarjeta.setPrefWidth(400);
        tarjeta.setAccessibleRole(AccessibleRole.TEXT);
        tarjeta.setAccessibleText(titulo + (texto == null ? "" : ". " + texto));
        cerrar.setOnAction(e -> quitar(tarjeta));

        PILA.getChildren().add(0, tarjeta);
        while (PILA.getChildren().size() > MAX_VISIBLES) {
            PILA.getChildren().remove(PILA.getChildren().size() - 1);
        }

        TranslateTransition entra = new TranslateTransition(Duration.millis(260), tarjeta);
        entra.setFromX(40);
        entra.setToX(0);
        entra.setInterpolator(Interpolator.EASE_OUT);
        FadeTransition aparece = new FadeTransition(Duration.millis(260), tarjeta);
        aparece.setFromValue(0);
        aparece.setToValue(1);
        new ParallelTransition(entra, aparece).play();

        if (tipo.persistente()) {
            tiempo.setVisible(false);
            tiempo.setManaged(false);
            return;
        }
        // ~ 5 s + 55 ms por carácter, entre 5 y 12 s: un texto largo se alcanza a leer
        int largo = titulo.length() + (texto == null ? 0 : texto.length());
        double segundos = Math.min(12, Math.max(5, 5 + largo * 0.055)) + (tipo == Tipo.ADVERTENCIA ? 3 : 0);
        javafx.beans.property.DoubleProperty resta = new javafx.beans.property.SimpleDoubleProperty(1);
        tiempo.maxWidthProperty().bind(tarjeta.widthProperty().subtract(36).multiply(resta));
        Timeline cuenta = new Timeline(new KeyFrame(Duration.seconds(segundos),
                new KeyValue(resta, 0, Interpolator.LINEAR)));
        cuenta.setOnFinished(e -> quitar(tarjeta));
        tarjeta.hoverProperty().addListener((o, a, encima) -> {
            if (encima) {
                cuenta.pause();
            } else {
                cuenta.play();
            }
        });
        tarjeta.focusWithinProperty().addListener((o, a, foco) -> {
            if (foco) {
                cuenta.pause();
            } else if (!tarjeta.isHover()) {
                cuenta.play();
            }
        });
        cuenta.play();
    }

    private static void quitar(Node tarjeta) {
        FadeTransition f = new FadeTransition(Duration.millis(180), tarjeta);
        f.setToValue(0);
        f.setOnFinished(e -> PILA.getChildren().remove(tarjeta));
        f.play();
    }
}
