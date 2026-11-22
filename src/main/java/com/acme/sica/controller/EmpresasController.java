package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Paleta;
import com.acme.sica.view.Ui;
import com.acme.sica.view.plano.EstadoPlano;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Empresas del complejo como tablero: cada tarjeta es un edificio con su contacto, sus funcionarios, cuántos hay
 * dentro y la actividad de los últimos 14 días. Las cifras solo aparecen si el rol puede consultarlas.
 */
public class EmpresasController implements Disposable {

    private static final PseudoClass ELEGIDA = PseudoClass.getPseudoClass("elegida");
    private static final int DIAS = 14;

    /** Lo que se sabe de cada empresa; {@code null} si el rol no puede consultarlo. */
    record Actividad(Map<Integer, Long> funcionarios, Map<Integer, Long> dentro, Map<Integer, long[]> visitasPorDia) {
        static final Actividad NADA = new Actividad(null, null, null);
    }

    private final AppContext ctx;
    private final ObjectProperty<Empresa> seleccion = new SimpleObjectProperty<>();
    private List<Empresa> datos = List.of();
    private final Map<Integer, Node> nodos = new java.util.HashMap<>();
    private Actividad actividad = Actividad.NADA;
    private EventBus.Subscription sub;

    @FXML private TextField buscar;
    @FXML private Label resumen;
    @FXML private Button nuevoBtn;
    @FXML private Button editarBtn;
    @FXML private Button eliminarBtn;
    @FXML private FlowPane tarjetas;

