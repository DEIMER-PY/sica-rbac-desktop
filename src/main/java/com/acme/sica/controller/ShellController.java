package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import com.acme.sica.view.View;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.controlsfx.control.Notifications;
import org.kordamp.ikonli.javafx.FontIcon;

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
    @FXML private StackPane contentArea;
    @FXML private Label pageTitle;
    @FXML private Label userName;
    @FXML private Label userRole;
    @FXML private Label liveIndicator;
    @FXML private FontIcon liveDot;
    @FXML private Button bellButton;

    public ShellController(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        Usuario u = context.session().usuario().orElseThrow();
        userName.setText(u.nombre());
        userRole.setText(u.rolNombre() + (u.empresaNombre() != null ? " · " + u.empresaNombre() : ""));
        navigator.setContentArea(contentArea);
        construirMenu();
        animarIndicadorEnVivo();
        suscribirNotificaciones(u);
        actualizarCampana();

        navigator.currentProperty().addListener((o, a, v) -> {
            if (v != null) {
                pageTitle.setText(v.titulo());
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
            Label l = new Label(seccion.toUpperCase());
            l.getStyleClass().add("section-label");
            navBox.getChildren().add(l);
            vistas.forEach(v -> {
                ToggleButton b = new ToggleButton(v.titulo(), new FontIcon(v.icono()));
                b.getStyleClass().add("nav-button");
                b.setMaxWidth(Double.MAX_VALUE);
                b.setToggleGroup(group);
                b.setAccessibleText("Abrir " + v.titulo());
                if (atajo[0] <= 9) {
                    b.setTooltip(new Tooltip("Ctrl+" + atajo[0]));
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
