package com.acme.sica.view;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.Optional;

/**
 * Diálogos modales dentro de la ventana (confirmar, informar, error): con el tema de SICA, el fondo atenuado,
 * el foco atrapado en el diálogo, Enter para la acción principal y Esc para cancelar.
 * Son síncronos para quien los llama (bucle de eventos anidado), igual que {@code Alert.showAndWait()}.
 */
public final class Dialogos {

    private static final StackPane CAPA = new StackPane();
    private static final Object CLAVE_ABIERTO = new Object();

    static {
        CAPA.getStyleClass().add("dialogo-velo");
        CAPA.setVisible(false);
        CAPA.setAlignment(Pos.CENTER);
    }

    private Dialogos() {
    }

    static StackPane capa() {
        CAPA.getChildren().clear();
        CAPA.setVisible(false);
        return CAPA;
    }

    /** Pregunta antes de una acción; {@code peligrosa} pinta el botón principal en rojo. */
    public static boolean confirmar(String titulo, String mensaje, String textoSi, boolean peligrosa) {
        return mostrar(peligrosa ? Feather.ALERT_TRIANGLE : Feather.HELP_CIRCLE, peligrosa ? "peligro" : "pregunta",
                titulo, mensaje, null, null, textoSi, "Cancelar", peligrosa, null, null).orElse(false);
    }

