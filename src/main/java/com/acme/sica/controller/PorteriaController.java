package com.acme.sica.controller;

import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Pantalla del Guarda de Seguridad: búsqueda, check-in/check-out y seguimiento en tiempo real. */
public class PorteriaController implements Disposable {

    private static final Set<EstadoVisita> EN_CURSO = EnumSet.of(EstadoVisita.PENDIENTE, EstadoVisita.PENDIENTE_OLVIDO,
            EstadoVisita.APROBADO, EstadoVisita.RECHAZADO);

    private final AppContext ctx;
    private EventBus.Subscription sub;
    private FichaAcceso fichaActual;
    private final ObservableList<Visita> dentro = FXCollections.observableArrayList();

    @FXML private TextField documentoField;
    @FXML private VBox fichaCard;
    @FXML private VBox guiaCasos;
    @FXML private HBox personaBox;
    @FXML private VBox bannerBox;
    @FXML private ComboBox<Empresa> empresaCombo;
    @FXML private TextField placaField;
    @FXML private TextField motivoField;
    @FXML private CheckBox sinCarnetCheck;
    @FXML private Button ingresoBtn;
    @FXML private Button salidaBtn;
    @FXML private VBox nuevoCard;
    @FXML private TextField nuevoNombre;
    @FXML private TextField nuevoDocumento;
    @FXML private ComboBox<Empresa> nuevoEmpresa;
    @FXML private TextField nuevoFoto;
    @FXML private TextField nuevoMotivo;
    @FXML private TextField nuevoPlaca;
    @FXML private ListView<Visita> solicitudesList;
    @FXML private ListView<Visita> dentroList;
    @FXML private Label dentroTitle;
    @FXML private TextField dentroFiltro;

    public PorteriaController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        guiaCasos.visibleProperty().bind(fichaCard.visibleProperty().or(nuevoCard.visibleProperty()).not());
        guiaCasos.managedProperty().bind(guiaCasos.visibleProperty());
        Fx.async(() -> ctx.empresaService().listar(), empresas -> {
            empresaCombo.getItems().setAll(empresas);
            nuevoEmpresa.getItems().setAll(empresas);
        });
        sinCarnetCheck.selectedProperty().addListener((o, a, b) -> {
            if (fichaActual != null) {
                actualizarBotonIngreso();
            }
        });

