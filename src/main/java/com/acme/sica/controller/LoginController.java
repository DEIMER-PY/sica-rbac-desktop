package com.acme.sica.controller;

import com.acme.sica.config.AppConfig;
import com.acme.sica.config.AppContext;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.List;

public class LoginController {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    /** Credenciales de los usuarios de ejemplo de data.sql (solo visibles con sica.ui.demo=true). */
    private record Demo(String rol, String quien, String hace, Ikon icono, String email, String password) {
    }

    private static final List<Demo> DEMOS = List.of(
            new Demo("Superusuario", "Admin", "Acceso total y permisos", Feather.KEY,
                    "admin@acme.com", "Admin2026*"),
            new Demo("Supervisor", "Sofía", "Reportes y evacuación", Feather.EYE,
                    "supervisor@acme.com", "Super2026*"),
            new Demo("Guarda", "Portería", "Ingresos y salidas", Feather.LOG_IN,
                    "guarda@acme.com", "Guarda2026*"),
            new Demo("Funcionario", "NovaTech", "Aprueba a sus visitantes", Feather.BRIEFCASE,
                    "funcionario@acme.com", "Func2026*"),
            new Demo("Funcionario", "Andina Data", "Otra empresa: cada una ve solo lo suyo", Feather.BRIEFCASE,
                    "funcionaria2@acme.com", "Func2026*"));

    private final AppContext context;
    private final Navigator navigator;
    private MediaPlayer reproductor;

    @FXML private StackPane hero;
    @FXML private StackPane videoSlot;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisible;
    @FXML private ToggleButton verPassword;
    @FXML private Label mayusAviso;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;
    @FXML private ProgressBar progress;
    @FXML private VBox demoBox;
    @FXML private GridPane demoChips;
    @FXML private Label dbStatus;
    @FXML private HBox acceso;
    @FXML private Label estadoAcceso;
    @FXML private javafx.scene.control.CheckBox recordar;
    private static final java.util.prefs.Preferences PREFS =
            java.util.prefs.Preferences.userNodeForPackage(LoginController.class);
    private static final List<String> ESTADOS = List.of("escribiendo", "verificando", "denegado", "concedido");

    public LoginController(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        boolean demo = AppConfig.get().boolValue("sica.ui.demo", true);
        demoBox.setVisible(demo);
        demoBox.setManaged(demo);
        for (int i = 0; i < DEMOS.size(); i++) {
            boolean ultimaSola = i == DEMOS.size() - 1 && i % 2 == 0;
            demoChips.add(fichaDemo(DEMOS.get(i)), i % 2, i / 2, ultimaSola ? 2 : 1, 1);
        }
        configurarContrasena();
        configurarLuz();
        String guardado = PREFS.get("correo", "");
        recordar.setSelected(!guardado.isEmpty());
        emailField.setText(guardado);
        Platform.runLater(() -> (guardado.isEmpty() ? emailField : passwordField).requestFocus());
        Rectangle recorte = new Rectangle();
        recorte.widthProperty().bind(hero.widthProperty());
        recorte.heightProperty().bind(hero.heightProperty());
        hero.setClip(recorte);
        iniciarVideo();
        verificarConexion();
    }

    /** Ficha de rol: ícono, rol, a quién representa y qué verá. Un clic entra con esas credenciales. */
    private Button fichaDemo(Demo d) {
        StackPane icono = new StackPane(new FontIcon(d.icono()));
        icono.getStyleClass().add("rol-icono");
        Label rol = new Label(d.rol());
        rol.getStyleClass().add("rol-nombre");
        rol.setMinWidth(Label.USE_PREF_SIZE);
        Label quien = new Label(d.quien());
        quien.getStyleClass().add("rol-quien");
        HBox titulo = new HBox(6, rol, quien);
        titulo.setAlignment(Pos.BASELINE_LEFT);
        Label hace = new Label(d.hace());
        hace.getStyleClass().add("rol-hace");
        hace.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        VBox textos = new VBox(2, titulo, hace);
        textos.setMinWidth(0);
        HBox.setHgrow(textos, Priority.ALWAYS);
        HBox contenido = new HBox(10, icono, textos);
        contenido.setAlignment(Pos.CENTER_LEFT);
        Button ficha = new Button(null, contenido);
        ficha.getStyleClass().add("rol-ficha");
        ficha.setMaxWidth(Double.MAX_VALUE);
        ficha.setAccessibleText("Entrar como " + d.rol() + " " + d.quien() + ": " + d.hace());
        ficha.setOnAction(e -> {
            emailField.setText(d.email());
            passwordField.setText(d.password());
            onLogin();
        });
        return ficha;
    }

