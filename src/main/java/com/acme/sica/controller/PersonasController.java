package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Dialogos;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.Objects;
import java.util.function.Predicate;

/** CRUD de personas (trabajadores e invitados) y gestión de la lista de prohibición de ingreso. */
public class PersonasController implements Disposable {

    private final AppContext ctx;
    private final ObservableList<Persona> datos = FXCollections.observableArrayList();
    private final ObservableList<Empresa> empresas = FXCollections.observableArrayList();
    private EventBus.Subscription sub;

    @FXML private TextField buscar;
    @FXML private ComboBox<TipoPersona> filtroTipo;
    @FXML private CheckBox soloBloqueadas;
    @FXML private Button nuevoBtn;
    @FXML private Button editarBtn;
    @FXML private Button bloquearBtn;
    @FXML private Button eliminarBtn;
    @FXML private TableView<Persona> tabla;
    @FXML private TableColumn<Persona, Persona> colFoto;
    @FXML private TableColumn<Persona, String> colNombre;
    @FXML private TableColumn<Persona, String> colDocumento;
    @FXML private TableColumn<Persona, String> colTipo;
    @FXML private TableColumn<Persona, String> colEmpresa;
    @FXML private TableColumn<Persona, Persona> colEstado;
    @FXML private Label resumen;

