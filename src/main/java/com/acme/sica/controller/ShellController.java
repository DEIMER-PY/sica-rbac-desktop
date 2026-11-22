package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.view.CommandPalette;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import com.acme.sica.view.View;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Marco principal: menú lateral construido según los permisos del rol, barra superior,
 * atajos de teclado y notificaciones en tiempo real dirigidas al usuario.
 */
public class ShellController {

    private final AppContext context;
    private final Navigator navigator;
    private final List<EventBus.Subscription> subs = new ArrayList<>();
    private final Map<View, ToggleButton> navButtons = new LinkedHashMap<>();
    private final ToggleGroup group = new ToggleGroup();

    @FXML private VBox navBox;
    @FXML private VBox sidebar;
    @FXML private StackPane contentArea;
    @FXML private Label pageTitle;
    @FXML private Label userName;
    @FXML private Label userRole;
    @FXML private javafx.scene.layout.StackPane avatarSlot;
    @FXML private Label liveIndicator;
    @FXML private FontIcon liveDot;
    @FXML private Button bellButton;
    @FXML private Button atrasButton;
    @FXML private Button adelanteButton;
    private int pendientes;
    private final List<Timeline> relojes = new ArrayList<>();
    private Runnable quitarOyentesEvacuacion = () -> { };
    private javafx.stage.Popup centroAvisos;
    @FXML private Label pageSection;
    @FXML private Label dbEstado;
    @FXML private Label dbDetalle;
    @FXML private FontIcon dbDot;
    @FXML private HBox dbCaja;
    @FXML private VBox pieBox;
    private Timeline sondeoBd;

    public ShellController(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        Usuario u = context.session().usuario().orElseThrow();
        userName.setText(u.nombre());
        avatarSlot.getChildren().setAll(com.acme.sica.view.Ui.avatar(null, u.nombre(), 32));
        userRole.setText(u.rolNombre() + (u.empresaNombre() != null ? " · " + u.empresaNombre() : ""));
        navigator.setContentArea(contentArea);
        construirMenu();
        aplicarMenu(PREFS.getBoolean("menuCompacto", false), false);
        animarIndicadorEnVivo();
        vigilarBaseDeDatos();
        suscribirNotificaciones(u);
        actualizarCampana();
        atrasButton.disableProperty().bind(navigator.puedeVolverProperty().not());
        adelanteButton.disableProperty().bind(navigator.puedeAvanzarProperty().not());
        com.acme.sica.view.Avisos.sinLeerProperty().addListener((o, a, b) -> pintarCampana());
        instalarFranjaEvacuacion();

        navigator.currentProperty().addListener((o, a, v) -> {
            if (v != null) {
                pageTitle.setText(v.titulo());
                pageSection.setText(v.seccion());
                ToggleButton b = navButtons.get(v);
                if (b != null) {
                    b.setSelected(true);
                }
            }
        });
        contentArea.sceneProperty().addListener((o, a, scene) -> {
            if (scene != null) {
                registrarAtajos(scene);
            }
        });
        navigator.go(vistaInicial());
    }

    /** Agrupa las vistas permitidas por sección usando Streams. */
    private void construirMenu() {
        Map<String, List<View>> porSeccion = Arrays.stream(View.values())
                .filter(v -> v.permiso() == null || context.session().puede(v.permiso()))
                .collect(Collectors.groupingBy(View::seccion, LinkedHashMap::new, Collectors.toList()));
        int[] atajo = {1};
        porSeccion.forEach((seccion, vistas) -> {
            // Preferencias va al pie del menú, sin título: como Ajustes en Ubuntu o en Jardinería
            if ("Preferencias".equals(seccion)) {
                vistas.forEach(v -> pieBox.getChildren().add(botonMenu(v, atajo)));
                return;
            }
            Label l = new Label(seccion);
            l.getStyleClass().addAll("section-label", "solo-expandido");
            navBox.getChildren().add(l);
            // en el menú contraído los grupos se separan con una línea corta en lugar del título
            if (navBox.getChildren().size() > 1) {
                Region linea = new Region();
                linea.getStyleClass().addAll("nav-separador", "solo-compacto");
                VBox.setMargin(linea, new javafx.geometry.Insets(7, 0, 7, 0));
                linea.setVisible(false);
                linea.setManaged(false);
                navBox.getChildren().add(navBox.getChildren().size() - 1, linea);
            }
            vistas.forEach(v -> navBox.getChildren().add(botonMenu(v, atajo)));
        });
    }

