package com.acme.sica.controller;

import com.acme.sica.acceso.PreRegistro;
import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Dialogos;
import com.acme.sica.view.Fx;
import com.acme.sica.view.QrCodes;
import com.acme.sica.view.Ui;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pantalla del Funcionario de Empresa: aprobación en tiempo real y pre-registro con pase QR. */
public class SolicitudesController implements Disposable {

    private final AppContext ctx;
    private EventBus.Subscription sub;
    private final Set<Integer> vistas = new HashSet<>();
    private Visita paseActual;

    @FXML private ListView<Visita> pendientesList;
    @FXML private Label pendientesBadge;
    @FXML private VBox agenda;
    @FXML private Label agendaBadge;
    @FXML private HBox fechaAtajos;
    @FXML private javafx.scene.layout.FlowPane horaAtajos;
    /** Refresca cada 30 s el tiempo de espera de las solicitudes (cambia de color al pasar 5 y 15 min). */
    private final javafx.animation.Timeline reloj = new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(Duration.seconds(30), e -> pendientesList.refresh()));
    @FXML private VBox preRegistroCard;
    @FXML private TextField nombreField;
    @FXML private TextField documentoField;
    @FXML private VBox empresaBox;
    @FXML private ComboBox<Empresa> empresaCombo;
    @FXML private DatePicker fechaPicker;
    @FXML private TextField horaField;
    @FXML private TextField motivoField;
    @FXML private TextField placaField;
    @FXML private TextField fotoField;
    @FXML private VBox qrCard;
    @FXML private ImageView qrImage;
    @FXML private Label qrCodigo;
    @FXML private Label qrInfo;

    public SolicitudesController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        Usuario u = ctx.session().usuario().orElseThrow();
        Ui.show(empresaBox, u.empresaId() == null);
        Ui.show(preRegistroCard, ctx.session().puede(Permiso.PRE_REGISTRAR_VISITA));
        if (u.empresaId() == null) {
            Fx.async(() -> ctx.empresaService().listar(), empresaCombo.getItems()::setAll);
        }
        fechaPicker.setValue(LocalDate.now());
        horaField.setText(LocalTime.now().plusHours(1).withMinute(0).format(Fx.HORA));

        pendientesList.setCellFactory(lv -> new PendienteCell());
        pendientesList.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.INBOX, "Bandeja al día", "No hay solicitudes pendientes. Le avisaremos en cuanto llegue una."));

        crearAtajos();
        reloj.setCycleCount(javafx.animation.Animation.INDEFINITE);
        reloj.play();

        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::refrescar));
        refrescar();
    }

    private void refrescar() {
        Fx.async(() -> ctx.accesoService().pendientes(), lista -> {
            pendientesList.getItems().setAll(lista);
            pendientesBadge.setText(lista.size() + (lista.size() == 1 ? " pendiente" : " pendientes"));
            Ui.show(pendientesBadge, !lista.isEmpty());
        });
        Fx.async(() -> ctx.accesoService().programadas(), this::pintarAgenda);
    }

    private void resolver(Visita v, boolean aprobar) {
        String observacion = null;
        if (!aprobar) {
            var r = Dialogos.pedirTexto("Rechazar el ingreso de " + v.personaNombre(),
                    "Portería verá el rechazo al instante y no permitirá el ingreso.",
                    "Motivo (opcional, lo verá portería)", false, "Rechazar ingreso", true);
            if (r.isEmpty()) {
                return;
            }
            observacion = r.get();
        }
        String obs = observacion;
        Fx.async(() -> ctx.accesoService().resolverSolicitud(v.id(), aprobar, obs), ok -> {
            if (aprobar) {
                Avisos.exito("Ingreso aprobado", ok.personaNombre() + " puede ingresar; portería ya fue notificada.");
            } else {
                Avisos.info("Ingreso rechazado", ok.personaNombre() + " no ingresará. Portería ya fue notificada.");
            }
            refrescar();
        });
    }

    @FXML
    private void onPreRegistrar() {
        Fx.async(() -> {
            LocalTime hora;
            try {
                hora = LocalTime.parse(horaField.getText().trim(), Fx.HORA);
            } catch (DateTimeParseException | NullPointerException e) {
                throw new BusinessException("La hora debe tener el formato HH:mm (por ejemplo 14:30).");
            }
            if (fechaPicker.getValue() == null) {
                throw new BusinessException("Seleccione la fecha de la visita.");
            }
            Empresa e = empresaCombo.getValue();
            return ctx.accesoService().preRegistrar(new PreRegistro(nombreField.getText(), documentoField.getText(),
                    fotoField.getText(), e == null ? null : e.id(), fechaPicker.getValue().atTime(hora),
                    motivoField.getText(), placaField.getText()));
        }, v -> {
            List.of(nombreField, documentoField, motivoField, placaField, fotoField).forEach(TextField::clear);
            Avisos.exito("Invitado pre-registrado", v.personaNombre() + " · pase " + v.codigoPase()
                    + ". Portería ya lo ve en «Esperados de hoy».");
            mostrarPase(v);
            refrescar();
        });
    }

    private void mostrarPase(Visita v) {
        paseActual = v;
        String contenido = "SICA|" + v.codigoPase() + "|" + v.personaDocumento();
        qrImage.setImage(QrCodes.generar(contenido, 400));
        qrCodigo.setText(v.codigoPase());
        qrInfo.setText(v.personaNombre() + " · " + Fx.fecha(v.fechaProgramada())
                + "\nPresente este código o su documento en portería.");
        Ui.show(qrCard, true);
        ScaleTransition st = new ScaleTransition(Duration.millis(220), qrCard);
        st.setFromX(0.92);
        st.setFromY(0.92);
        st.setToX(1);
        st.setToY(1);
        st.play();
    }

    @FXML
    private void onGuardarQr() {
        if (paseActual == null) {
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setInitialFileName("pase-" + paseActual.codigoPase() + ".png");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagen PNG", "*.png"));
        File f = fc.showSaveDialog(qrCard.getScene().getWindow());
        if (f != null) {
            try {
                WritableImage img = qrCard.snapshot(null, null);
                ImageIO.write(SwingFXUtils.fromFXImage(img, null), "png", f);
            } catch (IOException e) {
                Fx.error(new BusinessException("No se pudo guardar la imagen: " + e.getMessage()));
            }
        }
    }

    /** Atajos de fecha (Hoy, Mañana) y de hora para pre-registrar en dos clics. */
    private void crearAtajos() {
        java.util.function.BiConsumer<String, LocalDate> dia = (t, d) -> {
            Button b = new Button(t);
            b.getStyleClass().addAll("small", "ficha-filtro");
            b.setOnAction(e -> fechaPicker.setValue(d));
            fechaAtajos.getChildren().add(b);
        };
        dia.accept("Hoy", LocalDate.now());
        dia.accept("Mañana", LocalDate.now().plusDays(1));
        LocalTime proxima = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0);
        java.util.LinkedHashSet<LocalTime> horas = new java.util.LinkedHashSet<>();
        horas.add(proxima);
        java.util.stream.Stream.of(8, 10, 14, 16).map(h -> LocalTime.of(h, 0)).forEach(horas::add);
        horas.forEach(h -> {
            Button b = new Button(h.format(Fx.HORA), new FontIcon(org.kordamp.ikonli.feather.Feather.CLOCK));
            b.getStyleClass().addAll("small", "ficha-filtro");
            b.setOnAction(e -> horaField.setText(h.format(Fx.HORA)));
            horaAtajos.getChildren().add(b);
        });
    }

    /** Agenda: invitados aprobados agrupados por día, con la hora en un bloque y el código de pase. */
    private void pintarAgenda(List<Visita> visitas) {
        agendaBadge.setText(visitas.size() + (visitas.size() == 1 ? " invitado" : " invitados"));
        Ui.show(agendaBadge, !visitas.isEmpty());
        if (visitas.isEmpty()) {
            agenda.getChildren().setAll(Ui.vacio(org.kordamp.ikonli.feather.Feather.CALENDAR, "Sin visitas programadas",
                    "Pre-registre un invitado con el formulario de la derecha."));
            return;
        }
        agenda.getChildren().clear();
        LocalDate dia = null;
        for (Visita v : visitas.stream().sorted(java.util.Comparator.comparing(Visita::fechaProgramada,
                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))).toList()) {
            LocalDate d = v.fechaProgramada() == null ? null : v.fechaProgramada().toLocalDate();
            if (d != null && !d.equals(dia)) {
                dia = d;
                String t = d.equals(LocalDate.now()) ? "Hoy" : d.equals(LocalDate.now().plusDays(1)) ? "Mañana"
                        : d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", java.util.Locale.forLanguageTag("es-CO")));
                Label l = new Label(Character.toUpperCase(t.charAt(0)) + t.substring(1));
                l.getStyleClass().add("agenda-dia");
                if (d.isBefore(LocalDate.now())) {
                    l.setText(l.getText() + " (no llegaron)");
                }
                agenda.getChildren().add(l);
            }
            agenda.getChildren().add(citaAgenda(v));
        }
    }

    private javafx.scene.Node citaAgenda(Visita v) {
        Label hora = new Label(v.fechaProgramada() == null ? "--:--" : v.fechaProgramada().format(Fx.HORA));
        hora.getStyleClass().add("agenda-hora");
        Label nombre = new Label(v.personaNombre());
        nombre.getStyleClass().add("fila-nombre");
        Label sub = new Label((v.motivo() == null ? "Sin motivo" : v.motivo())
                + (v.empresaDestinoNombre() == null ? "" : " · " + v.empresaDestinoNombre()));
        sub.getStyleClass().add("fila-sub");
        VBox textos = new VBox(1, nombre, sub);
        textos.setMinWidth(0);
        HBox.setHgrow(textos, Priority.ALWAYS);
        Label codigo = new Label(v.codigoPase(), new FontIcon(org.kordamp.ikonli.feather.Feather.MAXIMIZE));
        codigo.getStyleClass().addAll("badge", "neutral", "agenda-codigo");
        HBox fila = new HBox(12, hora, Ui.avatar(v.personaFoto(), v.personaNombre(), 34), textos, codigo);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().add("agenda-cita");
        fila.setFocusTraversable(true);
        fila.setAccessibleText(v.personaNombre() + " a las " + hora.getText() + ", pase " + v.codigoPase() + ". Pulse para ver el pase.");
        fila.setOnMouseClicked(e -> mostrarPase(v));
        fila.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER, SPACE -> mostrarPase(v);
                default -> { }
            }
        });
        return fila;
    }

    /** «Espera 12 min» en verde, ámbar (más de 5 min) o rojo (más de 15). */
    private static Label espera(Visita v) {
        if (v.creadoEn() == null) {
            return null;
        }
        long min = Math.max(0, java.time.Duration.between(v.creadoEn(), java.time.LocalDateTime.now()).toMinutes());
        String t = min < 1 ? "Llegó ahora" : min < 60 ? "Espera " + min + " min" : "Espera " + (min / 60) + " h " + (min % 60) + " min";
        Label l = new Label(t, new FontIcon(org.kordamp.ikonli.feather.Feather.CLOCK));
        l.getStyleClass().addAll("badge", min < 5 ? "success" : min < 15 ? "warning" : "danger");
        return l;
    }

    @Override
    public void dispose() {
        reloj.stop();
        if (sub != null) {
            sub.close();
        }
    }

    private final class PendienteCell extends ListCell<Visita> {
        PendienteCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Visita v, boolean empty) {
            super.updateItem(v, empty);
            if (empty || v == null) {
                setGraphic(null);
                return;
            }
            Label nombre = new Label(v.personaNombre());
            nombre.getStyleClass().add("title-4");
            String tipo = v.estado() == EstadoVisita.PENDIENTE_OLVIDO ? "Trabajador sin carnet" : "Invitado no anunciado";
            Label info = new Label("Doc. " + v.personaDocumento() + " · " + tipo
                    + (v.creadoEn() != null ? " · " + v.creadoEn().format(Fx.HORA) : ""));
            info.getStyleClass().add("muted");
            Label detalle = new Label((v.motivo() == null ? "Sin motivo indicado" : v.motivo())
                    + (v.vehiculoPlaca() != null ? " · Placa " + v.vehiculoPlaca() : ""));
            Label esp = espera(v);
            VBox textos = esp == null ? new VBox(3, nombre, info, detalle) : new VBox(3, new HBox(10, nombre, esp), info, detalle);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);

            Button aprobar = new Button("Aprobar", new FontIcon(Material2AL.CHECK_CIRCLE));
            aprobar.getStyleClass().add("success");
            aprobar.setAccessibleText("Aprobar ingreso de " + v.personaNombre());
            aprobar.setOnAction(e -> resolver(v, true));
            Button rechazar = new Button("Rechazar", new FontIcon(Material2AL.CANCEL));
            rechazar.getStyleClass().addAll("danger", "button-outlined");
            rechazar.setAccessibleText("Rechazar ingreso de " + v.personaNombre());
            rechazar.setOnAction(e -> resolver(v, false));

            HBox fila = new HBox(14, Ui.avatar(v.personaFoto(), v.personaNombre(), 56), textos, new VBox(8, aprobar, rechazar));
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("request-card");
            setGraphic(fila);

            if (vistas.add(v.id())) {   // animación de llegada para solicitudes nuevas
                ScaleTransition st = new ScaleTransition(Duration.millis(350), fila);
                st.setFromX(0.9);
                st.setFromY(0.9);
                st.setToX(1);
                st.setToY(1);
                st.play();
            }
        }
    }
}
