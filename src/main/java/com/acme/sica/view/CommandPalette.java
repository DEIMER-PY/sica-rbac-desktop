package com.acme.sica.view;

import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Paleta de comandos ({@code Ctrl+K}) y ayuda de atajos ({@code F1}).
 * Patrón <b>Command</b>: cada entrada encapsula una acción ejecutable con su nombre, grupo, ícono y atajo, de modo que
 * la paleta, la ayuda y los aceleradores de teclado se alimentan de la misma lista y nunca se contradicen.
 */
public final class CommandPalette {

    /** Acción de la interfaz. {@code atajo} es solo el texto que se muestra (p. ej. "Ctrl+1"); puede ser nulo. */
    public record Comando(String titulo, String grupo, Ikon icono, String atajo, Runnable accion) {
        public Comando {
            Objects.requireNonNull(titulo);
            Objects.requireNonNull(accion);
        }

        boolean coincide(String consulta) {
            String texto = normalizar(titulo + " " + grupo);
            return Arrays.stream(normalizar(consulta).split("\\s+")).allMatch(texto::contains);
        }
    }

    private CommandPalette() {
    }

    /** Ignora mayúsculas y tildes: "porteria" encuentra "Portería". */
    static String normalizar(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    public static void abrir(Window owner, List<Comando> comandos) {
        Stage st = ventana(owner);
        TextField buscar = new TextField();
        buscar.setPromptText("Buscar módulo o acción…");
        buscar.setAccessibleText("Buscar módulo o acción. Use las flechas para elegir y Enter para abrir");
        buscar.getStyleClass().add("palette-search");

        ListView<Comando> lista = new ListView<>();
        lista.getItems().setAll(comandos);
        lista.setCellFactory(lv -> new ComandoCell());
        lista.setPrefHeight(360);
        lista.setAccessibleText("Resultados");
        lista.getSelectionModel().selectFirst();

        lista.setPlaceholder(Ui.vacio(org.kordamp.ikonli.feather.Feather.SEARCH, "Nada coincide",
                "Pruebe con otra palabra, por ejemplo «portería» o «reporte»."));

        buscar.textProperty().addListener((o, a, q) -> {
            lista.getItems().setAll(comandos.stream().filter(c -> c.coincide(q)).toList());
            lista.getSelectionModel().selectFirst();
        });
        Runnable ejecutar = () -> {
            Comando c = lista.getSelectionModel().getSelectedItem();
            if (c != null) {
                st.close();
                c.accion().run();
            }
        };
        buscar.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case DOWN -> {
                    lista.getSelectionModel().selectNext();
                    lista.scrollTo(lista.getSelectionModel().getSelectedIndex());
                    e.consume();
                }
                case UP -> {
                    lista.getSelectionModel().selectPrevious();
                    lista.scrollTo(lista.getSelectionModel().getSelectedIndex());
                    e.consume();
                }
                case ENTER -> ejecutar.run();
                default -> { }
            }
        });
        lista.setOnMouseClicked(e -> ejecutar.run());
        lista.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                ejecutar.run();
            }
        });

        Label pie = new Label("↑ ↓ para elegir · Enter para abrir · Esc para cerrar");
        pie.getStyleClass().add("muted");
        VBox raiz = new VBox(12, buscar, lista, pie);
        raiz.getStyleClass().add("palette");
        raiz.setPrefWidth(620);
        mostrar(st, owner, raiz);
        buscar.requestFocus();
    }

    public static void mostrarAtajos(Window owner, List<Comando> comandos) {
        Stage st = ventana(owner);
        Map<String, List<Comando>> porGrupo = comandos.stream().filter(c -> c.atajo() != null)
                .collect(Collectors.groupingBy(c -> c.grupo().startsWith("Ir a") ? "Navegación" : c.grupo(),
                        LinkedHashMap::new, Collectors.toList()));
        HBox columnas = new HBox(36);
        porGrupo.forEach((grupo, lista) -> {
            GridPane g = new GridPane();
            g.setHgap(14);
            g.setVgap(8);
            Label t = new Label(grupo);
            t.getStyleClass().add("card-title");
            g.add(t, 0, 0, 2, 1);
            for (int i = 0; i < lista.size(); i++) {
                g.add(teclas(lista.get(i).atajo()), 0, i + 1);
                g.add(new Label(lista.get(i).titulo()), 1, i + 1);
            }
            columnas.getChildren().add(g);
        });
        Label titulo = new Label("Atajos de teclado");
        titulo.getStyleClass().add("title-3");
        Label sub = new Label("Toda la aplicación se puede usar sin ratón. Ctrl+K busca cualquier módulo o acción. Esc cierra.");
        sub.getStyleClass().add("muted");
        sub.setWrapText(true);
        VBox raiz = new VBox(16, titulo, sub, columnas);
        raiz.getStyleClass().add("palette");
        raiz.setAccessibleText("Atajos de teclado");
        mostrar(st, owner, raiz);
        raiz.requestFocus();
    }

    /** "Ctrl+Shift+K" se dibuja como tres teclas. */
    static HBox teclas(String atajo) {
        HBox h = new HBox(4);
        h.setAlignment(Pos.CENTER_LEFT);
        for (String k : atajo.split("\\+(?!$)")) {
            Label l = new Label(k);
            l.getStyleClass().add("kbd");
            h.getChildren().add(l);
        }
        h.setAccessibleText(atajo);
        return h;
    }

    private static Stage ventana(Window owner) {
        Stage st = new Stage(StageStyle.TRANSPARENT);
        st.initOwner(owner);
        st.initModality(Modality.WINDOW_MODAL);
        st.focusedProperty().addListener((o, a, foco) -> {
            if (!foco) {
                st.close();   // clic fuera: se cierra como un menú
            }
        });
        return st;
    }

    private static void mostrar(Stage st, Window owner, VBox raiz) {
        Scene sc = new Scene(raiz);
        sc.setFill(Color.TRANSPARENT);
        Theme.style(sc);
        sc.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                st.close();
            }
        });
        st.setScene(sc);
        st.setOnShown(e -> {
            st.setX(owner.getX() + (owner.getWidth() - st.getWidth()) / 2);
            st.setY(owner.getY() + Math.min(120, owner.getHeight() * 0.15));
        });
        st.show();
    }

    private static final class ComandoCell extends ListCell<Comando> {
        ComandoCell() {
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Comando c, boolean empty) {
            super.updateItem(c, empty);
            if (empty || c == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            FontIcon icono = new FontIcon(c.icono());
            icono.setIconSize(20);
            Label titulo = new Label(c.titulo());
            Label grupo = new Label(c.grupo());
            grupo.getStyleClass().add("muted");
            VBox textos = new VBox(1, titulo, grupo);
            HBox.setHgrow(textos, Priority.ALWAYS);
            HBox fila = new HBox(12, icono, textos);
            fila.setAlignment(Pos.CENTER_LEFT);
            if (c.atajo() != null) {
                fila.getChildren().add(teclas(c.atajo()));
            }
            setGraphic(fila);
            setAccessibleText(c.titulo() + ", " + c.grupo() + (c.atajo() == null ? "" : ", atajo " + c.atajo()));
        }
    }
}
