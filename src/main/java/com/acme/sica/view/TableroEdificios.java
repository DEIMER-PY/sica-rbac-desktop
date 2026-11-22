package com.acme.sica.view;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Visita;
import com.acme.sica.view.plano.EstadoPlano;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tablero por edificio: una tarjeta por empresa con cuántos hay dentro, de qué tipo, quién espera aprobación y la
 * última entrada. Al pulsar una tarjeta se despliega la lista de personas dentro. Reemplaza al plano dibujado:
 * la misma información, legible de un vistazo y sin ilustración.
 */
public class TableroEdificios extends FlowPane {

    private static final int AVATARES = 5;
    private final Set<Integer> abiertas = new HashSet<>();
    private EstadoPlano estado = EstadoPlano.VACIO;

    public TableroEdificios() {
        super(14, 14);
        setRowValignment(javafx.geometry.VPos.TOP);   // por defecto alinea por línea base y las tarjetas se descuadran
        getStyleClass().add("tablero-edificios");
    }

    public void actualizar(EstadoPlano nuevo) {
        estado = Objects.requireNonNull(nuevo);
        pintar();
    }

    private void pintar() {
        List<Empresa> empresas = estado.empresas();
        int maximo = empresas.stream().mapToInt(e -> estado.dentro(e.id()).size()).max().orElse(0);
        getChildren().setAll(java.util.stream.IntStream.range(0, empresas.size())
                .mapToObj(i -> tarjeta(empresas.get(i), i, maximo)).toList());
        if (!estado.dentroSinEmpresa().isEmpty()) {
            Label extra = new Label(estado.dentroSinEmpresa().size() + " dentro sin empresa asignada");
            extra.getStyleClass().addAll("badge", "neutral");
            getChildren().add(extra);
        }
    }

    private Node tarjeta(Empresa e, int indice, int maximo) {
        List<Visita> dentro = estado.dentro(e.id()).stream()
                .sorted(Comparator.comparing(Visita::fechaEntrada, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
        long esperando = estado.pendientes(e.id());
        String color = Paleta.edificio(indice);

        Label placa = new Label(EstadoPlano.codigo(indice));
        placa.getStyleClass().add("edificio-placa");
        placa.setStyle("-fx-background-color: " + color + ";");
        Label nombre = new Label(e.nombre());
        nombre.getStyleClass().add("edificio-nombre");
        nombre.setMinWidth(0);
        Label tipos = new Label(dentro.isEmpty() ? "Sin ocupantes" : desglose(dentro));
        tipos.getStyleClass().add("edificio-tipos");
        VBox titulo = new VBox(1, nombre, tipos);
        titulo.setMinWidth(0);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        Label cifra = new Label(String.valueOf(dentro.size()));
        cifra.getStyleClass().add("edificio-cifra");
        Label dentroTxt = new Label("dentro");
        dentroTxt.getStyleClass().add("edificio-tipos");
        VBox numero = new VBox(-4, cifra, dentroTxt);
        numero.setAlignment(Pos.CENTER_RIGHT);
        numero.setMinWidth(Region.USE_PREF_SIZE);
        HBox cabeza = new HBox(12, placa, titulo, numero);
        cabeza.setAlignment(Pos.CENTER_LEFT);

        // barra de ocupación relativa al edificio más lleno
        Region pista = new Region();
        pista.getStyleClass().add("edificio-pista");
        Region relleno = new Region();
        relleno.getStyleClass().add("edificio-relleno");
        relleno.setStyle("-fx-background-color: " + color + ";");
        relleno.maxWidthProperty().bind(pista.widthProperty().multiply(maximo == 0 ? 0 : (double) dentro.size() / maximo));
        StackPane barra = new StackPane(pista, relleno);
        StackPane.setAlignment(relleno, Pos.CENTER_LEFT);

        HBox caras = new HBox(-8);
        caras.setAlignment(Pos.CENTER_LEFT);
        dentro.stream().limit(AVATARES).forEach(v -> caras.getChildren().add(Ui.avatar(v.personaFoto(), v.personaNombre(), 28)));
        if (dentro.size() > AVATARES) {
            Label mas = new Label("+" + (dentro.size() - AVATARES));
            mas.getStyleClass().add("edificio-mas");
            caras.getChildren().add(mas);
        }
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox pie = new HBox(8, caras, sp);
        pie.setAlignment(Pos.CENTER_LEFT);
        pie.setMinHeight(28);   // misma altura con o sin ocupantes
        if (esperando > 0) {
            Label esp = new Label(esperando + (esperando == 1 ? " espera" : " esperan"), new FontIcon(Feather.CLOCK));
            esp.getStyleClass().addAll("badge", "warning");
            pie.getChildren().add(esp);
        }
        LocalDateTime ultima = dentro.isEmpty() ? null : dentro.get(0).fechaEntrada();
        if (ultima != null) {
            Label u = new Label("últ. " + ultima.format(Fx.HORA));
            u.getStyleClass().add("edificio-tipos");
            pie.getChildren().add(u);
        }

        VBox caja = new VBox(12, cabeza, barra, pie);
        boolean abierta = abiertas.contains(e.id()) && !dentro.isEmpty();
        if (abierta) {
            VBox lista = new VBox(2);
            lista.getStyleClass().add("edificio-lista");
            dentro.forEach(v -> lista.getChildren().add(filaPersona(v)));
            caja.getChildren().add(lista);
        }
        Button b = new Button(null, caja);
        b.getStyleClass().add("edificio-tarjeta");
        b.setStyle("-edificio-color: " + color + ";");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setAccessibleText(estado.describir(e) + (dentro.isEmpty() ? "" : abierta ? ". Pulse para ocultar la lista" : ". Pulse para ver quién está dentro"));
        b.setOnAction(ev -> {
            if (!abiertas.remove(e.id())) {
                abiertas.add(e.id());
            }
            pintar();
        });
        return b;
    }

    private static Node filaPersona(Visita v) {
        Label n = new Label(v.personaNombre());
        n.getStyleClass().add("edificio-persona");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label h = new Label(v.fechaEntrada() == null ? "" : v.fechaEntrada().format(Fx.HORA));
        h.getStyleClass().add("edificio-tipos");
        HBox f = new HBox(8, Ui.avatar(v.personaFoto(), v.personaNombre(), 22), n, sp, h);
        f.setAlignment(Pos.CENTER_LEFT);
        return f;
    }

    /** «8 empleados · 4 visitantes». */
    private static String desglose(List<Visita> dentro) {
        Map<String, Long> porTipo = dentro.stream().collect(Collectors.groupingBy(
                v -> v.tipoPersona() == null ? "otro" : v.tipoPersona().toString().toLowerCase(), Collectors.counting()));
        return porTipo.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(en -> en.getValue() + " " + plural(en.getKey(), en.getValue()))
                .collect(Collectors.joining(" · "));
    }

    private static String plural(String tipo, long n) {
        if (n == 1) {
            return tipo;
        }
        return tipo.endsWith("r") || tipo.endsWith("l") ? tipo + "es" : tipo + "s";
    }
}
