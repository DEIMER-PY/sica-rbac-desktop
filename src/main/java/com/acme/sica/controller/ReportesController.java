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
import javafx.fxml.FXML;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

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
    @FXML private javafx.scene.layout.StackPane estadoSlot;
    private final com.acme.sica.view.Dona estadoDona = new com.acme.sica.view.Dona("visitas", com.acme.sica.view.Dona::colorEstado);
    @FXML private VBox empresaBox;
    @FXML private AreaChart<String, Number> horaChart;
    @FXML private MenuItem bitacoraPdf;
    @FXML private MenuItem bitacoraCsv;

    public ReportesController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        kVisitas = Ui.kpi(org.kordamp.ikonli.feather.Feather.ACTIVITY, "Visitas del periodo", "accent");
        kDentro = Ui.kpi(org.kordamp.ikonli.feather.Feather.USERS, "Dentro ahora", "success");
        kPermanencia = Ui.kpi(org.kordamp.ikonli.feather.Feather.CLOCK, "Permanencia media", "accent");
        kOlvidadas = Ui.kpi(org.kordamp.ikonli.feather.Feather.LOG_OUT, "Salidas olvidadas", "warning");
        kIncidentes = Ui.kpi(org.kordamp.ikonli.feather.Feather.ALERT_TRIANGLE, "Incidentes", "danger");
        kpiPane.getChildren().setAll(kVisitas, kDentro, kPermanencia, kOlvidadas, kIncidentes);

        // CategoryAxis + animación pierde las etiquetas al reemplazar datos (bug conocido de JavaFX)
        horaChart.setAnimated(false);
        estadoSlot.getChildren().setAll(estadoDona);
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

    /** Nombres de empresa en el orden del plano (por id): fijan la letra y el color de cada edificio. */
    private java.util.List<String> ordenEmpresas = java.util.List.of();

    private void cargar() {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Fx.async(() -> ctx.empresaService().listar(), empresas -> {
            ordenEmpresas = empresas.stream().sorted(java.util.Comparator.comparing(com.acme.sica.model.Empresa::id))
                    .map(com.acme.sica.model.Empresa::nombre).toList();
            Fx.async(() -> ctx.reporteService().resumen(d, h), this::pintar);
        }, err -> Fx.async(() -> ctx.reporteService().resumen(d, h), this::pintar));
    }

    private void pintar(ResumenOperativo r) {
        Ui.setKpi(kVisitas, r.totalVisitas());
        Ui.setKpi(kDentro, r.dentroAhora());
        Ui.setKpi(kPermanencia, formatearMinutos(r.permanenciaPromedioMin()));
        Ui.setKpi(kOlvidadas, r.salidasOlvidadas());
        Ui.setKpi(kIncidentes, r.incidentes());

        estadoDona.setDatos(r.porEstado());

        long max = r.porEmpresa().values().stream().mapToLong(Long::longValue).max().orElse(1);
        empresaBox.getChildren().setAll(r.porEmpresa().entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> {
                    int i = ordenEmpresas.indexOf(e.getKey());
                    return i < 0 ? Ui.barra(e.getKey(), e.getValue(), max)
                            : Ui.barra(e.getKey(), e.getValue(), max, com.acme.sica.view.Paleta.edificio(i),
                                    com.acme.sica.view.plano.EstadoPlano.codigo(i));
                })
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