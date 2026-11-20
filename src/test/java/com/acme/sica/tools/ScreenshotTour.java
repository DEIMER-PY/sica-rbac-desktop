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
        Path out = Files.createDirectories(Path.of("target", "screens"));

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
        runFx(() -> {
            Theme.applyInitial();
            if (tema != null && tema.equals("dark") != Theme.darkProperty().get()) {
                Theme.toggleDark();
                cambiado[0] = true;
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
        ctx.authService().logout();
        if (cambiado[0]) {
            runFx(Theme::toggleDark);
        }
        Platform.exit();
        System.exit(0);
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
