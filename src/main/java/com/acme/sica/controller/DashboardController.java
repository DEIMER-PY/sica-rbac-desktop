package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.report.ResumenOperativo;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.stream.IntStream;

public class DashboardController implements Disposable {

    private static final int MAX_FEED = 12;

    /** Traducción de acciones de la bitácora a texto e ícono legibles (Map + lambdas en lugar de if/else). */
    private static final Map<String, Ikon> ICONOS = Map.ofEntries(
            Map.entry(AuditActions.CHECK_IN, Material2AL.LOGIN),
            Map.entry(AuditActions.CHECK_OUT, Material2AL.EXIT_TO_APP),
            Map.entry(AuditActions.SOLICITUD_INGRESO, Material2AL.HOURGLASS_EMPTY),
            Map.entry(AuditActions.APROBACION_VISITA, Material2AL.CHECK_CIRCLE),
            Map.entry(AuditActions.RECHAZO_VISITA, Material2AL.CANCEL),
            Map.entry(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA, Material2MZ.WARNING),
            Map.entry(AuditActions.INGRESO_DENEGADO, Material2AL.BLOCK),
            Map.entry(AuditActions.REGISTRO_INCIDENTE, Material2MZ.REPORT_PROBLEM),
            Map.entry(AuditActions.PRE_REGISTRO_VISITA, Material2MZ.PERSON_ADD),
            Map.entry(AuditActions.LOGIN_EXITOSO, Material2AL.ACCOUNT_CIRCLE),
            Map.entry(AuditActions.LOGIN_FALLIDO, Material2AL.LOCK));

    private final AppContext ctx;
    private EventBus.Subscription sub;
    private VBox kDentro;
    private VBox kPendientes;
    private VBox kVisitas;
    private VBox kOlvidadas;
    private VBox kIncidentes;
    private int eventos;

    @FXML private Label saludo;
    @FXML private Label subtitulo;
    @FXML private FlowPane kpiPane;
    @FXML private VBox chartCard;
    @FXML private BarChart<String, Number> horaChart;
    @FXML private VBox feedBox;
    @FXML private Label feedEmpty;
    @FXML private Label feedCount;

