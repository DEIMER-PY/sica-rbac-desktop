package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Permiso;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.controlsfx.control.Notifications;

/** CRUD de empresas del complejo. */
public class EmpresasController {

    private final AppContext ctx;
    private final ObservableList<Empresa> datos = FXCollections.observableArrayList();

    @FXML private TextField buscar;
    @FXML private Button nuevoBtn;
    @FXML private Button editarBtn;
    @FXML private Button eliminarBtn;
    @FXML private TableView<Empresa> tabla;
    @FXML private TableColumn<Empresa, String> colId;
    @FXML private TableColumn<Empresa, String> colNombre;
    @FXML private TableColumn<Empresa, String> colContacto;

    public EmpresasController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        Fx.col(colId, Empresa::id);
        Fx.col(colNombre, Empresa::nombre);
        Fx.col(colContacto, Empresa::contactoPrincipal);
        FilteredList<Empresa> filtrada = new FilteredList<>(datos);
        buscar.textProperty().addListener((o, a, t) -> filtrada.setPredicate(e -> t == null || t.isBlank()
                || (e.nombre() + " " + e.contactoPrincipal()).toLowerCase().contains(t.toLowerCase())));
        SortedList<Empresa> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.BRIEFCASE, "Aún no hay empresas", "Registre la primera empresa del complejo con «Nueva empresa»."));

        var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        Ui.show(nuevoBtn, ctx.session().puede(Permiso.CREAR_EMPRESA));
        Ui.show(editarBtn, ctx.session().puede(Permiso.EDITAR_EMPRESA));
        Ui.show(eliminarBtn, ctx.session().puede(Permiso.ELIMINAR_EMPRESA));
        editarBtn.disableProperty().bind(sinSeleccion);
        eliminarBtn.disableProperty().bind(sinSeleccion);
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.empresaService().listar(), datos::setAll);
    }

    @FXML
    private void onNuevo() {
        formulario(null);
    }

    @FXML
    private void onEditar() {
        formulario(tabla.getSelectionModel().getSelectedItem());
    }

    private void formulario(Empresa actual) {
        TextField nombre = new TextField(actual == null ? "" : actual.nombre());
        TextField contacto = new TextField(actual == null || actual.contactoPrincipal() == null ? "" : actual.contactoPrincipal());
        if (!Forms.create().field("Nombre *", nombre).field("Contacto principal", contacto)
                .show(tabla.getScene().getWindow(), actual == null ? "Nueva empresa" : "Editar empresa", nombre)) {
            return;
        }
        Empresa e = new Empresa(actual == null ? null : actual.id(), nombre.getText(), contacto.getText());
        Fx.async(() -> actual == null ? ctx.empresaService().crear(e) : ctx.empresaService().actualizar(e), ok -> {
            Notifications.create().title(actual == null ? "Empresa creada" : "Empresa actualizada").text(ok.nombre())
                    .owner(tabla.getScene().getWindow()).showConfirm();
            cargar();
        });
    }

    @FXML
    private void onEliminar() {
        Empresa e = tabla.getSelectionModel().getSelectedItem();
        if (e == null || !Fx.confirmar("Eliminar empresa", "¿Eliminar " + e.nombre() + "?")) {
            return;
        }
        Fx.asyncRun(() -> ctx.empresaService().eliminar(e.id()), this::cargar);
    }
}