    /**
     * Pide un texto corto (p. ej. el motivo de un rechazo). Si es obligatorio, el botón principal
     * no se habilita hasta que se escriba algo. Devuelve vacío si se cancela.
     */
    public static Optional<String> pedirTexto(String titulo, String mensaje, String etiqueta, boolean obligatorio,
                                              String textoSi, boolean peligrosa) {
        TextArea campo = new TextArea();
        campo.setPrefRowCount(3);
        campo.setWrapText(true);
        campo.setPromptText(obligatorio ? "Obligatorio" : "Opcional");
        campo.setAccessibleText(etiqueta);
        Label l = new Label(etiqueta);
        l.setLabelFor(campo);
        l.getStyleClass().add("dialogo-etiqueta");
        VBox extra = new VBox(6, l, campo);
        // Enter confirma (Mayús+Enter hace salto de línea); Tab sale del campo
        campo.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && !e.isShiftDown()) {
                e.consume();
                if (!obligatorio || !campo.getText().isBlank()) {
                    CAPA.lookupAll(".button").stream().filter(n -> n instanceof Button b && b.isDefaultButton())
                            .findFirst().ifPresent(n -> ((Button) n).fire());
                }
            } else if (e.getCode() == KeyCode.TAB && !e.isShiftDown() && !e.isControlDown()) {
                e.consume();
                CAPA.lookupAll(".button").stream().findFirst().ifPresent(Node::requestFocus);
            }
        });
        Optional<Boolean> r = mostrar(peligrosa ? Feather.ALERT_TRIANGLE : Feather.EDIT_3, peligrosa ? "peligro" : "pregunta",
                titulo, mensaje, null, null, textoSi, "Cancelar", peligrosa, extra,
                obligatorio ? campo.textProperty().isEmpty().or(javafx.beans.binding.Bindings.createBooleanBinding(
                        () -> campo.getText().isBlank(), campo.textProperty())) : null);
        return r.orElse(false) ? Optional.of(campo.getText().trim()) : Optional.empty();
    }

    public static void info(String titulo, String mensaje) {
        mostrar(Feather.INFO, "pregunta", titulo, mensaje, null, null, "Entendido", null, false, null, null);
    }

    public static void error(ErrorUsuario e) {
        mostrar(e.grave() ? Feather.X_OCTAGON : Feather.ALERT_CIRCLE, e.grave() ? "peligro" : "aviso",
                e.titulo(), e.mensaje(), e.sugerencia(),
                e.tecnico() == null ? null : (e.referencia() == null ? "" : "Código: " + e.referencia() + "\n") + e.tecnico(),
                "Entendido", null, false, null, null);
    }

    private static Optional<Boolean> mostrar(Ikon ikon, String variante, String titulo, String mensaje, String sugerencia,
                                             String tecnico, String textoSi, String textoNo, boolean peligrosa,
                                             Node extra, javafx.beans.value.ObservableBooleanValue bloquearSi) {
        if (CAPA.getScene() == null || CAPA.isVisible() || !Platform.canStartNestedEventLoop()) {
            if (extra != null) {
                return Optional.of(false);   // no se puede pedir texto sin ventana: equivale a cancelar
            }
            return Optional.of(respaldo(titulo, mensaje + (sugerencia == null ? "" : "\n\n" + sugerencia), textoNo != null));
        }
        StackPane icono = new StackPane(new FontIcon(ikon));
        icono.getStyleClass().addAll("dialogo-icono", variante);
        Label t = new Label(titulo);
        t.getStyleClass().add("dialogo-titulo");
        t.setWrapText(true);
        Label m = new Label(mensaje);
        m.getStyleClass().add("dialogo-mensaje");
        m.setWrapText(true);
        VBox cuerpo = new VBox(8, t, m);
        if (sugerencia != null) {
            Label s = new Label(sugerencia);
            s.getStyleClass().add("dialogo-sugerencia");
            s.setWrapText(true);
            s.setGraphic(new FontIcon(Feather.CORNER_DOWN_RIGHT));
            cuerpo.getChildren().add(s);
        }
        if (tecnico != null && !tecnico.isBlank()) {
            TextArea area = new TextArea(tecnico);
            area.setEditable(false);
            area.setWrapText(true);
            area.setPrefRowCount(4);
            area.getStyleClass().add("dialogo-tecnico");
            Button copiar = new Button("Copiar detalles", new FontIcon(Feather.COPY));
            copiar.getStyleClass().addAll("flat", "small");
            copiar.setOnAction(e -> {
                ClipboardContent c = new ClipboardContent();
                c.putString(tecnico);
                Clipboard.getSystemClipboard().setContent(c);
                copiar.setText("Copiado");
            });
            TitledPane detalles = new TitledPane("Detalles técnicos", new VBox(8, area, copiar));
            detalles.setExpanded(false);
            detalles.getStyleClass().add("dialogo-detalles");
            cuerpo.getChildren().add(detalles);
        }
        if (extra != null) {
            cuerpo.getChildren().add(extra);
        }
        HBox.setHgrow(cuerpo, Priority.ALWAYS);
        HBox cabeza = new HBox(16, icono, cuerpo);

        Boolean[] resultado = {null};
        Button si = new Button(textoSi);
        si.getStyleClass().add(peligrosa ? "danger" : "accent");
        si.setDefaultButton(true);
        si.setOnAction(e -> cerrar(resultado, true));
        if (bloquearSi != null) {
            si.disableProperty().bind(bloquearSi);
        }
        HBox botones = new HBox(10);
        botones.setAlignment(Pos.CENTER_RIGHT);
        if (textoNo != null) {
            Button no = new Button(textoNo);
            no.getStyleClass().add("button-outlined");
            no.setCancelButton(true);
            no.setOnAction(e -> cerrar(resultado, false));
            botones.getChildren().add(no);
        }
        botones.getChildren().add(si);

        VBox tarjeta = new VBox(22, cabeza, botones);
        tarjeta.getStyleClass().add("dialogo");
        tarjeta.setMaxSize(520, Region.USE_PREF_SIZE);
        tarjeta.setAccessibleRole(AccessibleRole.DIALOG);
        tarjeta.setAccessibleText(titulo + ". " + mensaje);
        tarjeta.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                cerrar(resultado, textoNo == null);
                e.consume();
            }
        });
        CAPA.setOnMouseClicked(e -> {
            if (e.getTarget() == CAPA && textoNo != null) {
                cerrar(resultado, false);   // clic fuera: equivale a cancelar
            }
        });

        // Mientras el diálogo está abierto, el resto de la app no recibe foco ni clics
        Node app = CAPA.getParent() instanceof StackPane raiz ? raiz.getChildren().get(0) : null;
        Node enfocado = CAPA.getScene().getFocusOwner();
        if (app != null) {
            app.setDisable(true);
            app.getStyleClass().add("bajo-dialogo");
        }
        CAPA.getChildren().setAll(tarjeta);
        CAPA.setVisible(true);
        animar(tarjeta);
        Node primero = extra == null ? si : extra.lookup(".text-area");
        Platform.runLater((primero != null ? primero : si)::requestFocus);

        Object r = Platform.enterNestedEventLoop(CLAVE_ABIERTO);

        CAPA.setVisible(false);
        CAPA.getChildren().clear();
        if (app != null) {
            app.setDisable(false);
            app.getStyleClass().remove("bajo-dialogo");
        }
        if (enfocado != null) {
            Platform.runLater(enfocado::requestFocus);   // el foco vuelve a donde estaba
        }
        return Optional.ofNullable((Boolean) r);
    }

    private static void cerrar(Boolean[] resultado, boolean valor) {
        if (resultado[0] == null) {
            resultado[0] = valor;
            Platform.exitNestedEventLoop(CLAVE_ABIERTO, valor);
        }
    }

    private static void animar(Node tarjeta) {
        FadeTransition f = new FadeTransition(Duration.millis(160), CAPA);
        f.setFromValue(0);
        f.setToValue(1);
        ScaleTransition s = new ScaleTransition(Duration.millis(180), tarjeta);
        s.setFromX(0.96);
        s.setFromY(0.96);
        s.setToX(1);
        s.setToY(1);
        s.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(f, s).play();
    }

    /** Sin ventana principal (arranque) o con otro diálogo abierto: Alert nativo con el tema aplicado. */
    private static boolean respaldo(String titulo, String mensaje, boolean pregunta) {
        Alert a = new Alert(pregunta ? Alert.AlertType.CONFIRMATION : Alert.AlertType.INFORMATION, mensaje,
                pregunta ? new ButtonType[]{ButtonType.YES, ButtonType.NO} : new ButtonType[]{ButtonType.OK});
        a.setTitle("SICA");
        a.setHeaderText(titulo);
        Theme.estilizar(a.getDialogPane());
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && (r.get() == ButtonType.YES || r.get() == ButtonType.OK);
    }
}
