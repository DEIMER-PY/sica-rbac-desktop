package com.acme.sica.view;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.Optional;

/** Formularios modales construidos en código con una cuadrícula etiqueta/campo. */
public final class Forms {

    private final GridPane grid = new GridPane();
    private int fila;

    private Forms() {
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setMinWidth(440);
    }

    public static Forms create() {
        return new Forms();
    }

    public Forms field(String etiqueta, Node campo) {
        Label l = new Label(etiqueta);
        l.setLabelFor(campo);
        grid.addRow(fila++, l, campo);
        GridPane.setFillWidth(campo, true);
        if (campo instanceof javafx.scene.control.Control c) {
            c.setMaxWidth(Double.MAX_VALUE);
            c.setPrefWidth(300);
        }
        return this;
    }

    /** Muestra el diálogo; devuelve true si el usuario pulsó Guardar. */
    public boolean show(Window owner, String titulo, Node focoInicial) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle("SICA");
        d.setHeaderText(titulo);
        ButtonType guardar = new ButtonType("Guardar", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);
        d.getDialogPane().setContent(grid);
        Theme.estilizar(d.getDialogPane());
        if (focoInicial != null) {
            Platform.runLater(focoInicial::requestFocus);
        }
        Optional<ButtonType> r = d.showAndWait();
        return r.isPresent() && r.get() == guardar;
    }
}
