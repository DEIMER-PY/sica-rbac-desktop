package com.acme.sica.controller;

import com.acme.sica.config.AppConfig;
import com.acme.sica.config.AppContext;
import com.acme.sica.events.ActividadPublica;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.gateway.GatewayApp;
import com.acme.sica.model.Permiso;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Fx;
import com.acme.sica.view.QrCodes;
import com.acme.sica.view.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Pantalla de proyección para la demo en clase: QR del portal móvil y actividad en vivo de TODO el complejo
 * (llega por el bus de eventos alimentado por la bitácora, sin importar desde qué equipo o celular se originó).
 */
public class ProyeccionController implements Disposable {

    private static final int MAX_FEED = 8;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Map<String, String> VARIANTE = Map.of(
            AuditActions.SOLICITUD_INGRESO, "warning",
            AuditActions.APROBACION_VISITA, "success",
            AuditActions.CHECK_IN, "success",
            AuditActions.RECHAZO_VISITA, "danger",
            AuditActions.INGRESO_DENEGADO, "danger");
    private static final Map<String, Ikon> ICONO = Map.of(
            AuditActions.SOLICITUD_INGRESO, Material2AL.HOURGLASS_EMPTY,
            AuditActions.APROBACION_VISITA, Material2AL.CHECK_CIRCLE,
            AuditActions.RECHAZO_VISITA, Material2AL.CANCEL,
            AuditActions.CHECK_IN, Material2AL.LOGIN,
            AuditActions.CHECK_OUT, Material2AL.EXIT_TO_APP,
            AuditActions.INGRESO_DENEGADO, Material2AL.BLOCK);

    private final AppContext ctx;
    private EventBus.Subscription sub;
    private VBox kSolicitudes;
    private VBox kAprobadas;
    private VBox kRechazadas;
    private VBox kDentro;
    private int solicitudes;
    private int aprobadas;
    private int rechazadas;

    @FXML private ImageView qrImage;
    @FXML private Label urlLabel;
    @FXML private Label portalEstado;
    @FXML private javafx.scene.layout.Pane kpiPane;
    @FXML private VBox feedBox;
    @FXML private com.acme.sica.view.plano.PlanoComplejo plano;
    private PlanoEnVivo planoEnVivo;
    @FXML private javafx.scene.layout.StackPane feedVacio;

    public ProyeccionController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        javafx.scene.layout.VBox espera = Ui.vacio(org.kordamp.ikonli.feather.Feather.RADIO,
                "Esperando la primera solicitud", "Su solicitud aparecerá aquí al instante.");
        espera.getStyleClass().add("compacto");
        feedVacio.getChildren().setAll(espera);
        String url = GatewayApp.urlPublica(AppConfig.get());
        qrImage.setImage(QrCodes.generar(url, 600));
        urlLabel.setText(url);
        verificarPortal(url);

        kSolicitudes = Ui.kpi(org.kordamp.ikonli.feather.Feather.INBOX, "Solicitudes", "desde que se abrió", "warning");
        kAprobadas = Ui.kpi(org.kordamp.ikonli.feather.Feather.CHECK_CIRCLE, "Aprobadas", "desde que se abrió", "success");
        kRechazadas = Ui.kpi(org.kordamp.ikonli.feather.Feather.X_CIRCLE, "Rechazadas", "desde que se abrió", "danger");
        kDentro = Ui.kpi(org.kordamp.ikonli.feather.Feather.USERS, "Dentro", "en el complejo", "accent");
        kpiPane.getChildren().setAll(kSolicitudes, kAprobadas, kRechazadas, kDentro);
        actualizarContadores();
        cargarDentro();
        plano.anonimo();
        planoEnVivo = new PlanoEnVivo(ctx, plano);
        planoEnVivo.cargar();

        sub = EventBus.get().subscribe(e -> ActividadPublica.PUBLICABLES.contains(e.accion()),
                e -> Platform.runLater(() -> alEvento(e)));
    }

    /** El portal es opcional: la pantalla indica si está en línea sin bloquear la UI. */
    private void verificarPortal(String url) {
        Fx.async(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) URI.create(url + "/api/salud").toURL().openConnection();
                c.setConnectTimeout(1500);
                c.setReadTimeout(1500);
                return c.getResponseCode() == 200;
            } catch (Exception e) {
                return false;
            }
        }, ok -> {
            portalEstado.setText(ok ? "● Portal móvil en línea" : "● Portal móvil apagado: ejecute scripts/portal-movil");
            portalEstado.getStyleClass().setAll("label", ok ? "success" : "danger");
        });
    }

    private void alEvento(DomainEvent e) {
        switch (e.accion()) {
            case AuditActions.SOLICITUD_INGRESO -> solicitudes++;
            case AuditActions.APROBACION_VISITA -> aprobadas++;
            case AuditActions.RECHAZO_VISITA -> rechazadas++;
            default -> { }
        }
        actualizarContadores();
        if (e.is(AuditActions.CHECK_IN, AuditActions.CHECK_OUT)) {
            cargarDentro();
        }
        ActividadPublica.describir(e).ifPresent(texto -> agregar(e.accion(), texto, e.fecha() == null
                ? LocalTime.now() : e.fecha().toLocalTime()));
    }

    private void actualizarContadores() {
        Ui.setKpi(kSolicitudes, solicitudes);
        Ui.setKpi(kAprobadas, aprobadas);
        Ui.setKpi(kRechazadas, rechazadas);
    }

    private void cargarDentro() {
        if (ctx.session().puede(Permiso.MODO_EVACUACION)) {
            Fx.async(() -> ctx.accesoService().personasDentro().size(), n -> Ui.setKpi(kDentro, n), err -> { });
        } else {
            Ui.setKpi(kDentro, "—");
        }
    }

    private void agregar(String accion, String texto, LocalTime hora) {
        Ui.show(feedVacio, false);
        Label t = new Label(texto);
        t.getStyleClass().add("proyeccion-texto");
        t.setWrapText(true);
        Label h = new Label(hora.format(HORA));
        h.getStyleClass().add("muted");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        FontIcon icono = new FontIcon(ICONO.getOrDefault(accion, Material2AL.INFO));
        icono.setIconSize(28);
        HBox fila = new HBox(14, icono, t, sp, h);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().addAll("proyeccion-item", VARIANTE.getOrDefault(accion, "accent"));
        fila.setAccessibleText(texto + " a las " + hora.format(HORA));
        feedBox.getChildren().add(0, fila);
        if (feedBox.getChildren().size() > MAX_FEED) {
            feedBox.getChildren().remove(MAX_FEED, feedBox.getChildren().size());
        }
        FadeTransition f = new FadeTransition(Duration.millis(450), fila);
        f.setFromValue(0);
        f.setToValue(1);
        TranslateTransition tr = new TranslateTransition(Duration.millis(450), fila);
        tr.setFromX(-40);
        tr.setToX(0);
        new ParallelTransition(f, tr).play();
    }

    @FXML
    private void onPantallaCompleta() {
        Stage s = (Stage) qrImage.getScene().getWindow();
        s.setFullScreen(!s.isFullScreen());
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
        if (planoEnVivo != null) {
            planoEnVivo.dispose();
        }
    }
}