        solicitudesList.setCellFactory(lv -> new SolicitudCell());
        solicitudesList.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.INBOX, "Nadie esperado por ahora", "Los invitados pre-registrados y las solicitudes aprobadas aparecerán aquí."));

        FilteredList<Visita> filtrada = new FilteredList<>(dentro, v -> true);
        dentroFiltro.textProperty().addListener((o, a, txt) -> filtrada.setPredicate(v -> txt == null || txt.isBlank()
                || (v.personaNombre() + " " + v.empresaDestinoNombre() + " " + v.personaDocumento())
                .toLowerCase().contains(txt.toLowerCase())));
        dentroList.setItems(filtrada);
        dentroList.setCellFactory(lv -> new DentroCell());
        dentroList.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.USERS, "Nadie dentro", "Cada ingreso registrado en portería aparecerá en esta lista."));

        // Observer: cualquier cambio de visitas (de este u otro equipo) refresca la pantalla
        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS) || e.is(AuditActions.CAMBIO_ESTADO_ACCESO),
                e -> Platform.runLater(this::refrescarTodo));
        refrescarListas();
        Platform.runLater(documentoField::requestFocus);
    }

    private void refrescarTodo() {
        refrescarListas();
        if (fichaActual != null) {
            buscar(fichaActual.persona().documento(), false);
        }
    }

    private void refrescarListas() {
        LocalDateTime inicio = LocalDate.now().atStartOfDay();
        Fx.async(() -> ctx.accesoService().visitas(inicio, inicio.plusDays(1)).stream()
                        .filter(v -> EN_CURSO.contains(v.estado()))
                        .sorted(Comparator.comparing((Visita v) -> prioridad(v.estado())).thenComparing(Visita::id))
                        .toList(),
                lista -> solicitudesList.getItems().setAll(lista), err -> { });
        if (ctx.session().puede(Permiso.MODO_EVACUACION)) {
            Fx.async(() -> ctx.accesoService().personasDentro(), lista -> {
                dentro.setAll(lista);
                dentroTitle.setText("Personas dentro (" + lista.size() + ")");
            }, err -> { });
        }
    }

    private static int prioridad(EstadoVisita e) {
        return switch (e) {
            case APROBADO -> 0;
            case PENDIENTE, PENDIENTE_OLVIDO -> 1;
            default -> 2;
        };
    }

    @FXML
    private void onBuscar() {
        String doc = documentoField.getText();
        if (doc == null || doc.isBlank()) {
            documentoField.requestFocus();
            return;
        }
        buscar(doc.trim(), true);
    }

    private void buscar(String documento, boolean limpiarFormulario) {
        Fx.async(() -> ctx.accesoService().consultarPorDocumento(documento), ficha -> {
            if (ficha.isPresent()) {
                Ui.show(nuevoCard, false);
                mostrarFicha(ficha.get(), limpiarFormulario);
            } else {
                fichaActual = null;
                Ui.show(fichaCard, false);
                Ui.show(nuevoCard, true);
                nuevoDocumento.setText(documento);
                nuevoNombre.requestFocus();
            }
        });
    }

    private void mostrarFicha(FichaAcceso f, boolean limpiar) {
        fichaActual = f;
        Persona p = f.persona();
        Label nombre = new Label(p.nombre());
        nombre.getStyleClass().add("person-name");
        HBox chips = new HBox(8, Ui.badge(p.tipo().toString(), "accent"),
                Ui.badge(p.empresaNombre() == null ? "Sin empresa" : p.empresaNombre(), "neutral"),
                Ui.badge(p.estadoAcceso().toString(), p.bloqueada() ? "danger" : "success"));
        Label doc = new Label("Documento " + p.documento());
        doc.getStyleClass().add("muted");
        VBox datos = new VBox(6, nombre, doc, chips);
        personaBox.getChildren().setAll(Ui.avatar(p.urlFoto(), p.nombre(), 96), datos);

        bannerBox.getChildren().clear();
        if (p.bloqueada()) {
            bannerBox.getChildren().add(Ui.banner(Material2AL.BLOCK,
                    "ACCESO DENEGADO: la persona tiene prohibición de ingreso. Notifique al supervisor.", "danger"));
        }
        f.visitaAbierta().ifPresent(v -> bannerBox.getChildren().add(Ui.banner(Material2MZ.WARNING,
                "Figura DENTRO desde " + Fx.fecha(v.fechaEntrada()) + ". Si está saliendo registre la salida; "
                        + "si está ingresando, la visita anterior se cerrará como 'salida olvidada'.", "warning")));
        f.visitaPendiente().ifPresent(v -> bannerBox.getChildren().add(Ui.banner(Material2AL.HOURGLASS_EMPTY,
                "Solicitud pendiente de aprobación por " + v.empresaDestinoNombre() + ". La pantalla se actualizará sola.", "accent")));
        f.visitaAprobadaHoy().ifPresent(v -> bannerBox.getChildren().add(Ui.banner(Material2AL.CHECK_CIRCLE,
                "ACCESO AUTORIZADO: visita a " + v.empresaDestinoNombre()
                        + (v.aprobadaPorNombre() != null ? " (aprobada por " + v.aprobadaPorNombre() + ")" : "")
                        + (v.motivo() != null ? " · " + v.motivo() : ""), "success")));
        if (!p.bloqueada() && f.visitaAprobadaHoy().isEmpty() && f.visitaPendiente().isEmpty()) {
            if (p.tipo() == TipoPersona.TRABAJADOR) {
                bannerBox.getChildren().add(Ui.banner(Material2MZ.PERSON,
                        "Trabajador activo de " + p.empresaNombre() + ". Si no presenta carnet, marque la casilla.", "success"));
            } else {
                bannerBox.getChildren().add(Ui.banner(Material2AL.HOW_TO_REG,
                        "Invitado sin pre-registro: se solicitará aprobación a la empresa que visita.", "accent"));
            }
        }

        boolean esInvitadoSinAprobacion = p.tipo() == TipoPersona.INVITADO && f.visitaAprobadaHoy().isEmpty();
        Ui.show(empresaCombo.getParent(), esInvitadoSinAprobacion);
        Ui.show(sinCarnetCheck, p.tipo() == TipoPersona.TRABAJADOR && f.visitaAprobadaHoy().isEmpty());
        Ui.show(salidaBtn, f.visitaAbierta().isPresent());
        if (limpiar) {
            sinCarnetCheck.setSelected(false);
            placaField.clear();
            motivoField.clear();
            empresaCombo.getSelectionModel().clearSelection();
            if (p.empresaId() != null) {
                empresaCombo.getItems().stream().filter(e -> e.id().equals(p.empresaId())).findFirst()
                        .ifPresent(empresaCombo.getSelectionModel()::select);
            }
        }
        actualizarBotonIngreso();
        Ui.show(fichaCard, true);
    }

    private void actualizarBotonIngreso() {
        FichaAcceso f = fichaActual;
        EscenarioIngreso esc = f.escenarioSugerido();
        if (esc == EscenarioIngreso.TRABAJADOR && sinCarnetCheck.isSelected()) {
            esc = EscenarioIngreso.CARNET_OLVIDADO;
        }
        ingresoBtn.setText(switch (esc) {
            case PRE_REGISTRADO -> "Realizar check-in";
            case TRABAJADOR -> "Registrar ingreso";
            case NO_ANUNCIADO -> "Solicitar aprobación";
            case CARNET_OLVIDADO -> "Solicitar aprobación (carnet olvidado)";
        });
        ingresoBtn.getStyleClass().removeAll("success", "accent");
        ingresoBtn.getStyleClass().add(esc == EscenarioIngreso.PRE_REGISTRADO || esc == EscenarioIngreso.TRABAJADOR
                ? "success" : "accent");
        ingresoBtn.setDisable(f.persona().bloqueada() || f.visitaPendiente().isPresent());
    }

    @FXML
    private void onIngreso() {
        FichaAcceso f = fichaActual;
        Empresa destino = empresaCombo.getValue();
        SolicitudIngreso s = new SolicitudIngreso(f.persona().id(), sinCarnetCheck.isSelected(),
                destino == null ? null : destino.id(), placaField.getText(), motivoField.getText());
        ingresoBtn.setDisable(true);
        Fx.async(() -> ctx.accesoService().registrarIngreso(s), this::mostrarResultado, err -> {
            ingresoBtn.setDisable(false);
            Fx.error(err);
            buscar(f.persona().documento(), false);
        });
    }

    private void mostrarResultado(ResultadoIngreso r) {
        String titulo = r.requiereAprobacion() ? "Solicitud enviada" : "Ingreso registrado";
        String texto = r.visita().personaNombre() + " · " + r.escenario()
                + (r.avisos().isEmpty() ? "" : "\n" + String.join("\n", r.avisos()));
        if (r.avisos().stream().anyMatch(a -> a.contains("salida"))) {
            Avisos.advertencia(titulo, texto);
        } else if (r.requiereAprobacion()) {
            Avisos.info(titulo, texto + "\nLe avisaremos aquí cuando la empresa responda.");
        } else {
            Avisos.exito(titulo, texto);
        }
        buscar(r.visita().personaDocumento(), true);
        refrescarListas();
    }

    @FXML
    private void onSalida() {
        Optional<Visita> abierta = fichaActual.visitaAbierta();
        abierta.ifPresent(this::registrarSalida);
    }

    private void registrarSalida(Visita v) {
        Fx.async(() -> ctx.accesoService().registrarSalida(v.id()), fuera -> {
            Avisos.exito("Salida registrada", fuera.personaNombre() + " salió a las " + fuera.fechaSalida().format(Fx.HORA) + ".");
            if (fichaActual != null && fichaActual.persona().id().equals(v.personaId())) {
                buscar(v.personaDocumento(), false);
            }
            refrescarListas();
        });
    }

    private void confirmarIngreso(Visita v) {
        Fx.async(() -> ctx.accesoService().confirmarIngreso(v.id()), ok -> {
            Avisos.exito("Ingreso registrado", ok.personaNombre() + " ingresó a " + ok.empresaDestinoNombre() + ".");
            refrescarTodo();
        });
    }

    @FXML
    private void onRegistrarNuevo() {
        Empresa destino = nuevoEmpresa.getValue();
        Persona nueva = Persona.builder()
                .nombre(nuevoNombre.getText())
                .documento(nuevoDocumento.getText())
                .tipo(TipoPersona.INVITADO)
                .empresa(destino == null ? null : destino.id(), null)
                .urlFoto(nuevoFoto.getText())
                .build();
        Fx.async(() -> {
            if (destino == null) {
                throw new com.acme.sica.exception.BusinessException("Seleccione la empresa que va a visitar.");
            }
            Persona creada = ctx.personaService().crear(nueva);
            return ctx.accesoService().registrarIngreso(new SolicitudIngreso(creada.id(), false, destino.id(),
                    nuevoPlaca.getText(), nuevoMotivo.getText()));
        }, r -> {
            List.of(nuevoNombre, nuevoFoto, nuevoMotivo, nuevoPlaca).forEach(TextField::clear);
            documentoField.setText(r.visita().personaDocumento());
            mostrarResultado(r);
        });
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }

    // ---------- Celdas personalizadas ----------

    private final class SolicitudCell extends ListCell<Visita> {
        SolicitudCell() {
            setPrefWidth(0);   // la celda se ajusta al ancho de la lista
        }

        @Override
        protected void updateItem(Visita v, boolean empty) {
            super.updateItem(v, empty);
            if (empty || v == null) {
                setGraphic(null);
                return;
            }
            Label nombre = new Label(v.personaNombre());
            nombre.getStyleClass().add("text-bold");
            String cuando = v.fechaProgramada() != null ? "Programada " + v.fechaProgramada().format(Fx.HORA)
                    : "Solicitada " + (v.creadoEn() != null ? v.creadoEn().format(Fx.HORA) : "");
            Label info = new Label((v.empresaDestinoNombre() == null ? "" : v.empresaDestinoNombre() + " · ") + cuando);
            info.getStyleClass().add("muted");
            Label insignia = Ui.badge(v.estado());
            insignia.setMinWidth(Region.USE_PREF_SIZE);
            HBox estadoFila = new HBox(8, insignia);   // el botón va aquí, no al lado del nombre
            estadoFila.setAlignment(Pos.CENTER_LEFT);
            VBox textos = new VBox(2, nombre, info, estadoFila);
            textos.setMinWidth(0);   // el texto cede espacio; los botones nunca se recortan
            HBox.setHgrow(textos, Priority.ALWAYS);
            HBox fila = new HBox(10, Ui.avatar(v.personaFoto(), v.personaNombre(), 40), textos);
            fila.setAlignment(Pos.CENTER_LEFT);
            if (v.estado() == EstadoVisita.APROBADO) {
                Button b = new Button("Permitir ingreso");
                b.getStyleClass().addAll("success", "small");
                b.setMinWidth(Region.USE_PREF_SIZE);
                b.setAccessibleText("Permitir ingreso de " + v.personaNombre());
                b.setOnAction(e -> confirmarIngreso(v));
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                estadoFila.getChildren().addAll(sp, b);
            }
            fila.getStyleClass().add("request-card");
            setGraphic(fila);
        }
    }

    private final class DentroCell extends ListCell<Visita> {
        DentroCell() {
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
            nombre.getStyleClass().add("text-bold");
            Label info = new Label(v.empresaDestinoNombre() + " · desde " + Fx.fecha(v.fechaEntrada()));
            info.getStyleClass().add("muted");
            Button salida = new Button("Registrar salida");
            salida.getStyleClass().addAll("button-outlined", "small");
            salida.setMinWidth(Region.USE_PREF_SIZE);
            salida.setAccessibleText("Registrar salida de " + v.personaNombre());
            salida.setDisable(!ctx.session().puede(Permiso.REGISTRAR_SALIDA));
            salida.setOnAction(e -> registrarSalida(v));
            VBox textos = new VBox(2, nombre, info);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);
            HBox fila = new HBox(10, Ui.avatar(v.personaFoto(), v.personaNombre(), 34), textos, salida);
            fila.setAlignment(Pos.CENTER_LEFT);
            setGraphic(fila);
        }
    }
}
