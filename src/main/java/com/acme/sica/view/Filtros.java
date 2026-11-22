package com.acme.sica.view;

import javafx.beans.Observable;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.TextInputControl;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Hace visibles los filtros de una lista: cada control con un valor distinto del inicial se resalta
 * (clase {@code filtro-activo}) y un botón «Limpiar filtros (N)» aparece para volver al estado inicial.
 */
public final class Filtros {

    private record Filtro(Control control, BooleanSupplier activo, Runnable limpiar) { }

    private final List<Filtro> filtros = new ArrayList<>();
    private final Button limpiar = new Button(null, new FontIcon(Feather.X));

    public Filtros() {
        limpiar.getStyleClass().add("limpiar-filtros");
        limpiar.setMinWidth(Control.USE_PREF_SIZE);
        limpiar.setOnAction(e -> {
            filtros.forEach(f -> f.limpiar().run());
            actualizar();
        });
        Ui.show(limpiar, false);
    }

    public Filtros texto(TextInputControl campo) {
        return agregar(campo, () -> campo.getText() != null && !campo.getText().isBlank(), campo::clear, campo.textProperty());
    }

    /** Combo o selector de fecha: activo cuando su valor difiere del inicial. */
    public <T> Filtros valor(ComboBoxBase<T> control, T inicial) {
        return agregar(control, () -> !Objects.equals(control.getValue(), inicial), () -> control.setValue(inicial),
                control.valueProperty());
    }

    public Filtros casilla(CheckBox casilla) {
        return agregar(casilla, casilla::isSelected, () -> casilla.setSelected(false), casilla.selectedProperty());
    }

    /** Acción extra tras limpiar (p. ej. volver a consultar con las fechas iniciales). */
    public Filtros alLimpiar(Runnable r) {
        limpiar.addEventHandler(javafx.event.ActionEvent.ACTION, e -> r.run());
        return this;
    }

    /** Coloca el botón «Limpiar filtros» justo después de {@code ref}, en la misma barra. */
    public Filtros colocarTras(javafx.scene.Node ref) {
        if (ref.getParent() instanceof javafx.scene.layout.Pane barra) {
            barra.getChildren().add(barra.getChildren().indexOf(ref) + 1, boton());
        }
        return this;
    }

    /** Botón «Limpiar filtros (N)»: se muestra solo si hay algún filtro aplicado. */
    public Button boton() {
        actualizar();
        return limpiar;
    }

    private Filtros agregar(Control c, BooleanSupplier activo, Runnable reset, Observable cambio) {
        filtros.add(new Filtro(c, activo, reset));
        cambio.addListener(o -> actualizar());
        actualizar();
        return this;
    }

    private void actualizar() {
        int n = 0;
        for (Filtro f : filtros) {
            boolean a = f.activo().getAsBoolean();
            f.control().getStyleClass().remove("filtro-activo");
            if (a) {
                f.control().getStyleClass().add("filtro-activo");
                n++;
            }
        }
        limpiar.setText(n == 1 ? "Limpiar filtro" : "Limpiar filtros (" + n + ")");
        limpiar.setAccessibleText("Quitar " + n + (n == 1 ? " filtro aplicado" : " filtros aplicados"));
        Ui.show(limpiar, n > 0);
    }
}
