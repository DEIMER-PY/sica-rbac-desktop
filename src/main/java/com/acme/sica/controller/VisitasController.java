package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Visita;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Historial de visitas con filtros, registro de incidentes asociados y exportación. */
public class VisitasController implements Disposable {

    private final AppContext ctx;
    private final ObservableList<Visita> datos = FXCollections.observableArrayList();
    private EventBus.Subscription sub;

    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private ComboBox<EstadoVisita> estado;
    @FXML private TextField buscar;
    @FXML private TableView<Visita> tabla;
    @FXML private javafx.scene.layout.HBox modoBox;
    @FXML private javafx.scene.control.ScrollPane cronoScroll;
    @FXML private com.acme.sica.view.Cronograma cronograma;
    private static final java.util.prefs.Preferences PREFS =
            java.util.prefs.Preferences.userNodeForPackage(VisitasController.class);
    @FXML private TableColumn<Visita, String> colId;
    @FXML private TableColumn<Visita, String> colPersona;
    @FXML private TableColumn<Visita, String> colDoc;
    @FXML private TableColumn<Visita, String> colEmpresa;
    @FXML private TableColumn<Visita, String> colEntrada;
    @FXML private TableColumn<Visita, String> colSalida;
    @FXML private TableColumn<Visita, EstadoVisita> colEstado;
    @FXML private TableColumn<Visita, String> colAprobo;
    @FXML private TableColumn<Visita, String> colPlaca;
    @FXML private Label resumen;
    @FXML private Button incidenteBtn;
    @FXML private Button salidaBtn;
    @FXML private Button pdfBtn;
    @FXML private Button csvBtn;

    public VisitasController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        desde.setValue(LocalDate.now().minusDays(7));
        hasta.setValue(LocalDate.now());
        estado.getItems().add(null);
        estado.getItems().addAll(EstadoVisita.values());
        new Filtros().valor(desde, desde.getValue()).valor(hasta, hasta.getValue()).valor(estado, null).texto(buscar) .colocarTras(buscar);

