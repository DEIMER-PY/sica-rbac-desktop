package com.acme.sica.view;

import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;

import java.util.List;

/**
 * Mini gráfico de tendencia para tarjetas KPI: línea, área degradada debajo y un punto en el último valor.
 * Toma los colores de la tarjeta que lo contiene (variables CSS {@code -kpi-color} y {@code -kpi-tinte}).
 */
public class Sparkline extends Region {

    private final Polyline linea = new Polyline();
    private final Polygon area = new Polygon();
    private final Circle punto = new Circle(3.2);
    private List<? extends Number> valores = List.of();

    public Sparkline() {
        getStyleClass().add("sparkline");
        linea.getStyleClass().add("sparkline-linea");
        area.getStyleClass().add("sparkline-area");
        punto.getStyleClass().add("sparkline-punto");
        getChildren().addAll(area, linea, punto);
        setPrefHeight(44);
        setMinHeight(36);
        setFocusTraversable(false);
    }

    public void setValores(List<? extends Number> nuevos) {
        valores = nuevos == null ? List.of() : List.copyOf(nuevos);
        StringBuilder desc = new StringBuilder("Tendencia: ");
        valores.forEach(v -> desc.append(v).append(' '));
        setAccessibleText(desc.toString().trim());
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        linea.getPoints().clear();
        area.getPoints().clear();
        int n = valores.size();
        punto.setVisible(n > 1);
        if (n < 2) {
            return;
        }
        double w = getWidth() - 8;
        double h = getHeight() - 10;
        double max = valores.stream().mapToDouble(Number::doubleValue).max().orElse(1);
        double min = valores.stream().mapToDouble(Number::doubleValue).min().orElse(0);
        double rango = Math.max(1e-9, max - min);
        double x0 = 0;
        w = getWidth() - 6;
        double base = getHeight();
        area.getPoints().addAll(x0, base);
        for (int i = 0; i < n; i++) {
            double x = x0 + w * i / (n - 1);
            double y = 4 + h - h * (valores.get(i).doubleValue() - min) / rango;
            if (max == min) {
                y = 4 + h * 0.6;
            }
            linea.getPoints().addAll(x, y);
            area.getPoints().addAll(x, y);
            if (i == n - 1) {
                punto.setCenterX(x);
                punto.setCenterY(y);
            }
        }
        area.getPoints().addAll(x0 + w, base);
    }
}
