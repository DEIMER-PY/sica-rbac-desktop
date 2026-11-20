package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.CheckBoxTableCell;
import org.controlsfx.control.Notifications;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Gestión de usuarios del sistema y de la matriz rol-permisos (RBAC). */
public class UsuariosController {

    /** Fila de la matriz: un permiso con una casilla por rol. */
    public record FilaPermiso(Permiso permiso, Map<Integer, BooleanProperty> porRol) {
    }

    private final AppContext ctx;
    private final ObservableList<Usuario> datos = FXCollections.observableArrayList();
    private final ObservableList<Empresa> empresas = FXCollections.observableArrayList();
    private List<Rol> roles = List.of();
    private boolean matrizSucia;

    @FXML private TextField buscar;
    @FXML private Button nuevoBtn;
    @FXML private Button editarBtn;
    @FXML private Button eliminarBtn;
    @FXML private TableView<Usuario> tabla;
    @FXML private TableColumn<Usuario, String> colNombre;
    @FXML private TableColumn<Usuario, String> colEmail;
    @FXML private TableColumn<Usuario, String> colRol;
    @FXML private TableColumn<Usuario, String> colEmpresa;
    @FXML private TableColumn<Usuario, Usuario> colActivo;
    @FXML private Tab rolesTab;
    @FXML private TableView<FilaPermiso> matriz;
    @FXML private Label matrizEstado;