        Fx.col(colId, Visita::id);
        Fx.col(colPersona, Visita::personaNombre);
        Fx.col(colDoc, Visita::personaDocumento);
        Fx.col(colEmpresa, Visita::empresaDestinoNombre);
        Fx.col(colEntrada, v -> v.fechaEntrada());
        Fx.col(colSalida, v -> v.fechaSalida());
        Fx.col(colAprobo, Visita::aprobadaPorNombre);
        Fx.col(colPlaca, Visita::vehiculoPlaca);
        Fx.colObj(colEstado, Visita::estado);
        colEstado.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(EstadoVisita e, boolean empty) {
                super.updateItem(e, empty);
                setGraphic(empty || e == null ? null : Ui.badge(e));
            }
        });

        FilteredList<Visita> filtrada = new FilteredList<>(datos);
        Runnable aplicar = () -> {
            String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
            EstadoVisita e = estado.getValue();
            filtrada.setPredicate(v -> (e == null || v.estado() == e) && (t.isEmpty()
                    || Stream.of(v.personaNombre(), v.personaDocumento(), v.empresaDestinoNombre(), v.vehiculoPlaca())
                    .filter(Objects::nonNull).anyMatch(s -> s.toLowerCase().contains(t))));
        };
        buscar.textProperty().addListener((o, a, b) -> aplicar.run());
        estado.valueProperty().addListener((o, a, b) -> aplicar.run());
        SortedList<Visita> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.CALENDAR, "Sin visitas en este rango", "Amplíe las fechas o cambie el estado para ver más visitas."));
        resumen.textProperty().bind(Bindings.createStringBinding(
                () -> filtrada.size() + " de " + datos.size() + " visitas", filtrada, datos));

        // Cronograma y tabla comparten la selección: los botones de abajo funcionan en las dos vistas
        javafx.scene.Node vacioCrono = Ui.vacio(org.kordamp.ikonli.feather.Feather.CALENDAR, "Sin visitas en este rango",
                "Amplíe las fechas o cambie el estado para ver más visitas.");
        Runnable pintarCrono = () -> cronograma.mostrar(List.copyOf(filtrada), vacioCrono);
        filtrada.addListener((javafx.collections.ListChangeListener<Visita>) c -> pintarCrono.run());
        cronograma.seleccionProperty().addListener((o, a, b) -> {
            if (b != null && tabla.getSelectionModel().getSelectedItem() != b) {
                tabla.getSelectionModel().select(b);
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> cronograma.seleccionProperty().set(b));
        crearModos();

        var sel = tabla.getSelectionModel().selectedItemProperty();
        Ui.show(incidenteBtn, ctx.session().puede(Permiso.REGISTRAR_INCIDENTE));
        incidenteBtn.disableProperty().bind(sel.isNull());
        Ui.show(salidaBtn, ctx.session().puede(Permiso.REGISTRAR_SALIDA));
        salidaBtn.disableProperty().bind(Bindings.createBooleanBinding(
                () -> sel.get() == null || sel.get().estado() != EstadoVisita.DENTRO, sel));
        boolean exporta = ctx.session().puede(Permiso.GENERAR_REPORTE);
        Ui.show(pdfBtn, exporta);
        Ui.show(csvBtn, exporta);

        desde.valueProperty().addListener((o, a, b) -> onConsultar());
        hasta.valueProperty().addListener((o, a, b) -> onConsultar());
        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::onConsultar));
        onConsultar();
    }

    /** Selector Cronograma / Tabla; la elección se recuerda. */
    private void crearModos() {
        javafx.scene.control.ToggleGroup g = new javafx.scene.control.ToggleGroup();
        javafx.scene.control.ToggleButton crono = new javafx.scene.control.ToggleButton("Cronograma",
                new org.kordamp.ikonli.javafx.FontIcon(org.kordamp.ikonli.feather.Feather.BAR_CHART_2));
        javafx.scene.control.ToggleButton lista = new javafx.scene.control.ToggleButton("Tabla",
                new org.kordamp.ikonli.javafx.FontIcon(org.kordamp.ikonli.feather.Feather.LIST));
        crono.setToggleGroup(g);
        lista.setToggleGroup(g);
        crono.getStyleClass().add("left-pill");
        lista.getStyleClass().add("right-pill");
        modoBox.getChildren().setAll(crono, lista);
        g.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null) {
                g.selectToggle(a);   // siempre hay una vista elegida
                return;
            }
            boolean enCrono = b == crono;
            cronoScroll.setVisible(enCrono);
            tabla.setVisible(!enCrono);
            PREFS.putBoolean("cronograma", enCrono);
        });
        g.selectToggle(PREFS.getBoolean("cronograma", true) ? crono : lista);
    }

    private LocalDateTime inicio() {
        return (desde.getValue() == null ? LocalDate.now().minusDays(7) : desde.getValue()).atStartOfDay();
    }

    private LocalDateTime fin() {
        return (hasta.getValue() == null ? LocalDate.now() : hasta.getValue()).plusDays(1).atStartOfDay();
    }

    @FXML
    private void onConsultar() {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Fx.async(() -> ctx.accesoService().visitas(d, h), datos::setAll);
    }

    @FXML
    private void onIncidente() {
        Visita v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) {
            return;
        }
        TextArea descripcion = new TextArea();
        descripcion.setPrefRowCount(5);
        descripcion.setWrapText(true);
        descripcion.setPromptText("Describa lo ocurrido: hora, lugar, personas involucradas, acciones tomadas…");
        boolean ok = Forms.create()
                .field("Visita", new Label("#" + v.id() + " · " + v.personaNombre() + " · " + Fx.fecha(v.fechaEntrada())))
                .field("Descripción *", descripcion)
                .show(tabla.getScene().getWindow(), "Registrar incidente de seguridad", descripcion);
        if (!ok) {
            return;
        }
        Fx.async(() -> ctx.incidenteService().registrar(v.id(), descripcion.getText()), i ->
                Avisos.advertencia("Incidente registrado", "Incidente #" + i.id() + " asociado a la visita #" + v.id() + "."));
    }

    @FXML
    private void onSalida() {
        Visita v = tabla.getSelectionModel().getSelectedItem();
        if (v != null && Fx.confirmar("¿Registrar la salida de " + v.personaNombre() + "?", "Quedará registrada con la hora actual.")) {
            Fx.async(() -> ctx.accesoService().registrarSalida(v.id()), x -> onConsultar());
        }
    }

    @FXML
    private void onPdf() {
        exportar(new PdfReportExporter());
    }

    @FXML
    private void onCsv() {
        exportar(new CsvReportExporter());
    }

    private void exportar(ReportExporter formato) {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(),
                () -> ctx.reporteService().reporteVisitas(d, h), formato, "visitas");
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
