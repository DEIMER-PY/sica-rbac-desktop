package com.acme.sica.tools;

import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import com.acme.sica.view.View;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Herramienta de desarrollo: abre la aplicación real, inicia sesión y guarda una captura PNG de cada vista
 * en target/screens. Uso: ScreenshotTour email password [VISTA ...]
 */
public final class ScreenshotTour {

    public static void main(String[] args) throws Exception {
        String email = args[0];
        String pass = args[1];
        List<String> vistas = new ArrayList<>(List.of(args).subList(2, args.length));
        // -Dtour.salida=carpeta permite correr varios recorridos a la vez (p. ej. dos puestos)
        Path out = Files.createDirectories(Path.of(System.getProperty("tour.salida", "target/screens")));

        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();

        AppContext ctx = new AppContext(DataSourceProvider.get());
        ctx.eventPoller().start();   // igual que SicaApp: escucha eventos de otros equipos
        Stage[] stage = new Stage[1];
        Navigator[] nav = new Navigator[1];
        // -Dtour.tema=dark|light captura en ese tema y al final deja la preferencia del usuario como estaba
        String tema = System.getProperty("tour.tema");
        boolean[] cambiado = {false};
        // -Dtour.contraste=true captura en alto contraste y al final lo deja como estaba
        boolean contraste = Boolean.getBoolean("tour.contraste");
        boolean[] contrasteCambiado = {false};
        String[] perfilOriginal = new String[1];
        runFx(() -> {
            Theme.applyInitial();
            perfilOriginal[0] = Theme.activo().nombre();
            if (tema != null && tema.equals("dark") != Theme.darkProperty().get()) {
                Theme.toggleDark();
                cambiado[0] = true;
            }
            if (contraste && !Theme.highContrastProperty().get()) {
                Theme.toggleHighContrast();
                contrasteCambiado[0] = true;
            }
            stage[0] = new Stage();
            stage[0].setWidth(Integer.getInteger("tour.ancho", 1366));
            stage[0].setHeight(Integer.getInteger("tour.alto", 820));
            nav[0] = new Navigator(stage[0], ctx);
            nav[0].showLogin();
            stage[0].show();
        });
        Thread.sleep(1500);
        snap(stage[0], out.resolve("00-login.png"));
        if (Boolean.getBoolean("tour.loginFallido")) {   // estado «Acceso denegado» de la tarjeta
            runFx(() -> {
                javafx.scene.Parent raiz = stage[0].getScene().getRoot();
                ((javafx.scene.control.TextField) raiz.lookup(".campo-icono .text-field")).setText(email);
                ((javafx.scene.control.PasswordField) raiz.lookup(".password-field")).setText("clave-incorrecta");
                raiz.lookupAll(".login-boton").forEach(b -> ((javafx.scene.control.Button) b).fire());
            });
            Thread.sleep(2500);
            snap(stage[0], out.resolve("00-login-denegado.png"));
        }

        ctx.authService().login(email, pass);
        runFx(() -> nav[0].showShell());
        Thread.sleep(2500);
        snap(stage[0], out.resolve("01-inicio.png"));

        int i = 2;
        for (String v : vistas) {
            if (v.startsWith("TECLA:")) {   // dispara un atajo (p. ej. TECLA:Ctrl+K) y captura la pantalla real
                String combo = v.substring(6);
                runFx(() -> stage[0].getScene().getAccelerators().entrySet().stream()
                        .filter(e -> e.getKey().getDisplayText().equalsIgnoreCase(combo))
                        .findFirst().ifPresent(e -> e.getValue().run()));
                Thread.sleep(1200);
                // Solo ventanas de la propia app (snapshot de JavaFX): nunca se captura el escritorio
                javafx.stage.Window[] encima = new javafx.stage.Window[1];
                runFx(() -> encima[0] = javafx.stage.Window.getWindows().stream()
                        .filter(w -> w != stage[0] && w.isShowing() && w.getScene() != null)
                        .reduce((a, b) -> b).orElse(stage[0]));
                snap(encima[0], out.resolve(String.format("%02d-tecla.png", i++)));
                runFx(() -> { if (encima[0] != stage[0]) { encima[0].hide(); } });
                continue;
            }
            if (v.startsWith("CLIC:")) {   // pulsa el botón con ese texto (primero dentro de un diálogo abierto)
                String texto = v.substring(5);
                // sin esperar: el botón puede abrir un diálogo modal (bucle de eventos anidado)
                Platform.runLater(() -> {
                    javafx.scene.Parent raiz = stage[0].getScene().getRoot();
                    java.util.List<javafx.scene.control.ButtonBase> botones = raiz.lookupAll("*").stream()
                            .filter(n -> n instanceof javafx.scene.control.ButtonBase bb && texto.equals(bb.getText())
                                    && bb.isVisible() && !bb.isDisabled())
                            .map(n -> (javafx.scene.control.ButtonBase) n).toList();
                    botones.stream().filter(bb -> dentroDeDialogo(bb)).findFirst()
                            .or(() -> botones.stream().findFirst()).ifPresent(javafx.scene.control.ButtonBase::fire);
                });
                Thread.sleep(1600);
                snap(stage[0], out.resolve(String.format("%02d-clic.png", i++)));
                continue;
            }
            if (v.startsWith("ESCRIBIR:")) {   // escribe en el primer campo de texto visible del módulo
                String texto = v.substring(9);
                runFx(() -> stage[0].getScene().getRoot().lookupAll(".content-area .text-field").stream()
                        .filter(javafx.scene.Node::isVisible)
                        .filter(n -> !(n.getParent() instanceof javafx.scene.control.DatePicker)).findFirst()
                        .ifPresent(n -> ((javafx.scene.control.TextField) n).setText(texto)));
                Thread.sleep(800);
                snap(stage[0], out.resolve(String.format("%02d-escribir.png", i++)));
                continue;
            }
            if (v.startsWith("PESTAÑA:")) {   // elige la pestaña con ese texto en el módulo actual
                String texto = v.substring(8);
                runFx(() -> stage[0].getScene().getRoot().lookupAll(".tab-pane").forEach(n -> {
                    javafx.scene.control.TabPane tp = (javafx.scene.control.TabPane) n;
                    tp.getTabs().stream().filter(tb -> texto.equals(tb.getText())).findFirst()
                            .ifPresent(tb -> tp.getSelectionModel().select(tb));
                }));
                Thread.sleep(1500);
                snap(stage[0], out.resolve(String.format("%02d-pestana.png", i++)));
                continue;
            }
            if (v.startsWith("FILA:")) {   // selecciona la fila n (desde 0) de la primera tabla visible del módulo
                int n = Integer.parseInt(v.substring(5));
                runFx(() -> stage[0].getScene().getRoot().lookupAll(".content-area .table-view").stream()
                        .filter(javafx.scene.Node::isVisible).findFirst()
                        .ifPresent(t -> ((javafx.scene.control.TableView<?>) t).getSelectionModel().select(n)));
                Thread.sleep(900);
                snap(stage[0], out.resolve(String.format("%02d-fila.png", i++)));
                continue;
            }
            if (v.startsWith("DESPLAZAR:")) {   // mueve el desplazamiento del módulo (0 = arriba, 1 = abajo)
                double pos = Double.parseDouble(v.substring(10));
                runFx(() -> stage[0].getScene().getRoot().lookupAll(".content-area .scroll-pane").stream()
                        .filter(javafx.scene.Node::isVisible).findFirst()
                        .ifPresent(n -> ((javafx.scene.control.ScrollPane) n).setVvalue(pos)));
                Thread.sleep(800);
                snap(stage[0], out.resolve(String.format("%02d-desplazar.png", i++)));
                continue;
            }
            if (v.equals("DESPLEGAR")) {   // abre el primer ComboBox del módulo, elige su 2.º elemento y captura el desplegable
                javafx.scene.control.ComboBox<?>[] combo = new javafx.scene.control.ComboBox<?>[1];
                runFx(() -> stage[0].getScene().getRoot().lookupAll(".content-area .combo-box").stream()
                        .filter(javafx.scene.Node::isVisible).findFirst()
                        .ifPresent(n -> {
                            combo[0] = (javafx.scene.control.ComboBox<?>) n;
                            combo[0].show();
                            if (combo[0].getItems().size() > 1) {
                                combo[0].getSelectionModel().select(1);
                                combo[0].show();
                            }
                        }));
                Thread.sleep(1000);
                javafx.stage.Window[] popup = new javafx.stage.Window[1];
                runFx(() -> popup[0] = javafx.stage.Window.getWindows().stream()
                        .filter(w -> w != stage[0] && w.isShowing() && w.getScene() != null)
                        .reduce((a, b) -> b).orElse(null));
                snap(stage[0], out.resolve(String.format("%02d-desplegar.png", i++)));
                if (popup[0] != null) {
                    snap(popup[0], out.resolve(String.format("%02d-desplegable.png", i++)));
                }
                runFx(() -> { if (combo[0] != null) { combo[0].hide(); } });
                continue;
            }
            if (v.startsWith("PERFIL:")) {   // activa un perfil de apariencia; al final se vuelve al del usuario
                String nombre = v.substring(7);
                runFx(() -> Theme.perfiles().stream().filter(p -> p.nombre().equals(nombre)).findFirst()
                        .ifPresent(Theme::activar));
                Thread.sleep(1200);
                snap(stage[0], out.resolve(String.format("%02d-perfil-%s.png", i++,
                        nombre.toLowerCase().replaceAll("[^a-z0-9]+", "-"))));
                continue;
            }
            if (v.equals("DEMO:error")) {   // diálogo de error inesperado, para revisar su diseño
                Platform.runLater(() -> com.acme.sica.view.Fx.error(new IllegalStateException("Prueba de diseño del diálogo")));
                Thread.sleep(1200);
                snap(stage[0], out.resolve(String.format("%02d-error.png", i++)));
                continue;
            }
            if (v.startsWith("ESPERAR:")) {   // deja correr el poller para ver eventos de otros equipos
                Thread.sleep(Long.parseLong(v.substring(8)) * 1000);
                snap(stage[0], out.resolve(String.format("%02d-tras-espera.png", i++)));
                continue;
            }
            View view = View.valueOf(v);
            runFx(() -> nav[0].go(view));
            Thread.sleep(2500);
            snap(stage[0], out.resolve(String.format("%02d-%s.png", i++, v.toLowerCase())));
        }
        // si el tour dio una alarma de prueba, la cierra para no dejar una evacuación abierta en la base
        ctx.reporteService().evacuacionEnCurso()
                .ifPresent(e -> ctx.reporteService().finalizarEvacuacion(e.simulacro(), 0, 0, 0));
        ctx.authService().logout();
        runFx(() -> Theme.perfiles().stream().filter(p -> p.nombre().equals(perfilOriginal[0])).findFirst()
                .ifPresent(Theme::activar));
        if (cambiado[0]) {
            runFx(Theme::toggleDark);
        }
        if (contrasteCambiado[0]) {
            runFx(Theme::toggleHighContrast);
        }
        Platform.exit();
        System.exit(0);
    }

    private static boolean dentroDeDialogo(javafx.scene.Node n) {
        for (javafx.scene.Node p = n; p != null; p = p.getParent()) {
            if (p.getStyleClass().contains("dialogo")) {
                return true;
            }
        }
        return false;
    }

    private static void runFx(Runnable r) throws InterruptedException {
        CountDownLatch l = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                r.run();
            } finally {
                l.countDown();
            }
        });
        l.await();
    }

    private static void snap(javafx.stage.Window stage, Path file) throws Exception {
        WritableImage[] img = new WritableImage[1];
        runFx(() -> img[0] = stage.getScene().snapshot(null));
        ImageIO.write(SwingFXUtils.fromFXImage(img[0], null), "png", new File(file.toString()));
        System.out.println("captura: " + file);
    }
}