    /** Entrada del menú: ícono + nombre + número de atajo; en contraído solo el ícono (el nombre va al tooltip). */
    private ToggleButton botonMenu(View v, int[] atajo) {
        ToggleButton b = new ToggleButton(v.titulo(), new FontIcon(v.icono()));
        b.getStyleClass().add("nav-button");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setToggleGroup(group);
        // Ícono + nombre (+ número de atajo a la derecha, como en una placa de señalética).
        // En el menú compacto solo queda el ícono: el nombre pasa al tooltip.
        Label texto = new Label(v.titulo());
        texto.getStyleClass().add("solo-expandido");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        sp.getStyleClass().add("solo-expandido");
        HBox contenido = new HBox(14, new FontIcon(v.icono()), texto, sp);
        contenido.setAlignment(Pos.CENTER_LEFT);
        contenido.prefWidthProperty().bind(b.widthProperty().subtract(40));
        contenidos.put(b, contenido);
        b.setGraphic(contenido);
        b.setText(null);
        if (atajo[0] <= 9) {
            Label tecla = new Label(String.valueOf(atajo[0]));
            tecla.getStyleClass().addAll("nav-key", "solo-expandido");
            contenido.getChildren().add(tecla);
            b.setTooltip(new Tooltip(v.titulo() + "  (Ctrl+" + atajo[0] + ")"));
            b.setAccessibleText("Abrir " + v.titulo() + ", atajo Control " + atajo[0]);
        } else {
            b.setTooltip(new Tooltip(v.titulo()));
            b.setAccessibleText("Abrir " + v.titulo());
        }
        atajo[0]++;
        b.setOnAction(e -> {
            b.setSelected(true);
            navigator.go(v);
        });
        navButtons.put(v, b);
        return b;
    }

    private View vistaInicial() {
        if (context.session().puede(Permiso.REGISTRAR_VISITA) && !context.session().puede(Permiso.GENERAR_REPORTE)) {
            return View.PORTERIA;
        }
        if (context.session().puede(Permiso.APROBAR_VISITA) && !context.session().puede(Permiso.GENERAR_REPORTE)) {
            return View.SOLICITUDES;
        }
        return View.DASHBOARD;
    }

    private void animarIndicadorEnVivo() {
        FadeTransition pulse = new FadeTransition(Duration.millis(900), liveDot);
        pulse.setFromValue(1);
        pulse.setToValue(0.25);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
    }

