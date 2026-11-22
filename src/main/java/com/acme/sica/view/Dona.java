package com.acme.sica.view;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Gráfico de dona con total al centro y leyenda con cifra y porcentaje.
 * Sustituye al PieChart de JavaFX: colores planos con significado y lectura directa sin pasar el cursor.
 */
public class Dona extends HBox {

    private static final double RADIO = 92;
    private static final double GROSOR = 22;
    private static final double SEPARACION = 2.2;   // grados entre segmentos

    private final Group arcos = new Group();
    private final Label total = new Label("—");
    private final Label totalTexto = new Label();
    private final GridPane leyenda = new GridPane();
    private final DoubleProperty avance = new SimpleDoubleProperty(1);
    private final List<Arc> segmentos = new ArrayList<>();
    private final List<double[]> angulos = new ArrayList<>();
    private final Function<String, String> color;

    /** @param color color (hex) para cada categoría, según su nombre */
    public Dona(String unidad, Function<String, String> color) {
        this.color = color;
        totalTexto.setText(unidad);
        Circle pista = new Circle(RADIO);
        pista.getStyleClass().add("dona-pista");
        pista.setStrokeWidth(GROSOR);
        arcos.getChildren().add(new Circle(RADIO + GROSOR / 2, javafx.scene.paint.Color.TRANSPARENT));
        total.getStyleClass().add("dona-total");
        totalTexto.getStyleClass().add("dona-texto");
        VBox centro = new VBox(-4, total, totalTexto);
        centro.setAlignment(Pos.CENTER);
        StackPane grafico = new StackPane(new Group(pista), arcos, centro);
        grafico.setMinSize(2 * RADIO + GROSOR + 8, 2 * RADIO + GROSOR + 8);

        leyenda.setHgap(12);
        leyenda.setVgap(10);
        leyenda.getStyleClass().add("dona-leyenda");
        HBox.setHgrow(leyenda, Priority.ALWAYS);

        setSpacing(32);
        setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(grafico, leyenda);
        getStyleClass().add("dona");
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        avance.addListener((o, a, b) -> dibujar());
    }

    public void setDatos(Map<String, Long> datos) {
        Map<String, Long> orden = new LinkedHashMap<>();
        datos.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> orden.put(e.getKey(), e.getValue()));
        long suma = orden.values().stream().mapToLong(Long::longValue).sum();
        total.setText(String.valueOf(suma));

        arcos.getChildren().removeAll(segmentos);
        segmentos.clear();
        angulos.clear();
        leyenda.getChildren().clear();
        StringBuilder desc = new StringBuilder("Distribución: ");
        double inicio = 90;
        int fila = 0;
        for (Map.Entry<String, Long> e : orden.entrySet()) {
            double pct = suma == 0 ? 0 : (double) e.getValue() / suma;
            String hex = color.apply(e.getKey());
            double barrido = 360 * pct;
            double gap = orden.size() > 1 && barrido > SEPARACION * 2 ? SEPARACION : 0;
            Arc arc = new Arc(0, 0, RADIO, RADIO, inicio - gap / 2, 0);
            arc.setType(ArcType.OPEN);
            arc.setFill(null);
            arc.setStrokeWidth(GROSOR);
            arc.setStrokeLineCap(StrokeLineCap.BUTT);
            arc.setStyle("-fx-stroke: " + hex + ";");
            String texto = e.getKey() + ": " + e.getValue() + " (" + Math.round(pct * 100) + " %)";
            Tooltip.install(arc, new Tooltip(texto));
            segmentos.add(arc);
            angulos.add(new double[]{inicio - gap / 2, -(barrido - gap)});
            inicio -= barrido;

            Region punto = new Region();
            punto.getStyleClass().add("dona-punto");
            punto.setStyle("-fx-background-color: " + hex + ";");
            Label nombre = new Label(e.getKey());
            nombre.getStyleClass().add("dona-nombre");
            nombre.setMaxWidth(Double.MAX_VALUE);
            nombre.setMinWidth(60);
            Label cifra = new Label(String.valueOf(e.getValue()));
            cifra.getStyleClass().add("dona-cifra");
            cifra.setMinWidth(Region.USE_PREF_SIZE);
            Label porcentaje = new Label(Math.round(pct * 100) + " %");
            porcentaje.getStyleClass().add("dona-pct");
            porcentaje.setMinWidth(Region.USE_PREF_SIZE);
            leyenda.addRow(fila++, punto, nombre, cifra, porcentaje);
            GridPane.setHgrow(nombre, Priority.ALWAYS);
            desc.append(texto).append(". ");
        }
        arcos.getChildren().addAll(segmentos);
        setAccessibleText(desc.toString());
        if (orden.isEmpty()) {
            leyenda.add(new Label("Sin visitas en el periodo."), 0, 0, 4, 1);
        }
        avance.set(0);
        new Timeline(new KeyFrame(Duration.millis(800), new KeyValue(avance, 1, Interpolator.EASE_OUT))).play();
    }

    /** Los segmentos se revelan en orden, como una aguja que recorre el anillo. */
    private void dibujar() {
        double recorrido = 360 * avance.get();
        double acumulado = 0;
        for (int i = 0; i < segmentos.size(); i++) {
            double[] a = angulos.get(i);
            double largo = Math.abs(a[1]);
            double visible = Math.max(0, Math.min(largo, recorrido - acumulado));
            segmentos.get(i).setStartAngle(a[0]);
            segmentos.get(i).setLength(-visible);
            acumulado += largo;
        }
    }

    /** Colores con significado para los estados de una visita. */
    public static String colorEstado(String estado) {
        String s = estado.toLowerCase();
        if (s.contains("olvido") && s.contains("pendiente")) {
            return "#f59e0b";
        }
        if (s.contains("cerrada")) {
            return "#f97316";
        }
        if (s.contains("pendiente")) {
            return "#f5b301";
        }
        if (s.contains("rechaz")) {
            return "#e5484d";
        }
        if (s.contains("dentro")) {
            return "#22c58b";
        }
        if (s.contains("aprob")) {
            return "#4f7cff";
        }
        if (s.contains("expir")) {
            return "#6b7891";
        }
        return "#8aa0c8";   // Fuera: el final normal de una visita
    }
}