    public UsuariosController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        Fx.col(colNombre, Usuario::nombre);
        Fx.col(colEmail, Usuario::email);
        Fx.col(colRol, Usuario::rolNombre);
        Fx.col(colEmpresa, u -> u.empresaNombre() == null ? "—" : u.empresaNombre());
        Fx.colObj(colActivo, u -> u);
        colActivo.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(Usuario u, boolean empty) {
                super.updateItem(u, empty);
                setGraphic(empty || u == null ? null : Ui.badge(u.activo() ? "Activo" : "Inactivo", u.activo() ? "success" : "neutral"));
            }
        });
        FilteredList<Usuario> filtrada = new FilteredList<>(datos);
        buscar.textProperty().addListener((o, a, t) -> filtrada.setPredicate(u -> t == null || t.isBlank()
                || (u.nombre() + u.email() + u.rolNombre()).toLowerCase().contains(t.toLowerCase())));
        tabla.setItems(filtrada);

        var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        Ui.show(nuevoBtn, ctx.session().puede(Permiso.CREAR_USUARIO));
        Ui.show(editarBtn, ctx.session().puede(Permiso.EDITAR_USUARIO));
        Ui.show(eliminarBtn, ctx.session().puede(Permiso.ELIMINAR_USUARIO));
        editarBtn.disableProperty().bind(sinSeleccion);
        eliminarBtn.disableProperty().bind(sinSeleccion);

        Fx.async(() -> ctx.empresaService().listar(), empresas::setAll, err -> { });
        Fx.async(() -> ctx.usuarioService().roles(), r -> {
            roles = r;
            if (ctx.session().puede(Permiso.GESTIONAR_ROLES)) {
                cargarMatriz();
            }
        });
        if (!ctx.session().puede(Permiso.GESTIONAR_ROLES)) {
            rolesTab.getTabPane().getTabs().remove(rolesTab);
        }
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.usuarioService().listar(), datos::setAll);
    }

    // ---------------- Usuarios ----------------

    @FXML
    private void onNuevo() {
        formulario(null);
    }

    @FXML
    private void onEditar() {
        formulario(tabla.getSelectionModel().getSelectedItem());
    }

    private void formulario(Usuario actual) {
        TextField nombre = new TextField(actual == null ? "" : actual.nombre());
        TextField email = new TextField(actual == null ? "" : actual.email());
        PasswordField pass = new PasswordField();
        pass.setPromptText(actual == null ? "Mínimo 8 caracteres" : "Dejar vacío para no cambiar");
        ComboBox<Rol> rol = new ComboBox<>(FXCollections.observableArrayList(roles));
        ComboBox<Empresa> empresa = new ComboBox<>(empresas);
        empresa.setPromptText("Solo para Funcionario de Empresa");
        CheckBox activo = new CheckBox("Usuario activo");
        activo.setSelected(actual == null || actual.activo());
        if (actual != null) {
            roles.stream().filter(r -> r.id().equals(actual.rolId())).findFirst().ifPresent(rol::setValue);
            empresas.stream().filter(e -> e.id().equals(actual.empresaId())).findFirst().ifPresent(empresa::setValue);
        }
        empresa.disableProperty().bind(rol.valueProperty().map(r -> !Rol.FUNCIONARIO.equals(r.nombre())).orElse(true));

        boolean ok = Forms.create()
                .field("Nombre *", nombre)
                .field("Correo *", email)
                .field(actual == null ? "Contraseña *" : "Nueva contraseña", pass)
                .field("Rol *", rol)
                .field("Empresa", empresa)
                .field("", activo)
                .show(tabla.getScene().getWindow(), actual == null ? "Nuevo usuario" : "Editar usuario", nombre);
        if (!ok) {
            return;
        }
        Rol r = rol.getValue();
        Empresa e = empresa.isDisabled() ? null : empresa.getValue();
        Usuario u = new Usuario(actual == null ? null : actual.id(), nombre.getText(), email.getText(), null,
                r == null ? null : r.id(), r == null ? null : r.nombre(), activo.isSelected(),
                e == null ? null : e.id(), e == null ? null : e.nombre());
        String p = pass.getText();
        Fx.async(() -> actual == null ? ctx.usuarioService().crear(u, p)
                : ctx.usuarioService().actualizar(u, p == null || p.isBlank() ? null : p), guardado -> {
            Notifications.create().title(actual == null ? "Usuario creado" : "Usuario actualizado").text(guardado.email())
                    .owner(tabla.getScene().getWindow()).showConfirm();
            cargar();
        });
    }

    @FXML
    private void onEliminar() {
        Usuario u = tabla.getSelectionModel().getSelectedItem();
        if (u == null || !Fx.confirmar("Eliminar usuario", "¿Eliminar a " + u.nombre() + " (" + u.email() + ")?")) {
            return;
        }
        Fx.asyncRun(() -> ctx.usuarioService().eliminar(u.id()), this::cargar);
    }

    // ---------------- Matriz RBAC ----------------

    private void cargarMatriz() {
        Fx.async(() -> {
            List<Permiso> permisos = ctx.usuarioService().permisos();
            Map<Integer, Set<String>> asignados = roles.stream()
                    .collect(Collectors.toMap(Rol::id, r -> ctx.usuarioService().permisosDeRol(r.id())));
            return permisos.stream().map(p -> {
                Map<Integer, BooleanProperty> celdas = new LinkedHashMap<>();
                roles.forEach(r -> {
                    BooleanProperty b = new SimpleBooleanProperty(asignados.get(r.id()).contains(p.nombre()));
                    b.addListener((o, a, n) -> marcarSucia());
                    celdas.put(r.id(), b);
                });
                return new FilaPermiso(p, celdas);
            }).toList();
        }, filas -> {
            matriz.getColumns().clear();
            TableColumn<FilaPermiso, String> colPermiso = new TableColumn<>("Permiso");
            colPermiso.setPrefWidth(260);
            Fx.col(colPermiso, f -> f.permiso().nombre());
            TableColumn<FilaPermiso, String> colDesc = new TableColumn<>("Descripción");
            colDesc.setPrefWidth(260);
            Fx.col(colDesc, f -> f.permiso().descripcion());
            matriz.getColumns().addAll(List.of(colPermiso, colDesc));
            roles.forEach(r -> {
                TableColumn<FilaPermiso, Boolean> c = new TableColumn<>(r.nombre());
                c.setPrefWidth(130);
                c.setCellValueFactory(cd -> cd.getValue().porRol().get(r.id()));
                c.setCellFactory(CheckBoxTableCell.forTableColumn(c));
                c.setEditable(true);
                matriz.getColumns().add(c);
            });
            matriz.getItems().setAll(filas);
            matrizSucia = false;
            matrizEstado.setText(filas.size() + " permisos · " + roles.size() + " roles");
        });
    }

    private void marcarSucia() {
        matrizSucia = true;
        matrizEstado.setText("Cambios sin guardar");
    }

    @FXML
    private void onGuardarMatriz() {
        if (!matrizSucia) {
            return;
        }
        List<FilaPermiso> filas = List.copyOf(matriz.getItems());
        Fx.asyncRun(() -> roles.forEach(r -> ctx.usuarioService().asignarPermisos(r.id(), filas.stream()
                        .filter(f -> f.porRol().get(r.id()).get())
                        .map(f -> f.permiso().id())
                        .collect(Collectors.toSet()))),
                () -> {
                    Notifications.create().title("Permisos actualizados")
                            .text("La matriz RBAC se guardó y quedó registrada en la bitácora.")
                            .owner(matriz.getScene().getWindow()).showConfirm();
                    cargarMatriz();
                });
    }
}