    public EmpresasController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        new Filtros().texto(buscar).colocarTras(buscar);
        buscar.textProperty().addListener((o, a, t) -> pintar());
        Ui.show(nuevoBtn, ctx.session().puede(Permiso.CREAR_EMPRESA));
        Ui.show(editarBtn, ctx.session().puede(Permiso.EDITAR_EMPRESA));
        Ui.show(eliminarBtn, ctx.session().puede(Permiso.ELIMINAR_EMPRESA));
        editarBtn.disableProperty().bind(seleccion.isNull());
        eliminarBtn.disableProperty().bind(seleccion.isNull());
        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::cargarActividad));
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.empresaService().listar(), lista -> {
            datos = lista.stream().sorted(Comparator.comparing(Empresa::id)).toList();
            if (seleccion.get() != null) {
                seleccion.set(datos.stream().filter(e -> e.id().equals(seleccion.get().id())).findFirst().orElse(null));
            }
            pintar();
            cargarActividad();
        });
    }

    private void cargarActividad() {
        boolean usuarios = ctx.session().puede(Permiso.VER_USUARIOS);
        boolean visitas = ctx.session().puede(Permiso.VER_VISITAS);
        boolean dentro = ctx.session().puede(Permiso.MODO_EVACUACION);
        Fx.async(() -> {
            LocalDate hoy = LocalDate.now();
            Map<Integer, Long> fun = usuarios ? contar(() -> ctx.usuarioService().listar().stream()
                    .filter(Usuario::activo).map(Usuario::empresaId).toList()) : null;
            Map<Integer, Long> den = dentro ? contar(() -> ctx.accesoService().personasDentro().stream()
                    .map(Visita::empresaDestinoId).toList()) : null;
            Map<Integer, long[]> serie = null;
            if (visitas) {
                LocalDateTime desde = hoy.minusDays(DIAS - 1L).atStartOfDay();
                serie = ctx.accesoService().visitas(desde, hoy.plusDays(1).atStartOfDay()).stream()
                        .filter(v -> v.empresaDestinoId() != null && v.fechaEntrada() != null)
                        .collect(Collectors.groupingBy(Visita::empresaDestinoId, Collectors.collectingAndThen(Collectors.toList(), vs -> {
                            long[] d = new long[DIAS];
                            vs.forEach(v -> {
                                int i = (int) java.time.temporal.ChronoUnit.DAYS.between(desde.toLocalDate(), v.fechaEntrada().toLocalDate());
                                if (i >= 0 && i < DIAS) {
                                    d[i]++;
                                }
                            });
                            return d;
                        })));
            }
            return new Actividad(fun, den, serie);
        }, a -> {
            actividad = a;
            pintar();
        }, err -> { });
    }

    private static Map<Integer, Long> contar(Supplier<List<Integer>> ids) {
        return ids.get().stream().filter(java.util.Objects::nonNull)
                .collect(Collectors.groupingBy(i -> i, Collectors.counting()));
    }

    private void pintar() {
        String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
        List<Empresa> visibles = datos.stream().filter(e -> t.isEmpty()
                || (e.nombre() + " " + e.contactoPrincipal()).toLowerCase().contains(t)).toList();
        resumen.setText(visibles.size() == datos.size() ? datos.size() + (datos.size() == 1 ? " empresa" : " empresas")
                : visibles.size() + " de " + datos.size() + " empresas");
        if (visibles.isEmpty()) {
            tarjetas.getChildren().setAll(datos.isEmpty()
                    ? Ui.vacio(Feather.BRIEFCASE, "Aún no hay empresas", "Registre la primera empresa del complejo con «Nueva empresa».")
                    : Ui.vacio(Feather.SEARCH, "Ninguna empresa coincide", "Pruebe con otro nombre o contacto."));
            return;
        }
        nodos.clear();
        tarjetas.getChildren().setAll(visibles.stream().map(e -> tarjeta(e, datos.indexOf(e))).toList());
    }

    private Node tarjeta(Empresa e, int indice) {
        String color = Paleta.edificio(indice);
        Label placa = new Label(EstadoPlano.codigo(indice));
        placa.getStyleClass().add("edificio-placa");
        placa.setStyle("-fx-background-color: " + color + ";");
        Label nombre = new Label(e.nombre());
        nombre.getStyleClass().add("edificio-nombre");
        Label contacto = new Label(e.contactoPrincipal() == null || e.contactoPrincipal().isBlank()
                ? "Sin contacto principal" : e.contactoPrincipal(), new FontIcon(Feather.USER));
        contacto.getStyleClass().add("edificio-tipos");
        VBox titulo = new VBox(2, nombre, contacto);
        titulo.setMinWidth(0);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        HBox cabeza = new HBox(12, placa, titulo);
        cabeza.setAlignment(Pos.CENTER_LEFT);

        HBox cifras = new HBox(8);
        if (actividad.funcionarios() != null) {
            cifras.getChildren().add(cifra(actividad.funcionarios().getOrDefault(e.id(), 0L), "funcionarios", Feather.BRIEFCASE));
        }
        if (actividad.dentro() != null) {
            cifras.getChildren().add(cifra(actividad.dentro().getOrDefault(e.id(), 0L), "dentro ahora", Feather.LOG_IN));
        }
        long[] serie = actividad.visitasPorDia() == null ? null
                : actividad.visitasPorDia().getOrDefault(e.id(), new long[DIAS]);
        if (serie != null) {
            cifras.getChildren().add(cifra(java.util.Arrays.stream(serie).sum(), "visitas 14 d", Feather.ACTIVITY));
        }
        VBox caja = new VBox(14, cabeza);
        if (!cifras.getChildren().isEmpty()) {
            caja.getChildren().add(cifras);
        }
        if (serie != null) {
            caja.getChildren().add(barras(serie, color));
        }
        caja.getStyleClass().add("empresa-tarjeta");
        nodos.put(e.id(), caja);
        caja.setFocusTraversable(true);
        caja.setAccessibleText(e.nombre() + ", contacto " + contacto.getText() + ". Pulse para seleccionar.");
        caja.pseudoClassStateChanged(ELEGIDA, seleccion.get() != null && seleccion.get().id().equals(e.id()));
        caja.setOnMouseClicked(ev -> {
            elegir(e);
            if (ev.getButton() == MouseButton.PRIMARY && ev.getClickCount() == 2 && !editarBtn.isDisabled() && editarBtn.isVisible()) {
                onEditar();
            }
        });
        caja.setOnKeyPressed(ev -> {
            switch (ev.getCode()) {
                case ENTER, SPACE -> elegir(e);
                default -> { }
            }
        });
        return caja;
    }

    private void elegir(Empresa e) {
        seleccion.set(e);
        nodos.forEach((id, n) -> n.pseudoClassStateChanged(ELEGIDA, id.equals(e.id())));
    }

    private static Node cifra(long n, String texto, org.kordamp.ikonli.Ikon icono) {
        Label num = new Label(String.valueOf(n), new FontIcon(icono));
        num.getStyleClass().add("empresa-cifra");
        Label t = new Label(texto);
        t.setMinWidth(Region.USE_PREF_SIZE);
        t.getStyleClass().add("edificio-tipos");
        VBox v = new VBox(0, num, t);
        v.getStyleClass().add("empresa-dato");
        HBox.setHgrow(v, Priority.ALWAYS);
        v.setMaxWidth(Double.MAX_VALUE);
        return v;
    }

    /** Mini gráfico de barras: visitas por día en las últimas dos semanas (hoy a la derecha). */
    private static Node barras(long[] serie, String color) {
        long max = Math.max(1, java.util.Arrays.stream(serie).max().orElse(1));
        HBox h = new HBox(3);
        h.setAlignment(Pos.BOTTOM_LEFT);
        h.getStyleClass().add("empresa-barras");
        LocalDate desde = LocalDate.now().minusDays(DIAS - 1L);
        for (int i = 0; i < serie.length; i++) {
            Region b = new Region();
            b.getStyleClass().add("empresa-barra");
            double alto = serie[i] == 0 ? 3 : 6 + 34.0 * serie[i] / max;
            b.setMinHeight(alto);
            b.setPrefHeight(alto);
            b.setMaxHeight(alto);
            b.setStyle("-fx-background-color: " + (serie[i] == 0 ? "-color-border-default" : color) + ";");
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setMaxWidth(Double.MAX_VALUE);
            LocalDate d = desde.plusDays(i);
            Tooltip.install(b, new Tooltip(d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.forLanguageTag("es")))
                    + ": " + serie[i] + (serie[i] == 1 ? " visita" : " visitas")));
            h.getChildren().add(b);
        }
        h.setMinHeight(42);
        h.setPrefHeight(42);
        return h;
    }

    @FXML
    private void onNuevo() {
        formulario(null);
    }

    @FXML
    private void onEditar() {
        formulario(seleccion.get());
    }

    private void formulario(Empresa actual) {
        TextField nombre = new TextField(actual == null ? "" : actual.nombre());
        TextField contacto = new TextField(actual == null || actual.contactoPrincipal() == null ? "" : actual.contactoPrincipal());
        if (!Forms.create().field("Nombre *", nombre).field("Contacto principal", contacto)
                .show(tarjetas.getScene().getWindow(), actual == null ? "Nueva empresa" : "Editar empresa", nombre)) {
            return;
        }
        Empresa e = new Empresa(actual == null ? null : actual.id(), nombre.getText(), contacto.getText());
        Fx.async(() -> actual == null ? ctx.empresaService().crear(e) : ctx.empresaService().actualizar(e), ok -> {
            Avisos.exito(actual == null ? "Empresa creada" : "Empresa actualizada", ok.nombre());
            seleccion.set(ok);
            cargar();
        });
    }

    @FXML
    private void onEliminar() {
        Empresa e = seleccion.get();
        if (e == null || !Fx.confirmarPeligro("¿Eliminar " + e.nombre() + "?", "Si la empresa tiene funcionarios, personas o visitas asociadas, el sistema no lo permitirá para conservar el historial.", "Eliminar empresa")) {
            return;
        }
        Fx.asyncRun(() -> ctx.empresaService().eliminar(e.id()), () -> {
            Avisos.exito("Empresa eliminada", e.nombre());
            seleccion.set(null);
            cargar();
        });
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
