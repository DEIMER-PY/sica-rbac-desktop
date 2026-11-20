package com.acme.sica.view;

import com.acme.sica.model.EstadoVisita;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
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
        return barra(etiqueta, valor, maximo, null, null);
    }

    /**
     * Barra con la identidad de un edificio: su placa con la letra del plano y su color.
     * {@code color} y {@code letra} pueden ser nulos (barra neutra).
     */
    public static Node barra(String etiqueta, long valor, long maximo, String color, String letra) {
        Label nombre = new Label(etiqueta);
        if (letra != null) {
            Label placa = new Label(letra);
            placa.getStyleClass().add("placa-mini");
            nombre.setGraphic(placa);
            nombre.setGraphicTextGap(10);
        }
        Label cifra = new Label(String.valueOf(valor));
        cifra.getStyleClass().add("text-bold");
        HBox cabecera = new HBox(nombre, new javafx.scene.layout.Region(), cifra);
        HBox.setHgrow(cabecera.getChildren().get(1), javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.Region relleno = new javafx.scene.layout.Region();
        relleno.getStyleClass().add("hbar-fill");
        if (color != null) {
            relleno.setStyle("-fx-background-color: " + color + ";");
        }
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

    /**
     * Estado vacío ilustrado: ícono dentro de anillos concéntricos (como una señal de radar),
     * un título que dice qué pasa y un texto que dice qué hacer o qué esperar.
     */
    public static VBox vacio(Ikon icon, String titulo, String texto) {
        javafx.scene.shape.Circle onda2 = new javafx.scene.shape.Circle(46);
        onda2.getStyleClass().add("vacio-onda");
        javafx.scene.shape.Circle onda1 = new javafx.scene.shape.Circle(34);
        onda1.getStyleClass().addAll("vacio-onda", "cerca");
        javafx.scene.shape.Circle nucleo = new javafx.scene.shape.Circle(23);
        nucleo.getStyleClass().add("vacio-nucleo");
        StackPane figura = new StackPane(onda2, onda1, nucleo, new FontIcon(icon));
        figura.getStyleClass().add("vacio-figura");
        Label t = new Label(titulo);
        t.getStyleClass().add("vacio-titulo");
        Label d = new Label(texto);
        d.getStyleClass().add("vacio-texto");
        d.setWrapText(true);
        d.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        d.setMaxWidth(340);
        VBox box = new VBox(10, figura, t, d);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("vacio");
        box.setAccessibleText(titulo + ". " + texto);
        return box;
    }

    /** Tarjeta KPI; el valor se actualiza con {@code ((Label) kpi.getUserData()).setText(...)}. */
    public static VBox kpi(Ikon icon, String etiqueta, String variante) {
        return kpi(icon, etiqueta, null, variante);
    }

    /**
     * Tarjeta KPI: etiqueta en una línea con su ícono, la cifra grande y, opcional, una nota con el periodo.
     * En una fila HBox las tarjetas se reparten el ancho disponible.
     */
    public static VBox kpi(Ikon icon, String etiqueta, String nota, String variante) {
        StackPane icono = new StackPane(new FontIcon(icon));
        icono.getStyleClass().add("kpi-icono");
        Label label = new Label(etiqueta);
        label.getStyleClass().add("kpi-label");
        label.setTooltip(new javafx.scene.control.Tooltip(etiqueta));
        HBox top = new HBox(10, icono, label);
        top.setAlignment(Pos.CENTER_LEFT);

        Label valor = new Label("—");
        valor.getStyleClass().add("kpi-value");
        Label tendencia = new Label();
        tendencia.getStyleClass().add("tendencia");
        show(tendencia, false);
        HBox fila = new HBox(10, valor, tendencia);
        fila.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(top, fila);
        if (nota != null) {
            Label n = new Label(nota);
            n.getStyleClass().add("kpi-nota");
            box.getChildren().add(n);
        }
        StackPane grafico = new StackPane();
        grafico.getStyleClass().add("kpi-grafico");
        show(grafico, false);
        box.getChildren().add(grafico);

        box.getStyleClass().addAll("kpi", variante);
        box.setUserData(valor);
        box.getProperties().put("etiqueta", etiqueta + (nota == null ? "" : ", " + nota));
        box.getProperties().put("tendencia", tendencia);
        box.getProperties().put("grafico", grafico);
        box.setAccessibleText(etiqueta);
        HBox.setHgrow(box, javafx.scene.layout.Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** Chip de variación porcentual frente al periodo anterior; {@code null} lo oculta. */
    public static void setTendencia(VBox kpi, Double porcentaje, boolean subirEsBueno) {
        Label t = (Label) kpi.getProperties().get("tendencia");
        if (porcentaje == null || porcentaje.isNaN() || porcentaje.isInfinite()) {
            show(t, false);
            return;
        }
        long pct = Math.round(porcentaje);
        t.getStyleClass().removeAll("sube", "baja", "igual");
        boolean bueno = (pct > 0) == subirEsBueno;
        t.getStyleClass().add(pct == 0 ? "igual" : bueno ? "sube" : "baja");
        t.setText((pct > 0 ? "↑ +" : pct < 0 ? "↓ " : "") + pct + " %");
        t.setAccessibleText("Variación frente a la semana anterior: " + pct + " por ciento");
        show(t, true);
    }

    /** Mini gráfico de tendencia al pie de la tarjeta. */
    public static void setSerie(VBox kpi, java.util.List<? extends Number> valores) {
        StackPane g = (StackPane) kpi.getProperties().get("grafico");
        Sparkline sp = g.getChildren().isEmpty() || !(g.getChildren().get(0) instanceof Sparkline s0) ? new Sparkline() : s0;
        sp.setValores(valores);
        g.getChildren().setAll(sp);
        // A sangre (patrón Tabler): el gráfico toca los bordes inferiores de la tarjeta
        VBox.setMargin(g, new javafx.geometry.Insets(4, -18, -14, -18));
        if (kpi.getClip() == null) {
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
            clip.setArcWidth(28);
            clip.setArcHeight(28);
            clip.widthProperty().bind(kpi.widthProperty());
            clip.heightProperty().bind(kpi.heightProperty());
            kpi.setClip(clip);
        }
        show(g, true);
    }

    /** Barra segmentada (p. ej. ocupación por edificio) al pie de la tarjeta. */
    public static void setSegmentos(VBox kpi, java.util.List<Long> valores, java.util.List<String> colores) {
        StackPane g = (StackPane) kpi.getProperties().get("grafico");
        HBox barra = new HBox(4);
        barra.setPrefHeight(8);
        barra.setMaxHeight(8);
        long total = valores.stream().mapToLong(Long::longValue).sum();
        if (total == 0) {
            Region pista = new Region();
            pista.getStyleClass().add("segmentos-pista");
            HBox.setHgrow(pista, javafx.scene.layout.Priority.ALWAYS);
            barra.getChildren().add(pista);
        }
        for (int i = 0; i < valores.size(); i++) {
            if (valores.get(i) == 0) {
                continue;
            }
            Region seg = new Region();
            seg.setStyle("-fx-background-color: " + colores.get(i % colores.size()) + "; -fx-background-radius: 4;");
            seg.setPrefWidth(1000.0 * valores.get(i) / total);
            seg.setMinWidth(8);
            HBox.setHgrow(seg, javafx.scene.layout.Priority.ALWAYS);
            barra.getChildren().add(seg);
        }
        StackPane.setAlignment(barra, Pos.BOTTOM_LEFT);
        g.getChildren().setAll(barra);
        g.setMinHeight(26);
        show(g, true);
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
        Label l = (Label) kpi.getUserData();
        String texto = String.valueOf(valor);
        l.setText(texto);
        // Cifras largas (p. ej. "6 h 40 min") en un tamaño menor para que nunca se corten
        l.getStyleClass().remove("largo");
        if (texto.length() > 5) {
            l.getStyleClass().add("largo");
        }
        kpi.setAccessibleText(kpi.getProperties().get("etiqueta") + ": " + texto);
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
