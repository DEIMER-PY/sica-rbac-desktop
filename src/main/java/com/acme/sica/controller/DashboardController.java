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
import com.acme.sica.view.Navigator;
import com.acme.sica.view.View;
import com.acme.sica.view.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.control.Button;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.stream.IntStream;

public class DashboardController implements Disposable {

    private static final int MAX_FEED = 12;

    /** Traducción de acciones de la bitácora a texto e ícono legibles (Map + lambdas en lugar de if/else). */
    private final AppContext ctx;
    private final Navigator navigator;
    private EventBus.Subscription sub;
    private VBox kDentro;
    private VBox kPendientes;
    private VBox kVisitas;
    private VBox kOlvidadas;
    private VBox kIncidentes;
    private int eventos;

    @FXML private Label saludo;
    @FXML private Label subtitulo;
    @FXML private Label resumen;
    @FXML private Label chipVivo;
    @FXML private javafx.scene.layout.StackPane anilloSlot;
    private final com.acme.sica.view.Anillo anillo = new com.acme.sica.view.Anillo(56);
    @FXML private FlowPane accesosPane;
    @FXML private javafx.scene.layout.Pane kpiPane;
    @FXML private VBox planoCard;
    @FXML private com.acme.sica.view.TableroEdificios tablero;
    @FXML private Label planoResumen;
    private PlanoEnVivo planoEnVivo;
    @FXML private VBox kanbanCard;
    @FXML private javafx.scene.layout.StackPane kanbanSlot;
    @FXML private Label kanbanSub;
    private KanbanVisitas kanban;
    @FXML private VBox chartCard;
    @FXML private BarChart<String, Number> horaChart;
    @FXML private VBox feedBox;
    @FXML private Label feedEmpty;
    @FXML private Label feedCount;

