package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.view.Forms;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Filtros;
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
import javafx.scene.layout.Region;

import java.util.Comparator;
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
    @FXML private TableColumn<Usuario, Usuario> colNombre;
    @FXML private TableColumn<Usuario, Usuario> colRol;
    @FXML private javafx.scene.layout.FlowPane rolesFiltro;
    @FXML private javafx.scene.layout.HBox rolesResumen;
    private String rolFiltro;
    private Runnable filtrar = () -> { };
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
        new Filtros().texto(buscar).colocarTras(buscar);
        Fx.colObj(colNombre, u -> u);
        colNombre.setComparator(Comparator.comparing(Usuario::nombre, String.CASE_INSENSITIVE_ORDER));
        colNombre.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(Usuario u, boolean empty) {
                super.updateItem(u, empty);
                if (empty || u == null) {
                    setGraphic(null);
                    return;
                }
                Label n = new Label(u.nombre());
                n.getStyleClass().add("fila-nombre");
                Label m = new Label(u.email());
                m.getStyleClass().add("fila-sub");
                javafx.scene.layout.HBox h = new javafx.scene.layout.HBox(10, Ui.avatar(null, u.nombre(), 32),
                        new javafx.scene.layout.VBox(0, n, m));
                h.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                h.setOpacity(u.activo() ? 1 : 0.55);
                setGraphic(h);
            }
        });
        Fx.colObj(colRol, u -> u);
        colRol.setComparator(Comparator.comparing(u -> u.rolNombre() == null ? "" : u.rolNombre()));
        colRol.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(Usuario u, boolean empty) {
                super.updateItem(u, empty);
                setGraphic(empty || u == null ? null : insigniaRol(u.rolNombre()));
            }
        });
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
        filtrar = () -> {
            String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
            filtrada.setPredicate(u -> (rolFiltro == null || rolFiltro.equals(u.rolNombre()))
                    && (t.isEmpty() || (u.nombre() + " " + u.email() + " " + u.rolNombre() + " "
                    + java.util.Objects.requireNonNullElse(u.empresaNombre(), "")).toLowerCase().contains(t)));
        };
        buscar.textProperty().addListener((o, a, t) -> filtrar.run());
        javafx.collections.transformation.SortedList<Usuario> ordenada = new javafx.collections.transformation.SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setFixedCellSize(54);
        tabla.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.USERS, "Ningún usuario coincide",
                "Quite el filtro de rol o pruebe con otro nombre o correo."));
        datos.addListener((javafx.collections.ListChangeListener<Usuario>) c -> {
            pintarFiltroRoles();
            pintarResumenRoles();
        });

        var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        Ui.show(nuevoBtn, ctx.session().puede(Permiso.CREAR_USUARIO));
        Ui.show(editarBtn, ctx.session().puede(Permiso.EDITAR_USUARIO));
        Ui.show(eliminarBtn, ctx.session().puede(Permiso.ELIMINAR_USUARIO));
        editarBtn.disableProperty().bind(sinSeleccion);
        eliminarBtn.disableProperty().bind(sinSeleccion);

        Fx.async(() -> ctx.empresaService().listar(), empresas::setAll, err -> { });
        Fx.async(() -> ctx.usuarioService().roles(), r -> {
            roles = r;
            pintarFiltroRoles();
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

    /** Variante de color por rol: el mismo código visual en la tabla, los filtros y el resumen. */
    private static String variante(String rol) {
        if (rol == null) {
            return "neutral";
        }
        return switch (rol) {
            case Rol.SUPERUSUARIO -> "danger";
            case Rol.SUPERVISOR -> "accent";
            case Rol.GUARDA -> "success";
            case Rol.FUNCIONARIO -> "warning";
            default -> "neutral";
        };
    }

    private static org.kordamp.ikonli.Ikon icono(String rol) {
        if (rol == null) {
            return org.kordamp.ikonli.feather.Feather.USER;
        }
        return switch (rol) {
            case Rol.SUPERUSUARIO -> org.kordamp.ikonli.feather.Feather.KEY;
            case Rol.SUPERVISOR -> org.kordamp.ikonli.feather.Feather.SHIELD;
            case Rol.GUARDA -> org.kordamp.ikonli.feather.Feather.LOG_IN;
            case Rol.FUNCIONARIO -> org.kordamp.ikonli.feather.Feather.BRIEFCASE;
            case Rol.KIOSCO -> org.kordamp.ikonli.feather.Feather.MONITOR;
            default -> org.kordamp.ikonli.feather.Feather.USER;
        };
    }

    /** Nombre corto del rol para los encabezados de la matriz (el completo va en el tooltip). */
    private static String corto(String rol) {
        return switch (rol) {
            case Rol.SUPERUSUARIO -> "Superusuario";
            case Rol.SUPERVISOR -> "Supervisor";
            case Rol.GUARDA -> "Guarda";
            case Rol.FUNCIONARIO -> "Funcionario";
            case Rol.KIOSCO -> "Kiosco";
            default -> rol;
        };
    }

    private static Label insigniaRol(String rol) {
        Label l = new Label(rol == null ? "Sin rol" : rol, new org.kordamp.ikonli.javafx.FontIcon(icono(rol)));
        l.getStyleClass().addAll("badge", variante(rol), "insignia-rol");
        return l;
    }

    /** Fichas de filtro por rol, con cuántos usuarios tiene cada uno. */
    private void pintarFiltroRoles() {
        javafx.scene.control.ToggleGroup g = new javafx.scene.control.ToggleGroup();
        rolesFiltro.getChildren().clear();
        Map<String, Long> cuenta = datos.stream().filter(u -> u.rolNombre() != null)
                .collect(Collectors.groupingBy(Usuario::rolNombre, LinkedHashMap::new, Collectors.counting()));
        java.util.function.BiConsumer<String, String> ficha = (rol, texto) -> {
            javafx.scene.control.ToggleButton b = new javafx.scene.control.ToggleButton(texto,
                    rol == null ? null : new org.kordamp.ikonli.javafx.FontIcon(icono(rol)));
            b.getStyleClass().add("ficha-filtro");
            b.setToggleGroup(g);
            b.setSelected(java.util.Objects.equals(rol, rolFiltro));
            b.setOnAction(e -> {
                rolFiltro = b.isSelected() ? rol : null;
                if (!b.isSelected()) {
                    g.getToggles().get(0).setSelected(true);
                }
                filtrar.run();
            });
            rolesFiltro.getChildren().add(b);
        };
        ficha.accept(null, "Todos  " + datos.size());
        roles.stream().map(Rol::nombre).filter(cuenta::containsKey)
                .forEach(r -> ficha.accept(r, r + "  " + cuenta.get(r)));
    }

    /** Tarjeta por rol en la pestaña de permisos: cuántos permisos tiene y cuántos usuarios lo usan. */
    private void pintarResumenRoles() {
        if (rolesResumen == null || matriz.getItems().isEmpty()) {
            return;
        }
        int total = matriz.getItems().size();
        rolesResumen.getChildren().setAll(roles.stream().map(r -> {
            long permisos = matriz.getItems().stream().filter(f -> f.porRol().get(r.id()).get()).count();
            long usuarios = datos.stream().filter(u -> r.id().equals(u.rolId())).count();
            Label nombre = new Label(corto(r.nombre()));
            nombre.getStyleClass().add("rbac-nombre");
            nombre.setTooltip(new javafx.scene.control.Tooltip(r.nombre()));
            Label cuantos = new Label(permisos + "/" + total + " permisos");
            cuantos.getStyleClass().add("fila-sub");
            Label gente = new Label(String.valueOf(usuarios), new org.kordamp.ikonli.javafx.FontIcon(org.kordamp.ikonli.feather.Feather.USER));
            gente.getStyleClass().addAll("badge", "neutral");
            gente.setTooltip(new javafx.scene.control.Tooltip(usuarios + (usuarios == 1 ? " usuario con este rol" : " usuarios con este rol")));
            Region pista = new Region();
            pista.getStyleClass().add("edificio-pista");
            Region relleno = new Region();
            relleno.getStyleClass().addAll("edificio-relleno", "rol-relleno", variante(r.nombre()));
            relleno.maxWidthProperty().bind(pista.widthProperty().multiply((double) permisos / total));
            javafx.scene.layout.StackPane barra = new javafx.scene.layout.StackPane(pista, relleno);
            javafx.scene.layout.StackPane.setAlignment(relleno, javafx.geometry.Pos.CENTER_LEFT);
            barra.setMinHeight(6);
            pista.setMinHeight(6);
            relleno.setMinHeight(6);
            Label ic = new Label(null, new org.kordamp.ikonli.javafx.FontIcon(icono(r.nombre())));
            ic.getStyleClass().addAll("rbac-icono", variante(r.nombre()));
            javafx.scene.layout.VBox textos = new javafx.scene.layout.VBox(1, nombre, cuantos);
            textos.setMinWidth(0);
            javafx.scene.layout.HBox cab = new javafx.scene.layout.HBox(10, ic, textos);
            cab.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            javafx.scene.layout.HBox.setHgrow(barra, javafx.scene.layout.Priority.ALWAYS);
            javafx.scene.layout.HBox pie = new javafx.scene.layout.HBox(10, barra, gente);
            pie.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            javafx.scene.layout.VBox v = new javafx.scene.layout.VBox(10, cab, pie);
            v.getStyleClass().add("rol-tarjeta");
            javafx.scene.layout.HBox.setHgrow(v, javafx.scene.layout.Priority.ALWAYS);
            v.setMinWidth(0);
            v.setPrefWidth(220);
            v.setMaxWidth(Double.MAX_VALUE);
            return v;
        }).toList());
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
            Avisos.exito(actual == null ? "Usuario creado" : "Usuario actualizado", guardado.email());
            cargar();
        });
    }

    @FXML
    private void onEliminar() {
        Usuario u = tabla.getSelectionModel().getSelectedItem();
        if (u == null || !Fx.confirmarPeligro("¿Eliminar a " + u.nombre() + "?", u.email() + " ya no podrá iniciar sesión. Sus acciones pasadas se conservan en la bitácora.", "Eliminar usuario")) {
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
            TableColumn<FilaPermiso, FilaPermiso> colPermiso = new TableColumn<>("Permiso");
            colPermiso.setPrefWidth(380);
            Fx.colObj(colPermiso, f -> f);
            colPermiso.setSortable(false);
            colPermiso.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
                @Override
                protected void updateItem(FilaPermiso f, boolean empty) {
                    super.updateItem(f, empty);
                    if (empty || f == null) {
                        setGraphic(null);
                        return;
                    }
                    Label d = new Label(f.permiso().descripcion() == null ? f.permiso().nombre() : f.permiso().descripcion());
                    d.getStyleClass().add("fila-nombre");
                    Label n = new Label(f.permiso().nombre());
                    n.getStyleClass().add("fila-sub");
                    setGraphic(new javafx.scene.layout.VBox(0, d, n));
                }
            });
            matriz.getColumns().add(colPermiso);
            roles.forEach(r -> {
                TableColumn<FilaPermiso, Boolean> c = new TableColumn<>();
                Label cab = new Label(corto(r.nombre()), new org.kordamp.ikonli.javafx.FontIcon(icono(r.nombre())));
                cab.setTooltip(new javafx.scene.control.Tooltip(r.nombre()));
                cab.getStyleClass().addAll("matriz-cabecera", variante(r.nombre()));
                c.setGraphic(cab);
                c.setPrefWidth(140);
                c.setMinWidth(140);
                c.setSortable(false);
                c.setStyle("-fx-alignment: CENTER;");
                c.setCellValueFactory(cd -> cd.getValue().porRol().get(r.id()));
                c.setCellFactory(CheckBoxTableCell.forTableColumn(c));
                c.setEditable(true);
                matriz.getColumns().add(c);
            });
            matriz.setFixedCellSize(50);
            matriz.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_SUBSEQUENT_COLUMNS);
            matriz.getItems().setAll(filas);
            filas.forEach(f -> f.porRol().values().forEach(b -> b.addListener((o, a, n) -> pintarResumenRoles())));
            pintarResumenRoles();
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
                    Avisos.exito("Permisos actualizados", "La matriz de roles y permisos se guardó y quedó registrada en la bitácora.");
                    cargarMatriz();
                });
    }
}
