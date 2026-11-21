package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import com.acme.sica.view.Ui;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Visor de la bitácora de auditoría con filtros por fecha, acción, usuario y texto. */
public class BitacoraController implements Disposable {

    private static final String TODAS = "(todas)";
    private static final String TODOS = "(todos)";

    private final AppContext ctx;
    private final ObservableList<RegistroAuditoria> datos = FXCollections.observableArrayList();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(600));
    private EventBus.Subscription sub;

    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private ComboBox<String> accion;
    @FXML private ComboBox<String> usuario;
    @FXML private TextField buscar;
    @FXML private TableView<RegistroAuditoria> tabla;
    @FXML private TableColumn<RegistroAuditoria, String> colId;
    @FXML private TableColumn<RegistroAuditoria, String> colFecha;
    @FXML private TableColumn<RegistroAuditoria, String> colUsuario;
    @FXML private TableColumn<RegistroAuditoria, String> colAccion;
    @FXML private TableColumn<RegistroAuditoria, String> colTabla;
    @FXML private TableColumn<RegistroAuditoria, String> colRegistro;
    @FXML private TableColumn<RegistroAuditoria, String> colDetalles;
    @FXML private Label resumen;

    public BitacoraController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        desde.setValue(LocalDate.now().minusDays(1));
        hasta.setValue(LocalDate.now());
        new Filtros().valor(desde, desde.getValue()).valor(hasta, hasta.getValue()).valor(accion, null)
                .valor(usuario, null).texto(buscar).colocarTras(buscar);
        Fx.col(colId, RegistroAuditoria::id);
        Fx.col(colFecha, r -> r.fechaHora());
        Fx.col(colUsuario, r -> r.usuarioNombre() == null ? "Sistema" : r.usuarioNombre());
        Fx.col(colAccion, RegistroAuditoria::accion);
        Fx.col(colTabla, RegistroAuditoria::tabla);
        Fx.col(colRegistro, RegistroAuditoria::registroId);
        Fx.col(colDetalles, RegistroAuditoria::detalles);
        tabla.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(RegistroAuditoria r, boolean empty) {
                super.updateItem(r, empty);
                getStyleClass().removeAll("row-danger", "row-warning");
                setTooltip(empty || r == null || r.detalles() == null ? null : new Tooltip(r.detalles()));
                if (!empty && r != null) {
                    if (r.accion().contains("DENEGADO") || r.accion().contains("FALLIDO")) {
                        getStyleClass().add("row-danger");
                    } else if (r.accion().contains("OLVIDADA") || r.accion().contains("INCIDENTE")) {
                        getStyleClass().add("row-warning");
                    }
                }
            }
        });

        FilteredList<RegistroAuditoria> filtrada = new FilteredList<>(datos);
        Runnable aplicar = () -> {
            String a = accion.getValue();
            String u = usuario.getValue();
            String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
            filtrada.setPredicate(r -> (a == null || TODAS.equals(a) || a.equals(r.accion()))
                    && (u == null || TODOS.equals(u) || u.equals(nombreUsuario(r)))
                    && (t.isEmpty() || Objects.toString(r.detalles(), "").toLowerCase().contains(t)));
        };
        accion.valueProperty().addListener((o, x, y) -> aplicar.run());
        usuario.valueProperty().addListener((o, x, y) -> aplicar.run());
        buscar.textProperty().addListener((o, x, y) -> aplicar.run());
        SortedList<RegistroAuditoria> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.SHIELD, "Sin registros en este rango", "Amplíe las fechas o quite filtros para ver más acciones auditadas."));
        resumen.textProperty().bind(Bindings.createStringBinding(
                () -> filtrada.size() + " de " + datos.size() + " registros", filtrada, datos));

        desde.valueProperty().addListener((o, a, b) -> cargar());
        hasta.valueProperty().addListener((o, a, b) -> cargar());
        // Agrupa ráfagas de eventos en una sola recarga
        debounce.setOnFinished(e -> cargar());
        sub = EventBus.get().subscribe(e -> true, e -> Platform.runLater(debounce::playFromStart));
        cargar();
    }

    private static String nombreUsuario(RegistroAuditoria r) {
        return r.usuarioNombre() == null ? "Sistema" : r.usuarioNombre();
    }

    private LocalDateTime inicio() {
        return (desde.getValue() == null ? LocalDate.now() : desde.getValue()).atStartOfDay();
    }

    private LocalDateTime fin() {
        return (hasta.getValue() == null ? LocalDate.now() : hasta.getValue()).plusDays(1).atStartOfDay();
    }

    private void cargar() {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Fx.async(() -> ctx.bitacoraService().consultar(d, h), lista -> {
            datos.setAll(lista);
            actualizarCombo(accion, TODAS, lista, RegistroAuditoria::accion);
            actualizarCombo(usuario, TODOS, lista, BitacoraController::nombreUsuario);
        });
    }

    private static void actualizarCombo(ComboBox<String> combo, String todos, List<RegistroAuditoria> lista,
                                        Function<RegistroAuditoria, String> campo) {
        String actual = combo.getValue();
        List<String> valores = lista.stream().map(campo).filter(Objects::nonNull).distinct()
                .sorted(Comparator.naturalOrder()).toList();
        combo.getItems().setAll(todos);
        combo.getItems().addAll(valores);
        combo.setValue(actual != null && combo.getItems().contains(actual) ? actual : null);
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
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteBitacora(d, h),
                f, "bitacora");
    }

    @Override
    public void dispose() {
        debounce.stop();
        if (sub != null) {
            sub.close();
        }
    }
}
