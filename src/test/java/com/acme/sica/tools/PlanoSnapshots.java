package com.acme.sica.tools;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Theme;
import com.acme.sica.view.plano.EstadoPlano;
import com.acme.sica.view.plano.PlanoComplejo;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Herramienta de desarrollo: dibuja el plano con datos de ejemplo y guarda capturas (solo de esta ventana) en
 * target/screens: estado normal, un ingreso a mitad de recorrido y el modo evacuación. Uso: PlanoSnapshots [dark]
 */
public final class PlanoSnapshots {

    private static final List<Empresa> EMPRESAS = List.of(new Empresa(1, "NovaTech Solutions", "Laura Gómez"),
            new Empresa(2, "Andina Data S.A.S.", "Carlos Pérez"), new Empresa(3, "Caribe Logistics", null),
            new Empresa(4, "BioAcme Labs", null), new Empresa(5, "Quantum Legal", null));

    private PlanoSnapshots() {
    }

    private static Visita v(int id, int empresa, String nombre) {
        return Visita.builder().id(id).personaId(id).personaNombre(nombre).estado(EstadoVisita.DENTRO)
                .tipoPersona(TipoPersona.TRABAJADOR).fechaEntrada(LocalDateTime.now().minusHours(id))
                .empresaDestino(empresa, null).build();
    }

    public static void main(String[] args) throws Exception {
        boolean oscuro = args.length > 0 && args[0].equals("dark");
        Path dir = Files.createDirectories(Path.of("target/screens"));
        Platform.startup(() -> {
            Stage stage = new Stage();
            PlanoComplejo plano = new PlanoComplejo();
            StackPane raiz = new StackPane(plano);
            raiz.setStyle("-fx-padding: 20; -fx-background-color: -color-bg-default;");
            Scene scene = new Scene(raiz, 1200, 760);
            Theme.applyInitial();
            boolean cambiarTema = oscuro != Theme.darkProperty().get();
            if (cambiarTema) {
                Theme.toggleDark();
            }
            Theme.style(scene);
            stage.setScene(scene);
            stage.show();

            List<Visita> antes = List.of(v(1, 1, "Ana Martínez"), v(2, 1, "Jorge Ramírez"), v(3, 4, "Lucía Fernández"));
            List<Visita> pendiente = List.of(Visita.builder().id(90).personaId(90).estado(EstadoVisita.PENDIENTE).empresaDestino(2, null).build());
            plano.actualizar(EstadoPlano.de(EMPRESAS, antes, pendiente));

            String sufijo = oscuro ? "-oscuro" : "";
            pausa(0.8, () -> {
                snap(plano, dir.resolve("plano" + sufijo + ".png"));
                List<Visita> despues = new java.util.ArrayList<>(antes);
                despues.add(v(4, 3, "Valentina Ruiz"));
                plano.actualizar(EstadoPlano.de(EMPRESAS, despues, pendiente));
                pausa(1.3, () -> {
                    snap(plano, dir.resolve("plano-ingreso" + sufijo + ".png"));
                    plano.setEvacuacion(true);
                    pausa(0.6, () -> {
                        snap(plano, dir.resolve("plano-evacuacion" + sufijo + ".png"));
                        if (cambiarTema) {
                            Theme.toggleDark(); // deja la preferencia del usuario como estaba
                        }
                        Platform.exit();
                    });
                });
            });
        });
    }

    private static void pausa(double s, Runnable r) {
        PauseTransition p = new PauseTransition(Duration.seconds(s));
        p.setOnFinished(e -> r.run());
        p.play();
    }

    private static void snap(javafx.scene.Node n, Path destino) {
        try {
            ImageIO.write(SwingFXUtils.fromFXImage(n.getScene().getRoot().snapshot(null, null), null), "png", destino.toFile());
            System.out.println("captura " + destino);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