    public DashboardController(AppContext ctx, Navigator navigator) {
        this.ctx = ctx;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        Usuario u = ctx.session().usuario().orElseThrow();
        int h = LocalTime.now().getHour();
        saludo.setText((h < 12 ? "Buenos días" : h < 19 ? "Buenas tardes" : "Buenas noches") + ", " + u.nombre().split(" ")[0]);
        String fecha = LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy",
                new java.util.Locale("es", "CO")));
        subtitulo.setText(Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1));
        resumen.setText("Desde aquí ve lo que pasa en el complejo en tiempo real. Use Ctrl+K para ir a cualquier módulo.");
        chipVivo.setGraphic(new FontIcon(Material2AL.FIBER_MANUAL_RECORD));
        marcarActualizado();
        anilloSlot.getChildren().setAll(anillo);
        anillo.setValor(-1, "aprobadas");
        Ui.show(anilloSlot, ctx.session().puede(Permiso.VER_VISITAS));
        crearAccesos();

        Fx.ejeEntero((javafx.scene.chart.NumberAxis) horaChart.getYAxis());

        boolean reportes = ctx.session().puede(Permiso.GENERAR_REPORTE);
        Ui.show(chartCard, reportes);
        if (reportes) {
            kDentro = Ui.kpi(org.kordamp.ikonli.feather.Feather.USERS, "Dentro ahora", "por edificio", "success");
            kPendientes = Ui.kpi(org.kordamp.ikonli.feather.Feather.INBOX, "Solicitudes", "esperan respuesta", "warning");
            kVisitas = Ui.kpi(org.kordamp.ikonli.feather.Feather.ACTIVITY, "Visitas", "últimos 7 días", "accent");
            kOlvidadas = Ui.kpi(org.kordamp.ikonli.feather.Feather.CLOCK, "Salidas olvidadas", "últimos 7 días", "danger");
            kIncidentes = Ui.kpi(org.kordamp.ikonli.feather.Feather.ALERT_TRIANGLE, "Incidentes", "últimos 7 días", "danger");
            kpiPane.getChildren().setAll(kDentro, kPendientes, kVisitas, kOlvidadas, kIncidentes);
            enlazar(kDentro, View.EVACUACION, "Ver quién está dentro");
            enlazar(kPendientes, ctx.session().puede(Permiso.APROBAR_VISITA) ? View.SOLICITUDES : View.PORTERIA,
                    "Ver las solicitudes");
            enlazar(kVisitas, View.VISITAS, "Abrir el historial de visitas");
            enlazar(kOlvidadas, View.VISITAS, "Abrir el historial de visitas");
            enlazar(kIncidentes, View.INCIDENTES, "Abrir incidentes");
            cargarResumen();
        } else {
            kpiPane.getChildren().setAll(Ui.banner(Material2AL.INFO,
                    "Use el menú lateral para acceder a sus módulos. La actividad del complejo aparece en tiempo real.", "accent"));
        }

        iniciarKanban();
        iniciarPlano();

        feedCount.setText("en vivo");
        sub = EventBus.get().subscribe(e -> true, e -> Platform.runLater(() -> {
            // la actividad muestra lo que pasa en el complejo, no sesiones ni cambios administrativos
            if (e.is(AuditActions.VISITAS) || AuditActions.REGISTRO_INCIDENTE.equals(e.accion())) {
                agregarAlFeed(e);
            }
            if (reportes && e.is(AuditActions.VISITAS)) {
                cargarResumen();
            }
        }));
    }

    /** Kanban del día: solo para roles que consultan visitas; mover tarjetas depende de los demás permisos. */
    private void iniciarKanban() {
        boolean disponible = KanbanVisitas.disponible(ctx);
        Ui.show(kanbanCard, disponible);
        if (!disponible) {
            return;
        }
        boolean mueve = ctx.session().puede(Permiso.APROBAR_VISITA) || ctx.session().puede(Permiso.REGISTRAR_VISITA)
                || ctx.session().puede(Permiso.REGISTRAR_SALIDA);
        if (!mueve) {
            kanbanSub.setText("Así avanzan las visitas del día, en tiempo real.");
        }
        kanban = new KanbanVisitas(ctx, () -> { });
        kanbanSlot.getChildren().setAll(kanban.vista());
        kanban.cargar();
    }

    /** Tablero por edificio: solo para roles que pueden ver quién está dentro (evacuación). */
    private void iniciarPlano() {
        boolean disponible = PlanoEnVivo.disponible(ctx);
        Ui.show(planoCard, disponible);
        if (!disponible) {
            return;
        }
        planoEnVivo = new PlanoEnVivo(ctx, null).alCambiar(est -> {
            tablero.actualizar(est);
            int n = est.totalDentro();
            long p = est.totalPendientes();
            planoResumen.setText((n == 1 ? "1 persona dentro" : n + " personas dentro")
                    + (p == 0 ? "" : ", " + p + (p == 1 ? " solicitud pendiente" : " solicitudes pendientes"))
                    + ". Pulse un edificio para ver quién está dentro.");
            pintarOcupacion(est);
        });
        planoEnVivo.cargar();
    }

    private void cargarResumen() {
        LocalDateTime hasta = LocalDateTime.now().plusDays(1);
        Fx.async(() -> ctx.reporteService().resumen(hasta.minusDays(8), hasta), this::pintar, err -> { });
        if (ctx.session().puede(Permiso.VER_INCIDENTES)) {
            Fx.async(() -> com.acme.sica.report.IndicadoresSemana.porDia(
                            ctx.incidenteService().listar().stream().map(com.acme.sica.model.Incidente::fecha).toList(), LocalDate.now()),
                    serie -> Ui.setSerie(kIncidentes, serie), err -> { });
        }
        if (ctx.session().puede(Permiso.VER_VISITAS)) {
            Fx.async(() -> ctx.accesoService().visitas(LocalDate.now().minusDays(13).atStartOfDay(), hasta), visitas -> {
                pintarSemana(com.acme.sica.report.IndicadoresSemana.de(visitas, LocalDate.now()));
                precargarActividad(visitas);
            }, err -> { });
        }
        marcarActualizado();
    }

    /** Accesos rápidos según lo que el rol puede hacer: el inicio es distinto para cada usuario. */
    private void crearAccesos() {
        record Acceso(View vista, String texto, String estilo) { }
        java.util.List<Acceso> accesos = java.util.List.of(
                new Acceso(View.PORTERIA, "Abrir portería", "accent"),
                new Acceso(View.SOLICITUDES, "Revisar solicitudes", "button-outlined"),
                new Acceso(View.EVACUACION, "Modo evacuación", "button-outlined"),
                new Acceso(View.BITACORA, "Ver bitácora", "button-outlined"));
        accesos.stream()
                .filter(a -> a.vista().permiso() == null || ctx.session().puede(a.vista().permiso()))
                .forEach(a -> {
                    Button b = new Button(a.texto(), new FontIcon(a.vista().icono()));
                    b.getStyleClass().add(a.estilo());
                    b.setOnAction(e -> navigator.go(a.vista()));
                    accesosPane.getChildren().add(b);
                });
    }

    /** El KPI lleva a su módulo, solo si el rol puede abrirlo. */
    private void enlazar(VBox kpi, View destino, String descripcion) {
        if (destino.permiso() == null || ctx.session().puede(destino.permiso())) {
            Ui.activable(kpi, descripcion, () -> navigator.go(destino));
        }
    }

    /** Resumen operativo en una frase, sin inventar datos: solo lo que entrega el servicio. */
    static String fraseResumen(ResumenOperativo r) {
        String dentro = r.dentroAhora() == 1 ? "Hay 1 persona dentro del complejo" : "Hay " + r.dentroAhora() + " personas dentro del complejo";
        String pend = r.pendientes() == 0 ? "ninguna solicitud espera respuesta"
                : r.pendientes() == 1 ? "1 solicitud espera respuesta" : r.pendientes() + " solicitudes esperan respuesta";
        String alerta = r.salidasOlvidadas() + r.incidentes() == 0
                ? "Sin salidas olvidadas ni incidentes en los últimos 7 días."
                : "En los últimos 7 días: " + r.salidasOlvidadas() + (r.salidasOlvidadas() == 1 ? " salida olvidada" : " salidas olvidadas")
                + " y " + r.incidentes() + (r.incidentes() == 1 ? " incidente." : " incidentes.");
        return dentro + " y " + pend + ". " + alerta;
    }

    private void marcarActualizado() {
        chipVivo.setText("Actualizado a las " + LocalTime.now().format(Fx.HORA));
    }

    /** Mini gráficos, tendencia y anillo: la semana en un vistazo. */
    private void pintarSemana(com.acme.sica.report.IndicadoresSemana s) {
        Ui.setSerie(kVisitas, s.visitasPorDia());
        Ui.setTendencia(kVisitas, s.variacionVisitas(), true);
        Ui.setSerie(kOlvidadas, s.olvidadasPorDia());
        Ui.setSerie(kPendientes, s.solicitudesPorDia());
        anillo.setValor(s.tasaAprobacion(), "aprobadas");
    }

    private void pintarOcupacion(com.acme.sica.view.plano.EstadoPlano est) {
        if (kDentro != null) {
            Ui.setSegmentos(kDentro, est.empresas().stream().map(e -> (long) est.dentro(e.id()).size()).toList(), com.acme.sica.view.Paleta.EDIFICIOS);
        }
    }

    private void pintar(ResumenOperativo r) {
        resumen.setText(fraseResumen(r));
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

    /** Movimiento de la actividad reciente: entrada o salida de una visita. */
    private record Movimiento(com.acme.sica.model.Visita visita, boolean entrada, LocalDateTime fecha) { }

    /** Al abrir, la actividad muestra los últimos movimientos reales; luego se suman los eventos en vivo. */
    private void precargarActividad(java.util.List<com.acme.sica.model.Visita> visitas) {
        if (eventos > 0) {
            return;
        }
        java.util.List<Movimiento> movimientos = visitas.stream()
                .<Movimiento>mapMulti((v, salida) -> {
                    if (v.fechaEntrada() != null) {
                        salida.accept(new Movimiento(v, true, v.fechaEntrada()));
                    }
                    if (v.fechaSalida() != null) {
                        salida.accept(new Movimiento(v, false, v.fechaSalida()));
                    }
                })
                .sorted(java.util.Comparator.comparing(Movimiento::fecha).reversed())
                .limit(7)
                .toList();
        feedBox.getChildren().setAll(movimientos.stream().map(m -> filaActividad(
                m.visita().personaFoto(), m.visita().personaNombre(),
                (m.entrada() ? "Entró a " : "Salió de ")
                        + java.util.Objects.requireNonNullElse(m.visita().empresaDestinoNombre(), "el complejo"),
                cuando(m.fecha()), m.entrada() ? "entrada" : "salida")).toList());
        Ui.show(feedEmpty, movimientos.isEmpty());
    }

    /** Hora si es de hoy; si no, el día y la hora. */
    private static String cuando(LocalDateTime f) {
        return f.toLocalDate().equals(LocalDate.now()) ? f.format(Fx.HORA)
                : f.format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm", java.util.Locale.forLanguageTag("es")));
    }

    /** Fila de actividad: avatar con punto de tipo, nombre, acción y hora alineada a la derecha. */
    private static HBox filaActividad(String foto, String nombre, String accion, String hora, String tipo) {
        javafx.scene.shape.Circle punto = new javafx.scene.shape.Circle(5);
        punto.getStyleClass().addAll("actividad-punto", tipo);
        javafx.scene.layout.StackPane avatar = new javafx.scene.layout.StackPane(Ui.avatar(foto, nombre, 38), punto);
        javafx.scene.layout.StackPane.setAlignment(punto, javafx.geometry.Pos.BOTTOM_RIGHT);
        Label quien = new Label(nombre);
        quien.getStyleClass().add("actividad-nombre");
        Label que = new Label(accion);
        que.getStyleClass().add("actividad-accion");
        VBox textos = new VBox(1, quien, que);
        HBox.setHgrow(textos, javafx.scene.layout.Priority.ALWAYS);
        textos.setMinWidth(0);
        Label h = new Label(hora);
        h.getStyleClass().add("actividad-hora");
        h.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox fila = new HBox(12, avatar, textos, h);
        fila.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        fila.getStyleClass().add("feed-item");
        fila.setAccessibleText(nombre + ", " + accion + ", " + hora);
        fila.setFocusTraversable(true);
        return fila;
    }

    private static String tipoEvento(String accion) {
        return switch (accion) {
            case AuditActions.CHECK_IN, AuditActions.APROBACION_VISITA -> "entrada";
            case AuditActions.CHECK_OUT -> "salida";
            case AuditActions.SOLICITUD_INGRESO, AuditActions.PRE_REGISTRO_VISITA -> "solicitud";
            case AuditActions.RECHAZO_VISITA, AuditActions.INGRESO_DENEGADO, AuditActions.REGISTRO_INCIDENTE,
                 AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA, AuditActions.LOGIN_FALLIDO -> "alerta";
            default -> "sistema";
        };
    }

    private void agregarAlFeed(DomainEvent e) {
        Ui.show(feedEmpty, false);
        eventos++;
        feedCount.setText(eventos + (eventos == 1 ? " evento nuevo" : " eventos nuevos"));
        String persona = e.detalle("persona").orElse(null);
        HBox item = filaActividad(null, persona != null ? persona : "SICA", describir(e),
                e.fecha() == null ? "" : e.fecha().format(Fx.HORA), tipoEvento(e.accion()));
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
        if (planoEnVivo != null) {
            planoEnVivo.dispose();
        }
        if (kanban != null) {
            kanban.dispose();
        }
    }
}