    /** Ver/ocultar contraseña y aviso de Bloq Mayús. */
    private void configurarContrasena() {
        passwordVisible.textProperty().bindBidirectional(passwordField.textProperty());
        passwordVisible.promptTextProperty().bind(passwordField.promptTextProperty());
        verPassword.selectedProperty().addListener((o, a, ver) -> {
            passwordVisible.setVisible(ver);
            passwordVisible.setManaged(ver);
            passwordField.setVisible(!ver);
            passwordField.setManaged(!ver);
            ((FontIcon) verPassword.getGraphic()).setIconCode(ver ? Feather.EYE_OFF : Feather.EYE);
            TextField activo = ver ? passwordVisible : passwordField;
            activo.requestFocus();
            activo.end();
        });
        for (TextField campo : List.of(passwordField, passwordVisible)) {
            campo.addEventFilter(KeyEvent.KEY_RELEASED, e -> {
                try {
                    boolean mayus = java.awt.Toolkit.getDefaultToolkit().getLockingKeyState(java.awt.event.KeyEvent.VK_CAPS_LOCK);
                    mayusAviso.setVisible(mayus);
                    mayusAviso.setManaged(mayus);
                } catch (UnsupportedOperationException ignored) {
                    // el sistema no informa el estado de Bloq Mayús: no se muestra el aviso
                }
                if (e.getCode() != KeyCode.ENTER) {
                    ocultarError();
                }
            });
        }
    }

    /**
     * Video de fondo opcional ({@code /media/login.mp4}, H.264 sin audio). Si no existe o no se puede reproducir,
     * se queda el degradado: el login nunca depende del video. Se desactiva con {@code sica.ui.video=false}.
     */
    private void iniciarVideo() {
        URL url = LoginController.class.getResource("/media/login.mp4");
        if (url == null || !AppConfig.get().boolValue("sica.ui.video", true)) {
            return;
        }
        try {
            reproductor = new MediaPlayer(new Media(url.toExternalForm()));
            reproductor.setMute(true);
            reproductor.setCycleCount(MediaPlayer.INDEFINITE);
            reproductor.setOnError(() -> {
                log.warn("No se pudo reproducir el video del login: {}", reproductor.getError());
                detenerVideo();
            });
            MediaView vista = new MediaView(reproductor);
            vista.setPreserveRatio(true);
            vista.setSmooth(true);
            vista.setOpacity(0);
            // «cover»: llena el panel recortando lo que sobre, sin deformar
            Runnable ajustar = () -> {
                if (reproductor == null) {
                    return;
                }
                Media m = reproductor.getMedia();
                if (m.getWidth() <= 0 || m.getHeight() <= 0) {
                    return;
                }
                double escala = Math.max(hero.getWidth() / m.getWidth(), hero.getHeight() / m.getHeight());
                vista.setFitWidth(m.getWidth() * escala);
                vista.setFitHeight(m.getHeight() * escala);
            };
            hero.widthProperty().addListener((o, a, b) -> ajustar.run());
            hero.heightProperty().addListener((o, a, b) -> ajustar.run());
            reproductor.setOnReady(() -> {
                ajustar.run();
                FadeTransition f = new FadeTransition(Duration.millis(900), vista);
                f.setToValue(1);
                f.play();
            });
            videoSlot.getChildren().setAll(vista);
            reproductor.play();
            // al salir del login se libera el decodificador
            hero.sceneProperty().addListener((o, a, escena) -> {
                if (escena == null) {
                    detenerVideo();
                }
            });
        } catch (RuntimeException e) {
            log.warn("Video del login no disponible: {}", e.getMessage());
            detenerVideo();
        }
    }

