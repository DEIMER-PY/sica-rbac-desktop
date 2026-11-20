package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.view.CommandPalette;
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
import org.controlsfx.control.Notifications;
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
    @FXML private Label pageSection;
    @FXML private Label dbEstado;
    @FXML private Label dbDetalle;
    @FXML private FontIcon dbDot;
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
            Label l = new Label(seccion);
            l.getStyleClass().addAll("section-label", "solo-expandido");
            navBox.getChildren().add(l);
            vistas.forEach(v -> {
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
                navBox.getChildren().add(b);
            });
        });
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
                        notificar("Nueva solicitud de ingreso",
                                e.detalle("persona").orElse("Un visitante") + " espera aprobación en portería.", true);
                        actualizarCampana();
                    })));
        }
        if (esPorteria) {
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.APROBACION_VISITA, AuditActions.RECHAZO_VISITA),
                    e -> Fx.ui(() -> notificar(
                            e.is(AuditActions.APROBACION_VISITA) ? "Ingreso APROBADO" : "Ingreso RECHAZADO",
                            e.detalle("persona").orElse("Visitante") + (e.is(AuditActions.APROBACION_VISITA)
                                    ? " puede ingresar. Confirme el check-in en Portería."
                                    : " no fue autorizado por su anfitrión."),
                            e.is(AuditActions.APROBACION_VISITA)))));
            subs.add(EventBus.get().subscribe(
                    e -> e.is(AuditActions.CAMBIO_ESTADO_ACCESO),
                    e -> Fx.ui(() -> notificar("Cambio en restricción de acceso",
                            "Se actualizó el estado de acceso de una persona (registro #" + e.registroId() + ").", false))));
        }
        subs.add(EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Fx.ui(this::actualizarCampana)));
    }

    private static boolean paraMiEmpresa(DomainEvent e, Usuario u) {
        return u.empresaId() == null || e.detalleInt("empresa_destino_id").map(id -> Objects.equals(id, u.empresaId())).orElse(false);
    }

    private void notificar(String titulo, String texto, boolean positivo) {
        Notifications n = Notifications.create().title(titulo).text(texto)
                .owner(navigator.stage()).hideAfter(Duration.seconds(6));
        if (positivo) {
            n.showInformation();
        } else {
            n.showWarning();
        }
        try {
            java.awt.Toolkit.getDefaultToolkit().beep();   // aviso sonoro para quien no está mirando la pantalla
        } catch (Throwable ignored) {
            // entorno sin sonido / headless
        }
    }

    private void actualizarCampana() {
        if (!context.session().puede(Permiso.VER_VISITAS)) {
            bellButton.setVisible(false);
            bellButton.setManaged(false);
            return;
        }
        Fx.async(() -> context.accesoService().pendientes().size(), n -> {
            bellButton.setText(n > 0 ? String.valueOf(n) : "");
            bellButton.getStyleClass().removeAll("danger");
            if (n > 0) {
                bellButton.getStyleClass().add("danger");
            }
        }, err -> { });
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
        lista.add(new CommandPalette.Comando("Cambiar tema claro u oscuro", "Accesibilidad", Material2AL.BRIGHTNESS_6, "Ctrl+T", Theme::toggleDark));
        lista.add(new CommandPalette.Comando("Alto contraste", "Accesibilidad", Material2AL.BRIGHTNESS_MEDIUM, null, Theme::toggleHighContrast));
        lista.add(new CommandPalette.Comando("Aumentar texto", "Accesibilidad", Material2AL.ADD, "Ctrl++", this::onZoomIn));
        lista.add(new CommandPalette.Comando("Reducir texto", "Accesibilidad", Material2MZ.REMOVE, "Ctrl+-", this::onZoomOut));
        lista.add(new CommandPalette.Comando("Pantalla completa", "Accesibilidad", Material2AL.FULLSCREEN, "F11", this::onFullScreen));
        lista.add(new CommandPalette.Comando("Cerrar sesión", "Sesión", Material2MZ.POWER_SETTINGS_NEW, "Ctrl+L", this::onLogout));
        return lista;
    }

    private static final double MENU_ANCHO = 284;
    private static final double MENU_COMPACTO = 76;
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
        Runnable textos = () -> sidebar.lookupAll(".solo-expandido").forEach(n -> {
            n.setVisible(!compacto);
            n.setManaged(!compacto);
        });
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
        dbEstado.setText(ok ? "Base de datos en línea" : "Sin conexión a la base de datos");
        dbDetalle.setText(ok ? "Respuesta en " + ms + " ms" : "Se reintenta cada 20 s");
        dbDot.getStyleClass().setAll("ikonli-font-icon", ok ? "status-ok" : "status-error");
    }

    private void limpiarAtajos() {
        if (contentArea.getScene() != null) {
            contentArea.getScene().getAccelerators().clear();
        }
    }

    @FXML
    private void onBell() {
        if (context.session().puede(Permiso.APROBAR_VISITA)) {
            navigator.go(View.SOLICITUDES);
        } else if (context.session().puede(Permiso.REGISTRAR_VISITA)) {
            navigator.go(View.PORTERIA);
        }
    }

    @FXML
    private void onLogout() {
        if (sondeoBd != null) {
            sondeoBd.stop();
        }
        subs.forEach(EventBus.Subscription::close);
        subs.clear();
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
