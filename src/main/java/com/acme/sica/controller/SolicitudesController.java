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
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.controlsfx.control.Notifications;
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
    @FXML private TableView<Visita> programadasTable;
    @FXML private TableColumn<Visita, String> colPersona;
    @FXML private TableColumn<Visita, String> colDocumento;
    @FXML private TableColumn<Visita, String> colFecha;
    @FXML private TableColumn<Visita, String> colMotivo;
    @FXML private TableColumn<Visita, String> colCodigo;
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

        Fx.col(colPersona, Visita::personaNombre);
        Fx.col(colDocumento, Visita::personaDocumento);
        Fx.col(colFecha, v -> v.fechaProgramada());
        Fx.col(colMotivo, Visita::motivo);
        Fx.col(colCodigo, Visita::codigoPase);
        programadasTable.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.CALENDAR, "Sin visitas programadas", "Pre-registre un invitado con el formulario de la derecha."));
        programadasTable.getSelectionModel().selectedItemProperty().addListener((o, a, v) -> {
            if (v != null) {
                mostrarPase(v);
            }
        });

        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::refrescar));
        refrescar();
    }

    private void refrescar() {
        Fx.async(() -> ctx.accesoService().pendientes(), lista -> {
            pendientesList.getItems().setAll(lista);
            pendientesBadge.setText(lista.size() + (lista.size() == 1 ? " pendiente" : " pendientes"));
            Ui.show(pendientesBadge, !lista.isEmpty());
        });
        Fx.async(() -> ctx.accesoService().programadas(), programadasTable.getItems()::setAll);
    }

    private void resolver(Visita v, boolean aprobar) {
        String observacion = null;
        if (!aprobar) {
            TextInputDialog d = new TextInputDialog();
            d.setTitle("SICA");
            d.setHeaderText("Rechazar ingreso de " + v.personaNombre());
            d.setContentText("Motivo (opcional):");
            var r = d.showAndWait();
            if (r.isEmpty()) {
                return;
            }
            observacion = r.get();
        }
        String obs = observacion;
        Fx.async(() -> ctx.accesoService().resolverSolicitud(v.id(), aprobar, obs), ok -> {
            Notifications.create().title(aprobar ? "Ingreso aprobado" : "Ingreso rechazado")
                    .text(ok.personaNombre() + (aprobar ? " puede ingresar; portería ya fue notificada." : " no ingresará."))
                    .owner(pendientesList.getScene().getWindow()).showConfirm();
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
            Notifications.create().title("Invitado pre-registrado")
                    .text(v.personaNombre() + " · pase " + v.codigoPase()).owner(qrCard.getScene().getWindow()).showConfirm();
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

    @Override
    public void dispose() {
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
            VBox textos = new VBox(3, nombre, info, detalle);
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
