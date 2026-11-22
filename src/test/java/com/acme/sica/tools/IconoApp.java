package com.acme.sica.tools;

import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import javax.imageio.ImageIO;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

/**
 * Herramienta de desarrollo: dibuja el logotipo de SICA (la barrera de portería que forma la S, el mismo trazo de
 * login.fxml y shell.fxml) sobre el degradado del acento por defecto y guarda PNG de 16 a 1024 px en target/icono.
 * Con esos PNG, scripts/iconos.py arma packaging/sica.ico, packaging/sica.icns y images/sica-icon.png.
 */
public final class IconoApp {

    private static final String TRAZO = "M5 3.5 V19 M3.2 3.5 H10.8 M5 8.2 L17.8 10.4 M5 13 L17.8 16.4";
    private static final int[] TAMANOS = {16, 24, 32, 48, 64, 128, 256, 512, 1024};

    public static void main(String[] args) throws Exception {
        Path out = Files.createDirectories(Path.of("target", "icono"));
        CountDownLatch listo = new CountDownLatch(1);
        Platform.startup(listo::countDown);
        listo.await();
        CountDownLatch fin = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                for (int t : TAMANOS) {
                    SnapshotParameters p = new SnapshotParameters();
                    p.setFill(Color.TRANSPARENT);
                    Group g = icono(t);
                    new Scene(g, t, t, Color.TRANSPARENT);
                    ImageIO.write(SwingFXUtils.fromFXImage(g.snapshot(p, null), null), "png",
                            new File(out.resolve("sica-" + t + ".png").toString()));
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                fin.countDown();
            }
        });
        fin.await();
        System.out.println("PNG en " + out.toAbsolutePath());
        Platform.exit();
    }

    /** Cuadro redondeado con degradado y el trazo centrado, en una caja de t × t px. */
    private static Group icono(int t) {
        double margen = t <= 32 ? Math.max(0.5, t * 0.03) : t * 0.06;   // en tamaños grandes deja aire como los íconos del sistema
        double lado = t - 2 * margen;
        Rectangle fondo = new Rectangle(margen, margen, lado, lado);
        fondo.setArcWidth(lado * 0.45);
        fondo.setArcHeight(lado * 0.45);
        fondo.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#32fab8")), new Stop(0.55, Color.web("#05e197")), new Stop(1, Color.web("#04a56f"))));
        SVGPath trazo = new SVGPath();
        trazo.setContent(TRAZO);
        trazo.setFill(Color.TRANSPARENT);
        trazo.setStroke(Color.web("#141414"));
        trazo.setStrokeLineCap(StrokeLineCap.ROUND);
        trazo.setStrokeLineJoin(StrokeLineJoin.ROUND);
        // el trazo ocupa ~15 × 16 unidades: se escala para llenar ~52 % del cuadro, como en la app
        double escala = lado * 0.52 / 16;
        trazo.setStrokeWidth(t <= 24 ? 2.9 : 2.5);
        trazo.setScaleX(escala);
        trazo.setScaleY(escala);
        Group dibujo = new Group(trazo);
        var b = trazo.getBoundsInLocal();
        double cx = (b.getMinX() + b.getMaxX()) / 2;
        double cy = (b.getMinY() + b.getMaxY()) / 2;
        trazo.setTranslateX(t / 2.0 - cx);
        trazo.setTranslateY(t / 2.0 - cy);
        Rectangle caja = new Rectangle(0, 0, t, t);
        caja.setFill(Color.TRANSPARENT);
        return new Group(caja, fondo, dibujo);
    }
}