    public DashboardController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        Usuario u = ctx.session().usuario().orElseThrow();
        int h = LocalTime.now().getHour();
        saludo.setText((h < 12 ? "Buenos días" : h < 19 ? "Buenas tardes" : "Buenas noches") + ", " + u.nombre().split(" ")[0]);
        subtitulo.setText(u.rolNombre() + " · " + LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM yyyy",
                new java.util.Locale("es", "CO"))));

        javafx.scene.chart.NumberAxis y = (javafx.scene.chart.NumberAxis) horaChart.getYAxis();
        y.setTickUnit(1);
        y.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number n) {
                return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
            }

            @Override
            public Number fromString(String s) {
                return Integer.parseInt(s);
            }
        });

        boolean reportes = ctx.session().puede(Permiso.GENERAR_REPORTE);
        Ui.show(chartCard, reportes);
        if (reportes) {
            kDentro = Ui.kpi(Material2MZ.PEOPLE, "Personas dentro ahora", "success");
            kPendientes = Ui.kpi(Material2AL.HOURGLASS_EMPTY, "Solicitudes pendientes", "warning");
            kVisitas = Ui.kpi(Material2AL.HISTORY, "Visitas (7 días)", "accent");
            kOlvidadas = Ui.kpi(Material2MZ.WARNING, "Salidas olvidadas (7 días)", "danger");
            kIncidentes = Ui.kpi(Material2MZ.REPORT_PROBLEM, "Incidentes (7 días)", "danger");
            kpiPane.getChildren().setAll(kDentro, kPendientes, kVisitas, kOlvidadas, kIncidentes);
            cargarResumen();
        } else {
            kpiPane.getChildren().setAll(Ui.banner(Material2AL.INFO,
                    "Use el menú lateral para acceder a sus módulos. La actividad del complejo aparece en tiempo real.", "accent"));
        }

        feedCount.setText("0 eventos");
        sub = EventBus.get().subscribe(e -> true, e -> Platform.runLater(() -> {
            agregarAlFeed(e);
            if (reportes && e.is(AuditActions.VISITAS)) {
                cargarResumen();
            }
        }));
    }

    private void cargarResumen() {
        LocalDateTime hasta = LocalDateTime.now().plusDays(1);
        Fx.async(() -> ctx.reporteService().resumen(hasta.minusDays(8), hasta), this::pintar, err -> { });
    }

    private void pintar(ResumenOperativo r) {
        Ui.setKpi(kDentro, r.dentroAhora());
        Ui.setKpi(kPendientes, r.pendientes());
        Ui.setKpi(kVisitas, r.totalVisitas());
        Ui.setKpi(kOlvidadas, r.salidasOlvidadas());
        Ui.setKpi(kIncidentes, r.incidentes());

        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        IntStream.rangeClosed(6, 21).forEach(hora ->
                serie.getData().add(new XYChart.Data<>(String.format("%02d:00", hora), r.porHora().getOrDefault(hora, 0L))));
        horaChart.getData().setAll(serie);
    }

    private void agregarAlFeed(DomainEvent e) {
        Ui.show(feedEmpty, false);
        eventos++;
        feedCount.setText(eventos + (eventos == 1 ? " evento" : " eventos"));
        Label titulo = new Label(describir(e));
        titulo.setWrapText(true);
        Label hora = new Label(e.fecha() == null ? "" : e.fecha().format(Fx.HORA));
        hora.getStyleClass().add("muted");
        HBox item = new HBox(10, new FontIcon(ICONOS.getOrDefault(e.accion(), Material2AL.INFO)), new VBox(2, titulo, hora));
        item.getStyleClass().add("feed-item");
        feedBox.getChildren().add(0, item);
        if (feedBox.getChildren().size() > MAX_FEED) {
            feedBox.getChildren().remove(MAX_FEED, feedBox.getChildren().size());
        }
        FadeTransition f = new FadeTransition(Duration.millis(400), item);
        f.setFromValue(0);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(400), item);
        t.setFromX(-20);
        t.setToX(0);
        f.play();
        t.play();
    }

    static String describir(DomainEvent e) {
        String persona = e.detalle("persona").or(() -> e.detalle("documento").map(d -> "Doc. " + d)).orElse("");
        return switch (e.accion()) {
            case AuditActions.CHECK_IN -> "Ingreso registrado " + persona;
            case AuditActions.CHECK_OUT -> "Salida registrada " + persona;
            case AuditActions.SOLICITUD_INGRESO -> "Nueva solicitud de ingreso: " + persona;
            case AuditActions.APROBACION_VISITA -> "Ingreso aprobado: " + persona;
            case AuditActions.RECHAZO_VISITA -> "Ingreso rechazado: " + persona;
            case AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA -> "Salida olvidada cerrada por el sistema " + persona;
            case AuditActions.INGRESO_DENEGADO -> "Ingreso DENEGADO (persona con prohibición) " + persona;
            case AuditActions.PRE_REGISTRO_VISITA -> "Invitado pre-registrado " + persona;
            case AuditActions.REGISTRO_INCIDENTE -> "Incidente de seguridad registrado";
            case AuditActions.LOGIN_EXITOSO -> "Inicio de sesión: " + e.detalle("email").orElse("");
            case AuditActions.LOGIN_FALLIDO -> "Intento de inicio de sesión fallido: " + e.detalle("email").orElse("");
            case AuditActions.LOGOUT -> "Cierre de sesión";
            case AuditActions.CAMBIO_ESTADO_ACCESO -> "Cambio de restricción de acceso de una persona";
            default -> e.accion().replace('_', ' ').toLowerCase();
        };
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
