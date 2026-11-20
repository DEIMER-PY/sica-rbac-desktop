package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.model.Permiso;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.report.ResumenOperativo;
import com.acme.sica.report.TablaReporte;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;

/** Reportes operativos con gráficos JavaFX y exportación PDF/CSV (Strategy). */
public class ReportesController {

    private final AppContext ctx;
    private VBox kVisitas;
    private VBox kDentro;
    private VBox kPermanencia;
    private VBox kOlvidadas;
    private VBox kIncidentes;

    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private javafx.scene.layout.Pane kpiPane;
    @FXML private PieChart estadoChart;
    @FXML private VBox empresaBox;
    @FXML private AreaChart<String, Number> horaChart;
    @FXML private MenuItem bitacoraPdf;
    @FXML private MenuItem bitacoraCsv;

    public ReportesController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        kVisitas = Ui.kpi(Material2AL.HISTORY, "Visitas del periodo", "accent");
        kDentro = Ui.kpi(Material2MZ.PEOPLE, "Dentro ahora", "success");
        kPermanencia = Ui.kpi(Material2AL.ACCESS_TIME, "Permanencia promedio", "accent");
        kOlvidadas = Ui.kpi(Material2MZ.WARNING, "Salidas olvidadas", "warning");
        kIncidentes = Ui.kpi(Material2MZ.REPORT_PROBLEM, "Incidentes", "danger");
        kpiPane.getChildren().setAll(kVisitas, kDentro, kPermanencia, kOlvidadas, kIncidentes);

        // CategoryAxis + animación pierde las etiquetas al reemplazar datos (bug conocido de JavaFX)
        horaChart.setAnimated(false);
        Fx.ejeEntero((javafx.scene.chart.NumberAxis) horaChart.getYAxis());

        boolean auditoria =ctx.session().puede(Permiso.GENERAR_REPORTE_AUDITORIA);
        bitacoraPdf.setVisible(auditoria);
        bitacoraCsv.setVisible(auditoria);

        desde.setValue(LocalDate.now().minusDays(7));
        hasta.setValue(LocalDate.now());
        desde.valueProperty().addListener((o, a, b) -> cargar());
        hasta.valueProperty().addListener((o, a, b) -> cargar());
        cargar();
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
        Fx.async(() -> ctx.reporteService().resumen(d, h), this::pintar);
    }

    private void pintar(ResumenOperativo r) {
        Ui.setKpi(kVisitas, r.totalVisitas());
        Ui.setKpi(kDentro, r.dentroAhora());
        Ui.setKpi(kPermanencia, formatearMinutos(r.permanenciaPromedioMin()));
        Ui.setKpi(kOlvidadas, r.salidasOlvidadas());
        Ui.setKpi(kIncidentes, r.incidentes());

        estadoChart.setData(FXCollections.observableArrayList(r.porEstado().entrySet().stream()
                .map(e -> new PieChart.Data(e.getKey() + " (" + e.getValue() + ")", e.getValue()))
                .toList()));
        estadoChart.getData().forEach(d -> Tooltip.install(d.getNode(), new Tooltip(d.getName())));

        long max = r.porEmpresa().values().stream().mapToLong(Long::longValue).max().orElse(1);
        empresaBox.getChildren().setAll(r.porEmpresa().entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> Ui.barra(e.getKey(), e.getValue(), max))
                .toList());
        if (r.porEmpresa().isEmpty()) {
            empresaBox.getChildren().setAll(new javafx.scene.control.Label("Sin visitas en el periodo."));
        }

        XYChart.Series<String, Number> porHora = new XYChart.Series<>();
        IntStream.rangeClosed(0, 23).forEach(hora ->
                porHora.getData().add(new XYChart.Data<>(String.format("%02d", hora), r.porHora().getOrDefault(hora, 0L))));
        horaChart.getData().setAll(porHora);
    }

    static String formatearMinutos(double minutos) {
        if (minutos <= 0) {
            return "—";
        }
        long total = Math.round(minutos);
        return total < 60 ? total + " min" : (total / 60) + " h " + (total % 60) + " min";
    }

    @FXML
    private void onHoy() {
        rango(0);
    }

    @FXML
    private void onSemana() {
        rango(7);
    }

    @FXML
    private void onMes() {
        rango(30);
    }

    private void rango(int dias) {
        hasta.setValue(LocalDate.now());
        desde.setValue(LocalDate.now().minusDays(dias));
    }

    @FXML
    private void onVisitasPdf() {
        exportar(r -> ctx.reporteService().reporteVisitas(r[0], r[1]), new PdfReportExporter(), "visitas");
    }

    @FXML
    private void onVisitasCsv() {
        exportar(r -> ctx.reporteService().reporteVisitas(r[0], r[1]), new CsvReportExporter(), "visitas");
    }

    @FXML
    private void onIncidentesPdf() {
        exportar(r -> ctx.reporteService().reporteIncidentes(), new PdfReportExporter(), "incidentes");
    }

    @FXML
    private void onBitacoraPdf() {
        exportar(r -> ctx.reporteService().reporteBitacora(r[0], r[1]), new PdfReportExporter(), "bitacora");
    }

    @FXML
    private void onBitacoraCsv() {
        exportar(r -> ctx.reporteService().reporteBitacora(r[0], r[1]), new CsvReportExporter(), "bitacora");
    }

    @FXML
    private void onEvacuacionPdf() {
        exportar(r -> ctx.reporteService().reporteEvacuacion(), new PdfReportExporter(), "evacuacion");
    }

    /** El rango se lee en el hilo de UI y se entrega a la función que corre en segundo plano. */
    private void exportar(Function<LocalDateTime[], TablaReporte> reporte, ReportExporter formato, String nombre) {
        LocalDateTime[] rango = {inicio(), fin()};
        Exportador.exportar(kpiPane.getScene().getWindow(), ctx.reporteService(), () -> reporte.apply(rango), formato, nombre);
    }
}