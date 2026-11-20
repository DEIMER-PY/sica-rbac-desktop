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

    public static void setKpi(VBox kpi, Object valor) {
        ((Label) kpi.getUserData()).setText(String.valueOf(valor));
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
        Circle fondo = new Circle(size / 2, Color.web("#6366f1"));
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
