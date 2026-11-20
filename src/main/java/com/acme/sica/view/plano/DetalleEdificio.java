package com.acme.sica.view.plano;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;

import java.util.Comparator;
import java.util.List;

/** Panel lateral del plano: leyenda cuando no hay selección; ocupantes del edificio cuando se pulsa uno. */
public final class DetalleEdificio {

    private DetalleEdificio() {
    }

    /** Estado inicial: cómo leer el plano. */
    public static Node leyenda(EstadoPlano estado) {
        Label titulo = new Label("Cómo leer el plano");
        titulo.getStyleClass().add("card-title");
        Label total = new Label(estado.totalDentro() == 1 ? "1 persona dentro" : estado.totalDentro() + " personas dentro");
        total.getStyleClass().add("plano-detalle-cifra");
        VBox box = new VBox(12, titulo, total,
                item("plano-ley-edificio", "Edificio de una empresa. La letra coincide con la señalización física."),
                item("plano-ley-pendiente", "Borde ámbar que late: tiene solicitudes esperando aprobación."),
                item("plano-ley-viajero", "Una foto que recorre el sendero es un ingreso o una salida en este momento."),
                item("plano-ley-encuentro", "Punto de encuentro de evacuación."));
        Label ayuda = new Label("Pulse un edificio o use Tab y Enter para ver quién está dentro.");
        ayuda.getStyleClass().add("muted");
        ayuda.setWrapText(true);
        box.getChildren().add(ayuda);
        return box;
    }

    /** Ocupantes y solicitudes de un edificio. */
    public static Node de(Empresa empresa, int indice, EstadoPlano estado, Runnable verHistorial, Runnable cerrar) {
        Label codigo = new Label(EstadoPlano.codigo(indice));
        codigo.getStyleClass().add("plano-detalle-placa");
        Label nombre = new Label(empresa.nombre());
        nombre.getStyleClass().add("plano-detalle-nombre");
        nombre.setWrapText(true);
        Label contacto = new Label(empresa.contactoPrincipal() == null ? "Sin contacto registrado" : empresa.contactoPrincipal());
        contacto.getStyleClass().add("muted");
        Button x = new Button(null, new FontIcon(Material2AL.CLOSE));
        x.getStyleClass().addAll("button-icon", "flat");
        x.setAccessibleText("Cerrar detalle");
        x.setOnAction(e -> cerrar.run());
        HBox cabecera = new HBox(12, codigo, new VBox(2, nombre, contacto), new Region(), x);
        HBox.setHgrow(cabecera.getChildren().get(2), Priority.ALWAYS);
        cabecera.setAlignment(Pos.TOP_LEFT);

        List<Visita> dentro = estado.dentro(empresa.id()).stream()
                .sorted(Comparator.comparing(Visita::fechaEntrada, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        long pend = estado.pendientes(empresa.id());
        HBox cifras = new HBox(10,
                cifra(String.valueOf(dentro.size()), "dentro", "success"),
                cifra(String.valueOf(pend), pend == 1 ? "pendiente" : "pendientes", pend > 0 ? "warning" : "neutral"));

        VBox lista = new VBox(6);
        if (dentro.isEmpty()) {
            Label vacio = new Label("Nadie dentro de este edificio en este momento.");
            vacio.getStyleClass().add("muted");
            vacio.setWrapText(true);
            lista.getChildren().add(vacio);
        }
        dentro.forEach(v -> lista.getChildren().add(fila(v)));
        ScrollPane scroll = new ScrollPane(lista);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button historial = new Button("Ver historial de visitas", new FontIcon(Material2AL.HISTORY));
        historial.getStyleClass().add("button-outlined");
        historial.setMaxWidth(Double.MAX_VALUE);
        historial.setOnAction(e -> verHistorial.run());

        VBox box = new VBox(14, cabecera, cifras, new Label("Ocupantes"), scroll, historial);
        box.getChildren().get(2).getStyleClass().add("plano-detalle-seccion");
        box.setAccessibleText(estado.describir(empresa));
        return box;
    }

    private static Node fila(Visita v) {
        StackPane avatar = Ui.avatar(v.personaFoto(), v.personaNombre(), 36);
        Label nombre = new Label(v.personaNombre());
        nombre.getStyleClass().add("plano-detalle-persona");
        String tipo = v.tipoPersona() == null ? "" : v.tipoPersona().toString();
        String hora = v.fechaEntrada() == null ? "" : "entró " + v.fechaEntrada().format(Fx.HORA);
        Label sub = new Label(String.join(" · ", List.of(tipo, hora).stream().filter(s -> !s.isBlank()).toList()));
        sub.getStyleClass().add("muted");
        VBox textos = new VBox(1, nombre, sub);
        HBox fila = new HBox(10, avatar, textos);
        fila.setAlignment(Pos.CENTER_LEFT);
        if (v.vehiculoPlaca() != null && !v.vehiculoPlaca().isBlank()) {
            Label placa = new Label(v.vehiculoPlaca(), new FontIcon(Material2AL.DIRECTIONS_CAR));
            placa.getStyleClass().add("placa-vehiculo");
            Region r = new Region();
            HBox.setHgrow(r, Priority.ALWAYS);
            fila.getChildren().addAll(r, placa);
        }
        fila.getStyleClass().add("plano-detalle-fila");
        fila.setAccessibleText(v.personaNombre() + ", " + sub.getText());
        return fila;
    }

    private static Node cifra(String valor, String etiqueta, String variante) {
        Label v = new Label(valor);
        v.getStyleClass().add("plano-detalle-cifra");
        Label e = new Label(etiqueta);
        e.getStyleClass().add("muted");
        VBox b = new VBox(0, v, e);
        b.getStyleClass().addAll("plano-detalle-tarjeta", variante);
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    private static Node item(String clase, String texto) {
        Region muestra = new Region();
        muestra.getStyleClass().addAll("plano-ley", clase);
        Label l = new Label(texto);
        l.setWrapText(true);
        HBox h = new HBox(10, muestra, l);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }
}
