package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.Permiso;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.Objects;

/** Consulta de incidentes de seguridad registrados por el Supervisor. */
public class IncidentesController implements Disposable {

    private final AppContext ctx;
    private final ObservableList<Incidente> datos = FXCollections.observableArrayList();
    private EventBus.Subscription sub;

    @FXML private TextField buscar;
    @FXML private Button pdfBtn;
    @FXML private Button csvBtn;
    @FXML private TableView<Incidente> tabla;
    @FXML private TableColumn<Incidente, String> colId;
    @FXML private TableColumn<Incidente, String> colFecha;
    @FXML private TableColumn<Incidente, String> colPersona;
    @FXML private TableColumn<Incidente, String> colVisita;
    @FXML private TableColumn<Incidente, String> colReporta;
    @FXML private Label detalleMeta;
    @FXML private TextArea detalle;

    public IncidentesController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        new Filtros().texto(buscar).colocarTras(buscar);
        Fx.col(colId, Incidente::id);
        Fx.col(colFecha, i -> i.fecha());
        Fx.col(colPersona, Incidente::personaNombre);
        Fx.col(colVisita, i -> "#" + i.visitaId());
        Fx.col(colReporta, Incidente::reportadoPorNombre);

        FilteredList<Incidente> filtrada = new FilteredList<>(datos);
        buscar.textProperty().addListener((o, a, t) -> filtrada.setPredicate(i -> t == null || t.isBlank()
                || (i.descripcion() + " " + Objects.toString(i.personaNombre(), "") + " " + i.reportadoPorNombre())
                .toLowerCase().contains(t.toLowerCase())));
        SortedList<Incidente> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.ALERT_TRIANGLE, "Sin incidentes registrados", "Cuando un supervisor reporte un incidente aparecerá aquí."));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, i) -> {
            detalle.setText(i == null ? "" : i.descripcion());
            detalleMeta.setText(i == null ? "Seleccione un incidente." : "Incidente #" + i.id() + " · " + Fx.fecha(i.fecha())
                    + "\nPersona: " + i.personaNombre() + " (visita #" + i.visitaId() + ")\nReportado por: " + i.reportadoPorNombre());
        });
        detalleMeta.setText("Seleccione un incidente.");

        boolean exporta = ctx.session().puede(Permiso.GENERAR_REPORTE);
        Ui.show(pdfBtn, exporta);
        Ui.show(csvBtn, exporta);
        sub = EventBus.get().subscribe(e -> Platform.runLater(this::cargar), AuditActions.REGISTRO_INCIDENTE);
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.incidenteService().listar(), datos::setAll);
    }

    @FXML
    private void onPdf() {
        exportar(new PdfReportExporter());
    }

    @FXML
    private void onCsv() {
        exportar(new CsvReportExporter());
    }

    private void exportar(ReportExporter f) {
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteIncidentes(),
                f, "incidentes");
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