    private void detenerVideo() {
        if (reproductor != null) {
            reproductor.dispose();
            reproductor = null;
        }
        videoSlot.getChildren().clear();
    }

    /** La luz sigue el foco y el texto: escribiendo mientras se llena el formulario, reposo si se deja. */
    private void configurarLuz() {
        Runnable segunFoco = () -> {
            boolean enCampo = emailField.isFocused() || passwordField.isFocused() || passwordVisible.isFocused();
            boolean hayTexto = !emailField.getText().isBlank() || !passwordField.getText().isEmpty();
            if (!acceso.getStyleClass().contains("verificando") && !acceso.getStyleClass().contains("concedido")
                    && !acceso.getStyleClass().contains("denegado")) {
                estado(enCampo || hayTexto ? "escribiendo" : null,
                        enCampo || hayTexto ? "Escribiendo credenciales" : "Listo para ingresar");
            }
        };
        for (TextField c : List.of(emailField, passwordField, passwordVisible)) {
            c.focusedProperty().addListener((o, a, b) -> segunFoco.run());
            c.textProperty().addListener((o, a, b) -> {
                if (acceso.getStyleClass().contains("denegado")) {
                    estado(null, "Listo para ingresar");
                }
                segunFoco.run();
            });
        }
    }

    /** Cambia la luz de la tarjeta (null = reposo) y el texto de estado que la acompaña. */
    private void estado(String clase, String texto) {
        acceso.getStyleClass().removeAll(ESTADOS);
        if (clase != null) {
            acceso.getStyleClass().add(clase);
        }
        estadoAcceso.setText(texto);
    }

    private void verificarConexion() {
        dbStatus.setText("Conectando a la base de datos…");
        Fx.async(() -> context.authService().baseDeDatosDisponible(),
                ok -> dbStatus.setText(ok ? "● Base de datos conectada" : "● Base de datos sin datos iniciales"),
                err -> dbStatus.setText("● Sin conexión a la base de datos"));
    }

    @FXML
    private void onLogin() {
        ocultarError();
        String email = emailField.getText();
        String pass = passwordField.getText();
        boolean sinCorreo = email == null || email.isBlank();
        if (sinCorreo || pass == null || pass.isBlank()) {
            mostrarError(sinCorreo ? "Escriba su correo para continuar." : "Escriba su contraseña.");
            estado("denegado", "Faltan datos");
            (sinCorreo ? emailField : passwordField).requestFocus();
            return;
        }
        ocupado(true);
        estado("verificando", "Verificando credenciales…");
        Fx.async(() -> context.authService().login(email, pass),
                usuario -> {
                    if (recordar.isSelected()) {
                        PREFS.put("correo", email.trim());
                    } else {
                        PREFS.remove("correo");
                    }
                    estado("concedido", "Acceso concedido: bienvenido, " + usuario.nombre().split(" ")[0]);
                    javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(
                            Duration.millis(Theme.movimientoReducido() ? 0 : 450));
                    p.setOnFinished(e -> navigator.showShell());
                    p.play();
                },
                err -> {
                    ocupado(false);
                    passwordField.clear();   // antes de marcar «denegado»: borrar la clave cuenta como edición
                    mostrarError(Fx.mensaje(err));
                    sacudir();
                    passwordField.requestFocus();
                    estado("denegado", "Acceso denegado");
                });
    }

    private void ocupado(boolean b) {
        loginButton.setDisable(b);
        loginButton.setText(b ? "Verificando…" : "Ingresar");
        demoChips.setDisable(b);
        progress.setVisible(b);
        progress.setManaged(b);
        progress.setProgress(b ? ProgressBar.INDETERMINATE_PROGRESS : 0);
    }

    private void mostrarError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void ocultarError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void sacudir() {
        TranslateTransition t = new TranslateTransition(Duration.millis(60), loginButton.getParent().getParent());
        t.setFromX(0);
        t.setByX(8);
        t.setCycleCount(6);
        t.setAutoReverse(true);
        t.play();
    }

    @FXML
    private void onToggleTheme() {
        Theme.toggleDark();
    }

    @FXML
    private void onToggleContrast() {
        Theme.toggleHighContrast();
    }
}
