package com.acme.sica.controller;

import com.acme.sica.config.AppConfig;
import com.acme.sica.config.AppContext;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

public class LoginController {

    /** Credenciales de los usuarios de ejemplo de data.sql (solo visibles con sica.ui.demo=true). */
    private record Demo(String rol, String email, String password) {
    }

    private static final List<Demo> DEMOS = List.of(
            new Demo("Superusuario", "admin@acme.com", "Admin2026*"),
            new Demo("Supervisor", "supervisor@acme.com", "Super2026*"),
            new Demo("Guarda", "guarda@acme.com", "Guarda2026*"),
            new Demo("Funcionario NovaTech", "funcionario@acme.com", "Func2026*"),
            new Demo("Funcionario Andina", "funcionaria2@acme.com", "Func2026*"));

    private final AppContext context;
    private final Navigator navigator;

    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;
    @FXML private ProgressBar progress;
    @FXML private VBox demoBox;
    @FXML private FlowPane demoChips;
    @FXML private Label dbStatus;
    @FXML private com.acme.sica.view.plano.PlanoComplejo planoFondo;

    public LoginController(AppContext context, Navigator navigator) {
        this.context = context;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        boolean demo = AppConfig.get().boolValue("sica.ui.demo", true);
        demoBox.setVisible(demo);
        demoBox.setManaged(demo);
        DEMOS.forEach(d -> {
            Button chip = new Button(d.rol());
            chip.getStyleClass().addAll("demo-chip", "button-outlined");
            chip.setAccessibleText("Usar credenciales de " + d.rol());
            chip.setOnAction(e -> {
                emailField.setText(d.email());
                passwordField.setText(d.password());
                onLogin();
            });
            demoChips.getChildren().add(chip);
        });
        Platform.runLater(emailField::requestFocus);
        pintarPlanoFondo();
        verificarConexion();
    }

    /** Ilustración del complejo (sin datos reales: aún no hay sesión). */
    private void pintarPlanoFondo() {
        planoFondo.decorativo();
        javafx.scene.shape.Rectangle recorte = new javafx.scene.shape.Rectangle();
        javafx.scene.layout.Region hero = (javafx.scene.layout.Region) planoFondo.getParent();
        recorte.widthProperty().bind(hero.widthProperty());
        recorte.heightProperty().bind(hero.heightProperty());
        hero.setClip(recorte);
        java.util.List<com.acme.sica.model.Empresa> edificios = java.util.stream.IntStream.rangeClosed(1, 6)
                .mapToObj(i -> new com.acme.sica.model.Empresa(i, java.util.List.of("Torre Norte", "Torre Sur",
                        "Logística", "Laboratorios", "Oficinas", "Servicios").get(i - 1), null))
                .toList();
        planoFondo.actualizar(com.acme.sica.view.plano.EstadoPlano.de(edificios, java.util.List.of(), java.util.List.of()));
    }

    private void verificarConexion() {
        dbStatus.setText("Conectando a la base de datos…");
        Fx.async(() -> context.authService().baseDeDatosDisponible(),
                ok -> dbStatus.setText(ok ? "● Base de datos conectada" : "● Base de datos sin datos iniciales"),
                err -> dbStatus.setText("● Sin conexión a la base de datos (revise config.local.properties)"));
    }

    @FXML
    private void onLogin() {
        ocultarError();
        String email = emailField.getText();
        String pass = passwordField.getText();
        if (email == null || email.isBlank() || pass == null || pass.isBlank()) {
            mostrarError("Ingrese su correo y contraseña.");
            return;
        }
        ocupado(true);
        Fx.async(() -> context.authService().login(email, pass),
                usuario -> navigator.showShell(),
                err -> {
                    ocupado(false);
                    passwordField.clear();
                    mostrarError(Fx.mensaje(err));
                    sacudir();
                });
    }

    private void ocupado(boolean b) {
        loginButton.setDisable(b);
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
        TranslateTransition t = new TranslateTransition(Duration.millis(60), loginButton);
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
