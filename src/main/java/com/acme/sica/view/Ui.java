package com.acme.sica.view;

import com.acme.sica.model.EstadoVisita;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Componentes visuales reutilizables (KPIs, insignias, avatares). */
public final class Ui {

    private Ui() {
    }

    /** Barra horizontal proporcional (etiqueta + barra animada + valor), legible con lector de pantalla. */
    public static Node barra(String etiqueta, long valor, long maximo) {
        Label nombre = new Label(etiqueta);
        Label cifra = new Label(String.valueOf(valor));
        cifra.getStyleClass().add("text-bold");
        HBox cabecera = new HBox(nombre, new javafx.scene.layout.Region(), cifra);
        HBox.setHgrow(cabecera.getChildren().get(1), javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.Region relleno = new javafx.scene.layout.Region();
        relleno.getStyleClass().add("hbar-fill");
        javafx.scene.layout.Region pista = new javafx.scene.layout.Region();
        pista.getStyleClass().add("hbar-track");
        StackPane barra = new StackPane(pista, relleno);
        StackPane.setAlignment(relleno, Pos.CENTER_LEFT);
        double proporcion = maximo <= 0 ? 0 : (double) valor / maximo;
        relleno.maxWidthProperty().bind(barra.widthProperty().multiply(proporcion));
        relleno.setScaleX(0);
        relleno.setTranslateX(0);
        javafx.animation.ScaleTransition st = new javafx.animation.ScaleTransition(javafx.util.Duration.millis(600), relleno);
        st.setToX(1);
        // escala desde el borde izquierdo
        relleno.widthProperty().addListener((o, a, w) -> relleno.setTranslateX(-(w.doubleValue() * (1 - relleno.getScaleX())) / 2));
        relleno.scaleXProperty().addListener((o, a, s) -> relleno.setTranslateX(-(relleno.getWidth() * (1 - s.doubleValue())) / 2));
        st.play();

        VBox fila = new VBox(6, cabecera, barra);
        fila.setAccessibleText(etiqueta + ": " + valor);
        return fila;
    }

    /** Tarjeta KPI; el valor se actualiza con {@code ((Label) kpi.getUserData()).setText(...)}. */
    public static VBox kpi(Ikon icon, String etiqueta, String variante) {
        Label valor = new Label("—");
        valor.getStyleClass().add("kpi-value");
        Label label = new Label(etiqueta);
        label.getStyleClass().add("kpi-label");
        HBox top = new HBox(10, new FontIcon(icon), label);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(top, valor);
        box.getStyleClass().addAll("kpi", variante);
        box.setUserData(valor);
        box.setAccessibleText(etiqueta);
        return box;
    }

    /**
     * Hace que un nodo (tarjeta, fila) se comporte como botón: enfocable con Tab, activable con clic, Enter o Espacio,
     * y anunciado como botón por el lector de pantalla.
     */
    public static <T extends javafx.scene.Node> T activable(T nodo, String descripcion, Runnable accion) {
        nodo.setFocusTraversable(true);
        nodo.setAccessibleRole(javafx.scene.AccessibleRole.BUTTON);
        nodo.setAccessibleHelp(descripcion);
        nodo.getStyleClass().add("activable");
        nodo.setOnMouseClicked(e -> accion.run());
        nodo.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER || e.getCode() == javafx.scene.input.KeyCode.SPACE) {
                accion.run();
                e.consume();
            }
        });
        javafx.scene.control.Tooltip.install(nodo, new javafx.scene.control.Tooltip(descripcion));
        return nodo;
    }

    public static void setKpi(VBox kpi, Object valor) {
        ((Label) kpi.getUserData()).setText(String.valueOf(valor));
        String etiqueta = ((Label) ((HBox) kpi.getChildren().get(0)).getChildren().get(1)).getText();
        kpi.setAccessibleText(etiqueta + ": " + valor);
    }

    public static Label badge(String texto, String variante) {
        Label l = new Label(texto);
        l.getStyleClass().addAll("badge", variante);
        return l;
    }

    /** Color semántico + texto (no se comunica el estado solo con color: accesibilidad). */
    public static Label badge(EstadoVisita e) {
        String variante = switch (e) {
            case DENTRO, APROBADO -> "success";
            case PENDIENTE, PENDIENTE_OLVIDO -> "warning";
            case RECHAZADO, CERRADA_SISTEMA -> "danger";
            default -> "neutral";
        };
        return badge(e.toString(), variante);
    }

    /** Avatar circular con la foto (carga asíncrona) o las iniciales si no hay URL. */
    public static StackPane avatar(String url, String nombre, double size) {
        Circle fondo = new Circle(size / 2, Color.web("#1f3a6b"));
        Label iniciales = new Label(iniciales(nombre));
        iniciales.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: " + (size / 2.6) + "px;");
        StackPane pane = new StackPane(fondo, iniciales);
        pane.setMinSize(size, size);
        pane.setMaxSize(size, size);
        if (url != null && !url.isBlank()) {
            Image img = new Image(url, size * 2, size * 2, true, true, true);
            ImageView iv = new ImageView(img);
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            iv.setClip(new Circle(size / 2, size / 2, size / 2));
            img.progressProperty().addListener((o, a, p) -> {
                if (p.doubleValue() >= 1 && !img.isError()) {
                    pane.getChildren().setAll(fondo, iv);
                }
            });
        }
        pane.setAccessibleText("Foto de " + nombre);
        return pane;
    }

    public static String iniciales(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        return Arrays.stream(nombre.trim().split("\\s+"))
                .limit(2)
                .map(p -> p.substring(0, 1).toUpperCase())
                .collect(Collectors.joining());
    }

    public static HBox banner(Ikon icon, String texto, String variante) {
        Label l = new Label(texto);
        l.setWrapText(true);
        HBox b = new HBox(new FontIcon(icon), l);
        b.getStyleClass().addAll("access-banner", variante);
        b.setAccessibleText(texto);
        return b;
    }

    public static void show(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }
}
