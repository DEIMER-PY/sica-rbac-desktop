package com.acme.sica.view;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/** Anillo de progreso con la cifra al centro; el arco crece animado hasta el valor (una sola vez). */
public class Anillo extends StackPane {

    /** Medidor de 270° que deja abierta la parte inferior, como un tacómetro. */
    private static final double INICIO = 225;
    private static final double BARRIDO = 270;

    private final Arc arco;
    private final Label cifra = new Label("—");
    private final Label texto = new Label();

    public Anillo(double radio) {
        Arc pista = new Arc(0, 0, radio, radio, INICIO, -BARRIDO);
        pista.setType(ArcType.OPEN);
        pista.getStyleClass().add("anillo-pista");
        arco = new Arc(0, 0, radio, radio, INICIO, 0);
        arco.setType(ArcType.OPEN);
        arco.getStyleClass().add("anillo-valor");
        cifra.getStyleClass().add("anillo-cifra");
        texto.getStyleClass().add("anillo-texto");
        VBox centro = new VBox(-2, cifra, texto);
        centro.setAlignment(Pos.CENTER);
        // El arco se dibuja sobre un lienzo fijo para que no se desplace al cambiar su longitud
        StackPane lienzo = new StackPane(new javafx.scene.Group(new Circle(radio + 6, javafx.scene.paint.Color.TRANSPARENT), pista, arco));
        getChildren().addAll(lienzo, centro);
        getStyleClass().add("anillo");
        setAccessibleRole(AccessibleRole.PROGRESS_INDICATOR);
    }

    /** @param fraccion valor entre 0 y 1, o negativo si no hay dato */
    public void setValor(double fraccion, String etiqueta) {
        texto.setText(etiqueta);
        if (fraccion < 0) {
            cifra.setText("—");
            arco.setLength(0);
            setAccessibleText(etiqueta + ": sin datos");
            return;
        }
        int pct = (int) Math.round(fraccion * 100);
        cifra.setText(pct + " %");
        setAccessibleText(etiqueta + ": " + pct + " por ciento");
        new Timeline(new KeyFrame(Duration.millis(900),
                new KeyValue(arco.lengthProperty(), -BARRIDO * fraccion, Interpolator.EASE_OUT))).play();
    }
}