    public PersonasController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        new Filtros().texto(buscar).valor(filtroTipo, null).casilla(soloBloqueadas).colocarTras(soloBloqueadas);
        filtroTipo.getItems().setAll(TipoPersona.values());
        Fx.colObj(colFoto, p -> p);
        colFoto.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Persona p, boolean empty) {
                super.updateItem(p, empty);
                setGraphic(empty || p == null ? null : Ui.avatar(p.urlFoto(), p.nombre(), 32));
            }
        });
        Fx.col(colNombre, Persona::nombre);
        Fx.col(colDocumento, Persona::documento);
        Fx.col(colTipo, Persona::tipo);
        Fx.col(colEmpresa, p -> p.empresaNombre() == null ? "—" : p.empresaNombre());
        Fx.colObj(colEstado, p -> p);
        colEstado.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Persona p, boolean empty) {
                super.updateItem(p, empty);
                setGraphic(empty || p == null ? null
                        : Ui.badge(p.estadoAcceso().toString(), p.bloqueada() ? "danger" : "success"));
            }
        });

        // Filtro combinado con lambdas: texto + tipo + solo bloqueadas
        FilteredList<Persona> filtrada = new FilteredList<>(datos);
        Runnable aplicar = () -> filtrada.setPredicate(filtro());
        buscar.textProperty().addListener((o, a, b) -> aplicar.run());
        filtroTipo.valueProperty().addListener((o, a, b) -> aplicar.run());
        soloBloqueadas.selectedProperty().addListener((o, a, b) -> aplicar.run());
        SortedList<Persona> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.SEARCH, "Nadie coincide con la búsqueda", "Revise el nombre o documento, o quite el filtro de tipo."));
        tabla.setRowFactory(tv -> {
            var row = new javafx.scene.control.TableRow<Persona>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty() && !editarBtn.isDisabled()) {
                    onEditar();
                }
            });
            return row;
        });
        resumen.textProperty().bind(Bindings.createStringBinding(() -> filtrada.size() + " de " + datos.size()
                + " personas · " + datos.stream().filter(Persona::bloqueada).count() + " con prohibición", filtrada, datos));

        var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        nuevoBtn.setDisable(!ctx.session().puede(Permiso.CREAR_PERSONA));
        permiso(editarBtn, Permiso.EDITAR_PERSONA, sinSeleccion);
        permiso(bloquearBtn, Permiso.BLOQUEAR_PERSONA, sinSeleccion);
        permiso(eliminarBtn, Permiso.ELIMINAR_PERSONA, sinSeleccion);

        Fx.async(() -> ctx.empresaService().listar(), empresas::setAll, err -> { });
        sub = EventBus.get().subscribe(e -> Platform.runLater(this::cargar), AuditActions.CREACION_PERSONA,
                AuditActions.ACTUALIZACION_PERSONA, AuditActions.ELIMINACION_PERSONA, AuditActions.CAMBIO_ESTADO_ACCESO);
        cargar();
    }

    private void permiso(Button b, String permiso, javafx.beans.value.ObservableBooleanValue sinSeleccion) {
        if (ctx.session().puede(permiso)) {
            b.disableProperty().bind(sinSeleccion);
        } else {
            Ui.show(b, false);
        }
    }

    private Predicate<Persona> filtro() {
        String t = buscar.getText() == null ? "" : buscar.getText().trim().toLowerCase();
        TipoPersona tipo = filtroTipo.getValue();
        boolean bloqueadas = soloBloqueadas.isSelected();
        Predicate<Persona> texto = p -> t.isEmpty()
                || (p.nombre() + " " + p.documento() + " " + Objects.toString(p.empresaNombre(), "")).toLowerCase().contains(t);
        Predicate<Persona> porTipo = p -> tipo == null || p.tipo() == tipo;
        Predicate<Persona> porEstado = p -> !bloqueadas || p.bloqueada();
        return texto.and(porTipo).and(porEstado);
    }

    private void cargar() {
        Persona sel = tabla.getSelectionModel().getSelectedItem();
        Fx.async(() -> ctx.personaService().listar(), lista -> {
            datos.setAll(lista);
            if (sel != null) {
                datos.stream().filter(p -> p.id().equals(sel.id())).findFirst().ifPresent(tabla.getSelectionModel()::select);
            }
        });
    }

    @FXML
    private void onNuevo() {
        abrirFormulario(null);
    }

    @FXML
    private void onEditar() {
        abrirFormulario(tabla.getSelectionModel().getSelectedItem());
    }

    private void abrirFormulario(Persona actual) {
        TextField nombre = new TextField(actual == null ? "" : actual.nombre());
        TextField documento = new TextField(actual == null ? "" : actual.documento());
        ComboBox<TipoPersona> tipo = new ComboBox<>(FXCollections.observableArrayList(TipoPersona.values()));
        tipo.setValue(actual == null ? TipoPersona.INVITADO : actual.tipo());
        ComboBox<Empresa> empresa = new ComboBox<>(empresas);
        empresa.setPromptText("Ninguna (invitado externo)");
        if (actual != null && actual.empresaId() != null) {
            empresas.stream().filter(e -> e.id().equals(actual.empresaId())).findFirst().ifPresent(empresa::setValue);
        }
        TextField foto = new TextField(actual == null || actual.urlFoto() == null ? "" : actual.urlFoto());
        foto.setPromptText("https://…");

        boolean ok = Forms.create()
                .field("Nombre completo *", nombre)
                .field("Documento *", documento)
                .field("Tipo *", tipo)
                .field("Empresa", empresa)
                .field("URL de la foto", foto)
                .show(tabla.getScene().getWindow(), actual == null ? "Nueva persona" : "Editar persona", nombre);
        if (!ok) {
            return;
        }
        Empresa e = empresa.getValue();
        Persona.Builder b = (actual == null ? Persona.builder() : actual.toBuilder())
                .nombre(nombre.getText())
                .documento(documento.getText())
                .tipo(tipo.getValue())
                .empresa(e == null ? null : e.id(), e == null ? null : e.nombre())
                .urlFoto(foto.getText());
        Persona p = b.build();
        Fx.async(() -> actual == null ? ctx.personaService().crear(p) : ctx.personaService().actualizar(p), guardada -> {
            notificar(actual == null ? "Persona creada" : "Persona actualizada", guardada.nombre());
            cargar();
        });
    }

    @FXML
    private void onBloquear() {
        Persona p = tabla.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        boolean bloquear = !p.bloqueada();
        String motivo = null;
        if (bloquear) {
            var r = Dialogos.pedirTexto("Prohibir el ingreso de " + p.nombre(),
                    "Portería no podrá registrar su ingreso hasta que se levante la prohibición. El motivo queda en la bitácora.",
                    "Motivo de la prohibición", true, "Prohibir ingreso", true);
            if (r.isEmpty()) {
                return;
            }
            motivo = r.get();
        } else if (!Dialogos.confirmar("Levantar la prohibición de " + p.nombre(),
                "Podrá volver a ingresar al complejo desde portería.", "Permitir ingreso", false)) {
            return;
        }
        String m = motivo;
        Fx.async(() -> ctx.personaService().cambiarEstadoAcceso(p.id(), bloquear ? EstadoAcceso.PROHIBIDO : EstadoAcceso.ACTIVO, m),
                r -> {
                    notificar(bloquear ? "Ingreso prohibido" : "Prohibición levantada", r.nombre());
                    cargar();
                });
    }

    @FXML
    private void onEliminar() {
        Persona p = tabla.getSelectionModel().getSelectedItem();
        if (p == null || !Fx.confirmarPeligro("¿Eliminar a " + p.nombre() + "?",
                "Se borrará su ficha. Esta acción no se puede deshacer; si tiene visitas registradas, el sistema no lo permitirá.",
                "Eliminar persona")) {
            return;
        }
        Fx.asyncRun(() -> ctx.personaService().eliminar(p.id()), () -> {
            notificar("Persona eliminada", p.nombre());
            cargar();
        });
    }

    private void notificar(String titulo, String texto) {
        Avisos.exito(titulo, texto);
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