    /** Observer: notificaciones emergentes según el rol y la empresa del usuario. */
    private void suscribirNotificaciones(Usuario u) {
        boolean puedeAprobar = context.session().puede(Permiso.APROBAR_VISITA);
        boolean esPorteria = context.session().puede(Permiso.REGISTRAR_VISITA);

        if (puedeAprobar) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.SOLICITUD_INGRESO) && paraMiEmpresa(e, u),
                    e -> Fx.ui(() -> {
                        notificar(Avisos.Tipo.INFO, "Nueva solicitud de ingreso",
                                e.detalle("persona").orElse("Un visitante") + " espera aprobación en portería.",
                                "Revisar ahora", View.SOLICITUDES);
                        actualizarCampana();
                    })));
        }
        if (esPorteria) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.APROBACION_VISITA, AuditActions.RECHAZO_VISITA),
                    e -> Fx.ui(() -> notificar(
                            e.is(AuditActions.APROBACION_VISITA) ? Avisos.Tipo.EXITO : Avisos.Tipo.ADVERTENCIA,
                            e.is(AuditActions.APROBACION_VISITA) ? "Ingreso aprobado" : "Ingreso rechazado",
                            e.detalle("persona").orElse("Visitante") + (e.is(AuditActions.APROBACION_VISITA)
                                    ? " puede ingresar. Confirme el ingreso en Portería."
                                    : " no fue autorizado por su anfitrión."),
                            "Ir a Portería", View.PORTERIA))));
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.CAMBIO_ESTADO_ACCESO),
                    e -> Fx.ui(() -> notificar("Cambio en restricción de acceso",
                            "Se actualizó el estado de acceso de una persona (registro #" + e.registroId() + ").", false))));
        }
        // Seguridad (supervisor): intentos de personas con prohibición e incidentes registrados por otros
        boolean seguridad = context.session().puede(Permiso.VER_INCIDENTES);
        if (seguridad) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.INGRESO_DENEGADO) && !esMio(e, u),
                    e -> Fx.ui(() -> notificar(Avisos.Tipo.ALERTA, "Intento de ingreso denegado",
                            e.detalle("persona").orElse("Una persona con prohibición") + " intentó ingresar en portería.",
                            "Ver incidentes", View.INCIDENTES))));
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.REGISTRO_INCIDENTE) && !esMio(e, u),
                    e -> Fx.ui(() -> notificar(Avisos.Tipo.ADVERTENCIA, "Nuevo incidente registrado",
                            "Se registró el incidente #" + e.registroId() + ".", "Ver incidente", View.INCIDENTES))));
        }
        // Salida olvidada: quien consulta el historial se entera de la visita cerrada por el sistema
        if (seguridad || context.session().puede(Permiso.MODO_EVACUACION)) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA) && !esMio(e, u),
                    e -> Fx.ui(() -> notificar(Avisos.Tipo.ADVERTENCIA, "Salida olvidada",
                            e.detalle("persona").orElse("Una persona") + " no registró su salida anterior; el sistema la cerró.",
                            context.session().puede(Permiso.VER_VISITAS) ? "Ver historial" : null,
                            context.session().puede(Permiso.VER_VISITAS) ? View.VISITAS : null))));
        }
        // Funcionario: su invitado ya entró al complejo
        if (puedeAprobar && u.empresaId() != null) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.CHECK_IN) && paraMiEmpresa(e, u)
                            && e.detalle("escenario").map(x -> !x.equals("TRABAJADOR")).orElse(true),
                    e -> Fx.ui(() -> notificar(Avisos.Tipo.EXITO, "Su invitado llegó",
                            e.detalle("persona").orElse("Su invitado") + " ya ingresó al complejo.", null, null))));
        }
        subs.add(EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Fx.ui(this::actualizarCampana)));
    }

    /** La persona que hizo la acción no necesita que se la avisen. */
    private static boolean esMio(DomainEvent e, Usuario u) {
        return Objects.equals(e.usuarioId(), u.id());
    }

    private static boolean paraMiEmpresa(DomainEvent e, Usuario u) {
        return u.empresaId() == null || e.detalleInt("empresa_destino_id").map(id -> Objects.equals(id, u.empresaId())).orElse(false);
    }

    private void notificar(String titulo, String texto, boolean positivo) {
        notificar(positivo ? Avisos.Tipo.INFO : Avisos.Tipo.ADVERTENCIA, titulo, texto, null, null);
    }

    /** Aviso en tiempo real con acción directa (p. ej. «Revisar» lleva a la solicitud) y aviso sonoro. */
    private void notificar(Avisos.Tipo tipo, String titulo, String texto, String accion, View destino) {
        Avisos.mostrar(tipo, titulo, texto, accion, destino == null ? null : () -> navigator.go(destino));
        try {
            java.awt.Toolkit.getDefaultToolkit().beep();   // aviso sonoro para quien no está mirando la pantalla
        } catch (Throwable ignored) {
            // entorno sin sonido / headless
        }
    }

    private void actualizarCampana() {
        if (!context.session().puede(Permiso.VER_VISITAS)) {
            pendientes = 0;
            pintarCampana();
            return;
        }
        Fx.async(() -> context.accesoService().pendientes().size(), n -> {
            pendientes = n;
            pintarCampana();
        }, err -> { });
    }

    /** La campana cuenta solicitudes por resolver (rojo) más avisos no vistos. */
    private void pintarCampana() {
        int sinLeer = com.acme.sica.view.Avisos.sinLeerProperty().get();
        int total = pendientes + sinLeer;
        bellButton.setText(total > 0 ? String.valueOf(total) : "");
        bellButton.getStyleClass().removeAll("danger");
        if (pendientes > 0) {
            bellButton.getStyleClass().add("danger");
        }
        bellButton.setAccessibleText("Centro de avisos: " + pendientes + " solicitudes pendientes y "
                + sinLeer + " avisos sin ver");
    }

    private void registrarAtajos(Scene scene) {
        List<View> visibles = new ArrayList<>(navButtons.keySet());
        for (int i = 0; i < Math.min(9, visibles.size()); i++) {
            View v = visibles.get(i);
            scene.getAccelerators().put(
                    new KeyCodeCombination(KeyCode.valueOf("DIGIT" + (i + 1)), KeyCombination.SHORTCUT_DOWN),
                    () -> navigator.go(v));
        }
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN), this::onLogout);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.T, KeyCombination.SHORTCUT_DOWN), Theme::toggleDark);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.PLUS, KeyCombination.SHORTCUT_DOWN), this::onZoomIn);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.ADD, KeyCombination.SHORTCUT_DOWN), this::onZoomIn);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.MINUS, KeyCombination.SHORTCUT_DOWN), this::onZoomOut);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.SUBTRACT, KeyCombination.SHORTCUT_DOWN), this::onZoomOut);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F11), this::onFullScreen);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), this::onPaleta);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F1), this::onAtajos);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.B, KeyCombination.SHORTCUT_DOWN), this::onMenu);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.COMMA, KeyCombination.SHORTCUT_DOWN),
                () -> navigator.go(View.AJUSTES));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN), navigator::atras);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.ALT_DOWN), navigator::adelante);
        // botones laterales del ratón (atrás/adelante), como en un navegador
        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.BACK) {
                navigator.atras();
            } else if (e.getButton() == javafx.scene.input.MouseButton.FORWARD) {
                navigator.adelante();
            }
        });
    }

    /** Todas las acciones de la interfaz como comandos (patrón Command): alimentan la paleta y la ayuda de atajos. */
    private List<CommandPalette.Comando> comandos() {
        List<CommandPalette.Comando> lista = new ArrayList<>();
        List<View> visibles = new ArrayList<>(navButtons.keySet());
        for (int i = 0; i < visibles.size(); i++) {
            View v = visibles.get(i);
            lista.add(new CommandPalette.Comando(v.titulo(), "Ir a " + v.seccion(), v.icono(),
                    i < 9 ? "Ctrl+" + (i + 1) : null, () -> navigator.go(v)));
        }
        lista.add(new CommandPalette.Comando("Buscar módulo o acción", "General", Material2MZ.SEARCH, "Ctrl+K", this::onPaleta));
        lista.add(new CommandPalette.Comando("Atajos de teclado", "General", Material2AL.KEYBOARD, "F1", this::onAtajos));
        lista.add(new CommandPalette.Comando("Contraer o expandir el menú", "General",
                org.kordamp.ikonli.feather.Feather.SIDEBAR, "Ctrl+B", this::onMenu));
        lista.add(new CommandPalette.Comando("Volver al módulo anterior", "General",
                org.kordamp.ikonli.feather.Feather.ARROW_LEFT, "Alt+←", navigator::atras));
        lista.add(new CommandPalette.Comando("Avanzar al módulo siguiente", "General",
                org.kordamp.ikonli.feather.Feather.ARROW_RIGHT, "Alt+→", navigator::adelante));
        lista.add(new CommandPalette.Comando("Ver avisos recientes", "General",
                org.kordamp.ikonli.feather.Feather.BELL, null, this::onBell));
        lista.add(new CommandPalette.Comando("Cambiar tema claro u oscuro", "Accesibilidad", Material2AL.BRIGHTNESS_6, "Ctrl+T", Theme::toggleDark));
        lista.add(new CommandPalette.Comando("Ajustes de apariencia", "Preferencias",
                org.kordamp.ikonli.feather.Feather.SETTINGS, "Ctrl+,", () -> navigator.go(View.AJUSTES)));
        for (var perfil : Theme.perfiles()) {
            lista.add(new CommandPalette.Comando("Perfil: " + perfil.nombre(), "Apariencia · " + perfil.resumen(),
                    org.kordamp.ikonli.feather.Feather.DROPLET, null, () -> Theme.activar(perfil)));
        }
        lista.add(new CommandPalette.Comando("Alto contraste", "Accesibilidad", Material2AL.BRIGHTNESS_MEDIUM, null, Theme::toggleHighContrast));
        lista.add(new CommandPalette.Comando("Aumentar texto", "Accesibilidad", Material2AL.ADD, "Ctrl++", this::onZoomIn));
        lista.add(new CommandPalette.Comando("Reducir texto", "Accesibilidad", Material2MZ.REMOVE, "Ctrl+-", this::onZoomOut));
        lista.add(new CommandPalette.Comando("Pantalla completa", "Accesibilidad", Material2AL.FULLSCREEN, "F11", this::onFullScreen));
        lista.add(new CommandPalette.Comando("Cerrar sesión", "Sesión", Material2MZ.POWER_SETTINGS_NEW, "Ctrl+L", this::onLogout));
        return lista;
    }

    private static final double MENU_ANCHO = 284;
    private static final double MENU_COMPACTO = 76;
    private final Map<ToggleButton, HBox> contenidos = new LinkedHashMap<>();
    private static final java.util.prefs.Preferences PREFS =
            java.util.prefs.Preferences.userNodeForPackage(ShellController.class);

    /** Menú compacto: solo íconos (el nombre y el atajo quedan en el tooltip). La preferencia se recuerda. */
    @FXML
    private void onMenu() {
        boolean compacto = !sidebar.getStyleClass().contains("compacto");
        PREFS.putBoolean("menuCompacto", compacto);
        aplicarMenu(compacto, true);
    }

    private void aplicarMenu(boolean compacto, boolean animar) {
        if (compacto) {
            sidebar.getStyleClass().add("compacto");
        } else {
            sidebar.getStyleClass().remove("compacto");
        }
        // en compacto los textos salen del layout; al expandir vuelven cuando el ancho ya creció
        Runnable textos = () -> {
            // se recorre el árbol a mano: dentro del ScrollPane, lookupAll no ve nada hasta que existe su skin
            nodosDelMenu().forEach(n -> {
                if (n.getStyleClass().contains("solo-expandido")) {
                    n.setVisible(!compacto);
                    n.setManaged(!compacto);
                } else if (n.getStyleClass().contains("solo-compacto")) {
                    n.setVisible(compacto);
                    n.setManaged(compacto);
                }
            });
            // contraído: el ícono queda centrado en el botón; expandido: ícono, nombre y atajo a lo ancho
            contenidos.forEach((b, c) -> {
                c.prefWidthProperty().unbind();
                if (compacto) {
                    c.setPrefWidth(Region.USE_COMPUTED_SIZE);
                    c.setAlignment(Pos.CENTER);
                } else {
                    c.prefWidthProperty().bind(b.widthProperty().subtract(40));
                    c.setAlignment(Pos.CENTER_LEFT);
                }
            });
        };
        double destino = compacto ? MENU_COMPACTO : MENU_ANCHO;
        if (!animar) {
            textos.run();
            sidebar.setPrefWidth(destino);
            return;
        }
        if (compacto) {
            textos.run();
        }
        javafx.animation.Timeline t = new javafx.animation.Timeline(new javafx.animation.KeyFrame(
                javafx.util.Duration.millis(220),
                new javafx.animation.KeyValue(sidebar.prefWidthProperty(), destino, javafx.animation.Interpolator.EASE_BOTH)));
        if (!compacto) {
            t.setOnFinished(e -> textos.run());
        }
        t.play();
    }

    /** Todos los nodos del menú (secciones, botones y su contenido), incluido el pie. */
    private java.util.List<javafx.scene.Node> nodosDelMenu() {
        java.util.List<javafx.scene.Node> todos = new java.util.ArrayList<>();
        java.util.ArrayDeque<javafx.scene.Node> pila = new java.util.ArrayDeque<>(List.of(sidebar, navBox, pieBox));
        while (!pila.isEmpty()) {
            javafx.scene.Node n = pila.pop();
            todos.add(n);
            if (n instanceof javafx.scene.control.Labeled l && l.getGraphic() != null) {
                pila.push(l.getGraphic());
            }
            if (n instanceof javafx.scene.Parent par) {
                par.getChildrenUnmodifiable().forEach(pila::push);
            }
        }
        return todos;
    }

    @FXML
    private void onPaleta() {
        CommandPalette.abrir(navigator.stage(), comandos());
    }

    @FXML
    private void onAtajos() {
        CommandPalette.mostrarAtajos(navigator.stage(), comandos());
    }

    /** Estado de la conexión en el pie del menú: se comprueba cada 20 s sin bloquear la interfaz. */
    private void vigilarBaseDeDatos() {
        Runnable comprobar = () -> Fx.async(() -> {
            long t0 = System.nanoTime();
            boolean ok = context.authService().baseDeDatosDisponible();
            return ok ? (System.nanoTime() - t0) / 1_000_000 : -1L;
        }, ms -> mostrarEstadoBd(ms >= 0, ms), err -> mostrarEstadoBd(false, -1));
        comprobar.run();
        sondeoBd = new Timeline(new KeyFrame(Duration.seconds(20), e -> comprobar.run()));
        sondeoBd.setCycleCount(Animation.INDEFINITE);
        sondeoBd.play();
    }

    private void mostrarEstadoBd(boolean ok, long ms) {
        dbEstado.setText(ok ? "Base de datos en línea" : "Sin conexión");
        dbDetalle.setText(ok ? ms + " ms" : "reintento en 20 s");
        Tooltip.install(dbCaja, new Tooltip(ok ? "Base de datos en línea: respondió en " + ms + " ms. Se comprueba cada 20 s."
                : "Sin conexión a la base de datos. Se reintenta cada 20 s."));
        dbDot.getStyleClass().setAll("ikonli-font-icon", ok ? "status-ok" : "status-error");
    }

    private void limpiarAtajos() {
        if (contentArea.getScene() != null) {
            contentArea.getScene().getAccelerators().clear();
        }
    }

    /**
     * Franja de evacuación: cuando cualquier puesto da la alarma, aparece sobre la barra superior en todos los
     * módulos, con el cronómetro. Clic (o Enter) lleva al pase de lista si el rol lo permite.
     */
    private void instalarFranjaEvacuacion() {
        SesionEvacuacion ev = SesionEvacuacion.get();
        HBox topbar = (HBox) bellButton.getParent();
        javafx.scene.layout.BorderPane hoja = (javafx.scene.layout.BorderPane) topbar.getParent();
        Label texto = new Label();
        texto.getStyleClass().add("franja-evac-texto");
        texto.setGraphic(new FontIcon(org.kordamp.ikonli.feather.Feather.ALERT_TRIANGLE));
        Label reloj = new Label();
        reloj.getStyleClass().add("franja-evac-reloj");
        reloj.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        javafx.scene.layout.Region hueco = new javafx.scene.layout.Region();
        HBox.setHgrow(hueco, javafx.scene.layout.Priority.ALWAYS);
        HBox franja = new HBox(14, texto, hueco, reloj);
        boolean puedeVer = context.session().puede(Permiso.MODO_EVACUACION);
        if (puedeVer) {
            Button ir = new Button("Abrir pase de lista");
            ir.getStyleClass().add("franja-evac-boton");
            ir.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            ir.setOnAction(e -> navigator.go(View.EVACUACION));
            franja.getChildren().add(ir);
        }
        franja.getStyleClass().add("franja-evac");
        franja.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        franja.setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        hoja.setTop(null);
        javafx.scene.layout.VBox.setMargin(franja, new javafx.geometry.Insets(8, 8, 0, 8));
        hoja.setTop(new javafx.scene.layout.VBox(franja, topbar));

        Runnable pintar = () -> {
            boolean activa = ev.activa.get();
            franja.setVisible(activa);
            franja.setManaged(activa);
            franja.getStyleClass().remove("simulacro");
            if (ev.simulacro.get()) {
                franja.getStyleClass().add("simulacro");
            }
            String que = ev.simulacro.get() ? "Simulacro de evacuación en curso" : "Evacuación en curso";
            texto.setText(que + (puedeVer ? "" : " · siga las indicaciones de la brigada y diríjase al punto de encuentro"));
            reloj.setText(activa ? SesionEvacuacion.reloj(ev.segundos()) : "");
            franja.setAccessibleText(que + ", " + reloj.getText());
        };
        Timeline segundero = new Timeline(new KeyFrame(Duration.seconds(1), e -> pintar.run()));
        segundero.setCycleCount(Animation.INDEFINITE);
        segundero.play();
        relojes.add(segundero);
        javafx.beans.value.ChangeListener<Boolean> alCambiar = (o, antes, ahora) -> {
            pintar.run();
            if (ahora && navigator.currentProperty().get() != View.EVACUACION) {
                notificar(ev.simulacro.get() ? com.acme.sica.view.Avisos.Tipo.ADVERTENCIA : com.acme.sica.view.Avisos.Tipo.ALERTA,
                        ev.simulacro.get() ? "Simulacro de evacuación" : "¡Evacuación en curso!",
                        puedeVer ? "Se dio la alarma en el complejo. Abra el pase de lista para confirmar a cada persona."
                                : "Se dio la alarma en el complejo. Siga las indicaciones de la brigada.",
                        puedeVer ? "Abrir pase de lista" : null, puedeVer ? View.EVACUACION : null);
            } else if (!ahora && antes) {
                com.acme.sica.view.Avisos.info("Evacuación finalizada", "La alarma terminó. Puede retomar la operación normal.");
            }
        };
        javafx.beans.InvalidationListener alCambiarTipo = o -> pintar.run();
        ev.activa.addListener(alCambiar);
        ev.simulacro.addListener(alCambiarTipo);
        quitarOyentesEvacuacion = () -> {
            ev.activa.removeListener(alCambiar);
            ev.simulacro.removeListener(alCambiarTipo);
        };
        pintar.run();
        ev.conectar(context);
    }

    @FXML
    private void onAtras() {
        navigator.atras();
    }

    @FXML
    private void onAdelante() {
        navigator.adelante();
    }

    /** Centro de avisos: acceso a las solicitudes pendientes y a los avisos que ya desaparecieron. */
    @FXML
    private void onBell() {
        if (centroAvisos != null && centroAvisos.isShowing()) {
            centroAvisos.hide();
            return;
        }
        javafx.scene.layout.VBox caja = new javafx.scene.layout.VBox(4);
        caja.getStyleClass().add("historial-avisos");
        caja.setPrefWidth(380);
        Label titulo = new Label("Centro de avisos");
        titulo.getStyleClass().add("historial-titulo");
        caja.getChildren().add(titulo);

        View destino = context.session().puede(Permiso.APROBAR_VISITA) ? View.SOLICITUDES
                : context.session().puede(Permiso.REGISTRAR_VISITA) ? View.PORTERIA : null;
        if (destino != null) {
            Button ir = new Button(pendientes == 0 ? "Sin solicitudes pendientes"
                    : pendientes + (pendientes == 1 ? " solicitud pendiente" : " solicitudes pendientes") + " · Abrir "
                    + destino.titulo(), new FontIcon(org.kordamp.ikonli.feather.Feather.INBOX));
            ir.getStyleClass().addAll(pendientes > 0 ? "accent" : "flat");
            ir.setMaxWidth(Double.MAX_VALUE);
            ir.setOnAction(e -> {
                centroAvisos.hide();
                navigator.go(destino);
            });
            caja.getChildren().add(ir);
        }
        Label seccion = new Label("Avisos recientes");
        seccion.getStyleClass().add("historial-seccion");
        caja.getChildren().add(seccion);
        var historial = com.acme.sica.view.Avisos.historial();
        if (historial.isEmpty()) {
            Label vacio = new Label("Aún no hay avisos en esta sesión.");
            vacio.getStyleClass().add("muted");
            caja.getChildren().add(vacio);
        }
        javafx.scene.layout.VBox filas = new javafx.scene.layout.VBox(2);
        historial.stream().limit(12).forEach(r -> {
            javafx.scene.layout.Region punto = new javafx.scene.layout.Region();
            punto.getStyleClass().addAll("historial-punto", r.tipo().name().toLowerCase());
            Label t = new Label(r.titulo());
            t.getStyleClass().add("aviso-titulo");
            Label x = new Label(r.texto() == null ? "" : r.texto());
            x.getStyleClass().add("aviso-texto");
            x.setWrapText(true);
            Label hora = new Label(r.fecha().format(Fx.HORA));
            hora.getStyleClass().add("muted");
            hora.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            javafx.scene.layout.VBox textos = new javafx.scene.layout.VBox(2, t, x);
            HBox.setHgrow(textos, javafx.scene.layout.Priority.ALWAYS);
            HBox fila = new HBox(10, punto, textos, hora);
            fila.setAlignment(javafx.geometry.Pos.TOP_LEFT);
            javafx.scene.layout.HBox.setMargin(punto, new javafx.geometry.Insets(6, 0, 0, 0));
            fila.getStyleClass().add("historial-fila");
            fila.setFocusTraversable(true);
            fila.setAccessibleText(r.titulo() + ". " + (r.texto() == null ? "" : r.texto()) + ". " + r.fecha().format(Fx.HORA));
            filas.getChildren().add(fila);
        });
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(filas);
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(420);
        scroll.getStyleClass().add("edge-to-edge");
        caja.getChildren().add(scroll);

        javafx.scene.layout.StackPane raiz = new javafx.scene.layout.StackPane(caja);
        raiz.getStylesheets().setAll(bellButton.getScene().getStylesheets());
        raiz.getStyleClass().addAll(bellButton.getScene().getRoot().getStyleClass());
        raiz.setStyle(bellButton.getScene().getRoot().getStyle() + "-fx-background-color: transparent;");
        raiz.setPadding(new javafx.geometry.Insets(8, 16, 24, 16));
        centroAvisos = new javafx.stage.Popup();
        centroAvisos.setAutoHide(true);
        centroAvisos.setHideOnEscape(true);
        centroAvisos.getContent().add(raiz);
        var p = bellButton.localToScreen(bellButton.getBoundsInLocal());
        centroAvisos.show(bellButton, p.getMaxX() - 380 - 16, p.getMaxY());
        com.acme.sica.view.Avisos.marcarLeidos();
        javafx.application.Platform.runLater(caja::requestFocus);
    }

    @FXML
    private void onLogout() {
        if (sondeoBd != null) {
            sondeoBd.stop();
        }
        subs.forEach(EventBus.Subscription::close);
        subs.clear();
        relojes.forEach(Timeline::stop);
        relojes.clear();
        quitarOyentesEvacuacion.run();
        SesionEvacuacion.get().desconectar();
        limpiarAtajos();
        Fx.async(() -> {
            context.authService().logout();
            return true;
        }, ok -> navigator.showLogin());
    }

    @FXML
    private void onToggleTheme() {
        Theme.toggleDark();
    }

    @FXML
    private void onToggleContrast() {
        Theme.toggleHighContrast();
    }

    @FXML
    private void onZoomIn() {
        Theme.zoom(1);
    }

    @FXML
    private void onZoomOut() {
        Theme.zoom(-1);
    }

    @FXML
    private void onFullScreen() {
        navigator.stage().setFullScreen(!navigator.stage().isFullScreen());
    }
}
