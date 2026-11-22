package com.acme.sica.controller;

import atlantafx.base.theme.Styles;
import com.acme.sica.config.AppContext;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Dialogos;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import com.acme.sica.view.Ui;
import com.acme.sica.view.apariencia.Acento;
import com.acme.sica.view.apariencia.PerfilApariencia;
import com.acme.sica.view.apariencia.PerfilApariencia.Densidad;
import com.acme.sica.view.apariencia.PerfilApariencia.Esquinas;
import com.acme.sica.view.apariencia.TemaBase;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ajustes de apariencia con el modelo de perfiles de Ubuntu: se elige un perfil y se ajusta su tema (oscuro y
 * claro), su acento, el tamaño del texto, la densidad y las esquinas. Todo se aplica al instante en toda la app.
 */
public class AjustesController implements Disposable {

    private static final PseudoClass ELEGIDO = PseudoClass.getPseudoClass("elegido");

    @FXML private VBox contenido;

    private final FlowPane perfiles = new FlowPane(10, 10);
    private final Label resumen = new Label();
    private final Button renombrar = boton("Renombrar", Feather.EDIT_2, this::onRenombrar);
    private final Button eliminar = boton("Eliminar", Feather.TRASH_2, this::onEliminar);
    private final FlowPane temasOscuros = new FlowPane(12, 12);
    private final FlowPane temasClaros = new FlowPane(12, 12);
    private final FlowPane acentos = new FlowPane(10, 12);
    private final ToggleGroup modo = new ToggleGroup();
    private final ToggleGroup densidad = new ToggleGroup();
    private final ToggleGroup esquinas = new ToggleGroup();
    private final Slider texto = new Slider(PerfilApariencia.TEXTO_MIN, PerfilApariencia.TEXTO_MAX, 14);
    private final Label textoValor = new Label();
    private final CheckBox movimiento = new CheckBox("Reducir animaciones");
    private final CheckBox contraste = new CheckBox("Alto contraste (se aplica a todos los perfiles)");
    private final ChangeListener<PerfilApariencia> oyente = (o, a, b) -> pintar();
    private boolean pintando;

    public AjustesController(AppContext context, Navigator navigator) {
        // la apariencia es del equipo, no de la sesión: no necesita servicios
    }

    @FXML
    private void initialize() {
        contenido.getChildren().setAll(encabezado(), tarjetaPerfiles(), cuerpo());
        Theme.activoProperty().addListener(oyente);
        pintar();
    }

    @Override
    public void dispose() {
        Theme.activoProperty().removeListener(oyente);
    }

    // ------------------------------------------------------------------ estructura

    private Node encabezado() {
        Label bajada = new Label("Elija un perfil o ajuste el activo. Los cambios se ven al instante y se guardan en este equipo.");
        bajada.getStyleClass().add("muted");
        bajada.setWrapText(true);
        HBox.setHgrow(bajada, Priority.ALWAYS);
        Button restablecer = boton("Restablecer perfil", Feather.ROTATE_CCW, this::onRestablecer);
        Button nuevo = boton("Nuevo perfil", Feather.PLUS, this::onNuevo);
        nuevo.getStyleClass().add(Styles.ACCENT);
        HBox h = new HBox(10, bajada, restablecer, nuevo);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private Node tarjetaPerfiles() {
        resumen.getStyleClass().add("ajustes-resumen");
        resumen.setWrapText(true);
        Button exportar = boton("Exportar", Feather.UPLOAD, this::onExportar);
        Button importar = boton("Importar", Feather.DOWNLOAD, this::onImportar);
        HBox acciones = new HBox(8, renombrar, eliminar, exportar, importar);
        acciones.setAlignment(Pos.CENTER_LEFT);
        return tarjeta("Perfiles", "Como en la terminal de Ubuntu: cada perfil guarda su tema oscuro y claro, el acento, "
                + "el texto y el espaciado. Ctrl+T alterna entre la versión oscura y la clara del perfil.",
                perfiles, resumen, acciones);
    }

    private Node cuerpo() {
        ToggleButton oscuro = segmento("Oscuro", Feather.MOON, modo);
        ToggleButton claro = segmento("Claro", Feather.SUN, modo);
        HBox modos = segmentado(oscuro, claro);
        alElegir(modo, i -> Theme.actualizar(p -> p.conModoOscuro(i == 0)));

        Node tema = tarjeta("Tema", "Superficies, texto y bordes. El color de acento se elige aparte.",
                fila("Modo", modos),
                subtitulo("Para el modo oscuro"), temasOscuros,
                subtitulo("Para el modo claro"), temasClaros);
        Node acento = tarjeta("Color de acento", "Marca, página activa, botones principales y foco del teclado. "
                + "Todos cumplen contraste AA en los dos modos.", acentos);
        Node textoYEspacio = tarjeta("Texto y espaciado", "Para leer de lejos, de cerca o en un proyector.", ajustesTexto());

        VBox izquierda = new VBox(16, tema, acento, textoYEspacio);
        HBox.setHgrow(izquierda, Priority.ALWAYS);
        izquierda.setMinWidth(0);
        Node previa = vistaPrevia();
        HBox h = new HBox(16, izquierda, previa);
        h.setAlignment(Pos.TOP_LEFT);
        return h;
    }

    private Node ajustesTexto() {
        texto.setMajorTickUnit(1);
        texto.setMinorTickCount(0);
        texto.setSnapToTicks(true);
        texto.setBlockIncrement(1);
        texto.setPrefWidth(260);
        texto.setAccessibleText("Tamaño del texto en píxeles");
        textoValor.getStyleClass().add("ajustes-valor");
        textoValor.setMinWidth(Region.USE_PREF_SIZE);
        texto.valueProperty().addListener((o, a, b) -> {
            textoValor.setText(Math.round(b.doubleValue()) + " px");
            if (!pintando && !texto.isValueChanging()) {
                Theme.actualizar(p -> p.conTexto(b.doubleValue()));
            }
        });
        texto.valueChangingProperty().addListener((o, a, cambiando) -> {
            if (!cambiando && !pintando) {
                Theme.actualizar(p -> p.conTexto(texto.getValue()));
            }
        });
        HBox tamano = new HBox(12, texto, textoValor);
        tamano.setAlignment(Pos.CENTER_LEFT);

        ToggleButton[] dens = {segmento("Cómoda", null, densidad), segmento("Compacta", null, densidad)};
        alElegir(densidad, i -> Theme.actualizar(p -> p.conDensidad(Densidad.values()[i])));
        ToggleButton[] esq = {segmento("Redondeadas", null, esquinas), segmento("Suaves", null, esquinas),
                segmento("Rectas", null, esquinas)};
        alElegir(esquinas, i -> Theme.actualizar(p -> p.conEsquinas(Esquinas.values()[i])));

        movimiento.setOnAction(e -> Theme.actualizar(p -> p.conMovimientoReducido(movimiento.isSelected())));
        contraste.setOnAction(e -> {
            if (contraste.isSelected() != Theme.highContrastProperty().get()) {
                Theme.toggleHighContrast();
            }
        });

        GridPane g = new GridPane();
        g.setHgap(18);
        g.setVgap(14);
        g.addRow(0, etiqueta("Tamaño del texto"), tamano);
        g.addRow(1, etiqueta("Densidad"), segmentado(dens));
        g.addRow(2, etiqueta("Esquinas"), segmentado(esq));
        g.add(movimiento, 1, 3);
        g.add(contraste, 1, 4);
        return g;
    }

    /** Componentes reales, para ver el perfil sin salir de Ajustes. */
    private Node vistaPrevia() {
        VBox kpi = Ui.kpi(Feather.LOG_IN, "Personas dentro", "12 visitantes · 4 edificios", null);
        Ui.setKpi(kpi, 37);
        Ui.setSerie(kpi, List.of(12, 18, 15, 22, 28, 26, 33, 37));
        Button principal = new Button("Aprobar ingreso", new FontIcon(Feather.CHECK));
        principal.getStyleClass().add(Styles.ACCENT);
        Button secundario = new Button("Rechazar");
        HBox botones = new HBox(8, principal, secundario);
        HBox estados = new HBox(6, Ui.badge("Dentro", "success"), Ui.badge("Pendiente", "warning"),
                Ui.badge("Bloqueado", "danger"));
        TextField campo = new TextField();
        campo.setPromptText("Buscar por nombre o documento");
        TextField filtro = new TextField("NovaTech");
        filtro.getStyleClass().add("filtro-activo");
        filtro.setAccessibleText("Ejemplo de filtro aplicado");
        ProgressBar barra = new ProgressBar(0.62);
        barra.setMaxWidth(Double.MAX_VALUE);
        Label nota = new Label("62 % de la capacidad del complejo");
        nota.getStyleClass().add("muted");
        VBox tarjeta = (VBox) tarjeta("Vista previa", "Componentes reales con el perfil actual",
                kpi, botones, estados, campo, filtro, barra, nota);
        tarjeta.setPrefWidth(330);
        tarjeta.setMinWidth(300);
        tarjeta.setMaxWidth(340);
        return tarjeta;
    }

    // ------------------------------------------------------------------ estado

    private void pintar() {
        pintando = true;
        PerfilApariencia p = Theme.activo();
        perfiles.getChildren().setAll(Theme.perfiles().stream().map(x -> fichaPerfil(x, x.equals(p))).toList());
        resumen.setText("Activo: " + p.nombre() + (p.predefinido() ? " (de serie: se puede ajustar y restablecer, "
                + "no renombrar ni eliminar)" : "") + ". " + p.resumen() + ".");
        renombrar.setDisable(p.predefinido());
        eliminar.setDisable(p.predefinido());

        temasOscuros.getChildren().setAll(Theme.temas().stream().filter(TemaBase::oscuro)
                .map(t -> fichaTema(t, p)).toList());
        temasClaros.getChildren().setAll(Theme.temas().stream().filter(t -> !t.oscuro())
                .map(t -> fichaTema(t, p)).toList());
        acentos.getChildren().setAll(Theme.acentos().stream().map(a -> muestraAcento(a, a == p.acento())).toList());

        modo.selectToggle(modo.getToggles().get(p.modoOscuro() ? 0 : 1));
        densidad.selectToggle(densidad.getToggles().get(p.densidad().ordinal()));
        esquinas.selectToggle(esquinas.getToggles().get(p.esquinas().ordinal()));
        texto.setValue(p.texto());
        textoValor.setText(Math.round(p.texto()) + " px");
        movimiento.setSelected(p.movimientoReducido());
        contraste.setSelected(Theme.highContrastProperty().get());
        pintando = false;
    }

    private Node fichaPerfil(PerfilApariencia p, boolean activo) {
        Region punto = new Region();
        punto.getStyleClass().add("perfil-punto");
        punto.setStyle("-fx-background-color: " + p.acento().muestra() + ";");
        Label nombre = new Label(p.nombre());
        nombre.getStyleClass().add("perfil-nombre");
        Label sub = new Label(p.oscuro().nombre() + " / " + p.claro().nombre() + " · " + p.acento().nombre());
        sub.getStyleClass().add("perfil-sub");
        VBox textos = new VBox(1, nombre, sub);
        HBox contenidoFicha = new HBox(10, punto, textos);
        contenidoFicha.setAlignment(Pos.CENTER_LEFT);
        if (p.predefinido()) {
            FontIcon candado = new FontIcon(Feather.LOCK);
            candado.getStyleClass().add("perfil-candado");
            contenidoFicha.getChildren().add(candado);
        }
        Button b = new Button(null, contenidoFicha);
        b.getStyleClass().add("perfil-ficha");
        b.pseudoClassStateChanged(ELEGIDO, activo);
        b.setAccessibleText("Perfil " + p.nombre() + (activo ? ", activo" : "") + ". " + p.resumen());
        b.setOnAction(e -> Theme.activar(p));
        return b;
    }

    /** Miniatura del tema pintada con sus propios colores (menú, tarjeta, texto, borde) y el acento actual. */
    private Node fichaTema(TemaBase t, PerfilApariencia p) {
        String acento = p.acento().muestra();
        Region menu = rect(26, 64, t.muestraMenu(), null, 4);
        VBox lineasMenu = new VBox(5, rect(14, 3, acento, null, 2), rect(14, 3, t.muestraTexto(), null, 2),
                rect(14, 3, t.muestraTexto(), null, 2));
        lineasMenu.setOpacity(0.85);
        lineasMenu.setAlignment(Pos.TOP_CENTER);
        lineasMenu.setStyle("-fx-padding: 8 0 0 0;");
        StackPane menuConLineas = new StackPane(menu, lineasMenu);
        menuConLineas.setAlignment(Pos.TOP_CENTER);
        Region titulo = rect(58, 5, acento, null, 3);
        Region linea = rect(84, 3, t.muestraTexto(), null, 2);
        linea.setOpacity(0.45);
        HBox tarjetas = new HBox(6, rect(48, 28, t.muestraTarjeta(), t.muestraBorde(), 4),
                rect(48, 28, t.muestraTarjeta(), t.muestraBorde(), 4));
        VBox hoja = new VBox(6, titulo, linea, tarjetas);
        hoja.setStyle("-fx-padding: 8 8 8 4;");
        HBox mini = new HBox(4, menuConLineas, hoja);
        mini.getStyleClass().add("tema-mini");
        mini.setStyle("-fx-background-color: " + (t.oscuro() ? t.muestraMenu() : t.muestraTarjeta()) + "; "
                + "-fx-border-color: " + t.muestraBorde() + ";");

        boolean elegido = t.oscuro() ? t == p.oscuro() : t == p.claro();
        Label nombre = new Label(t.nombre());
        nombre.getStyleClass().add("tema-nombre");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox cabeza = new HBox(6, nombre, sp);
        cabeza.setAlignment(Pos.CENTER_LEFT);
        if (t == p.temaActivo()) {
            cabeza.getChildren().add(Ui.badge("En uso", "accent"));
        }
        Label desc = new Label(t.descripcion());
        desc.getStyleClass().add("tema-desc");
        desc.setWrapText(true);
        VBox caja = new VBox(8, mini, cabeza, desc);
        Button b = new Button(null, caja);
        b.getStyleClass().add("tema-ficha");
        b.pseudoClassStateChanged(ELEGIDO, elegido);
        b.setAccessibleText("Tema " + t.nombre() + ", " + (t.oscuro() ? "oscuro" : "claro") + ". " + t.descripcion()
                + (elegido ? ". Elegido para este perfil" : ""));
        b.setOnAction(e -> Theme.actualizar(x -> x.conTema(t)));
        return b;
    }

    private Node muestraAcento(Acento a, boolean elegido) {
        Region circulo = new Region();
        circulo.getStyleClass().add("acento-circulo");
        circulo.setStyle("-fx-background-color: " + a.muestra() + ";");
        StackPane marca = new StackPane(circulo);
        if (elegido) {
            FontIcon ok = new FontIcon(Feather.CHECK);
            ok.getStyleClass().add("acento-check");
            marca.getChildren().add(ok);
        }
        Label nombre = new Label(a.nombre());
        nombre.getStyleClass().add("acento-nombre");
        VBox v = new VBox(6, marca, nombre);
        v.setAlignment(Pos.CENTER);
        Button b = new Button(null, v);
        b.getStyleClass().add("acento-muestra");
        b.pseudoClassStateChanged(ELEGIDO, elegido);
        b.setAccessibleText("Acento " + a.nombre() + (elegido ? ", elegido" : ""));
        b.setTooltip(new Tooltip(a.nombre()));
        b.setOnAction(e -> Theme.actualizar(p -> p.conAcento(a)));
        return b;
    }

    // ------------------------------------------------------------------ acciones

    private void onNuevo() {
        Dialogos.pedirTexto("Nuevo perfil", "Se crea a partir de «" + Theme.activo().nombre()
                        + "»; después puede cambiarle el tema, el acento y el texto.",
                "Nombre del perfil", true, "Crear perfil", false)
                .ifPresent(n -> intentar("No se creó el perfil", () -> {
                    Theme.crear(n);
                    Avisos.exito("Perfil creado", "«" + n.strip() + "» es ahora el perfil activo.");
                }));
    }

    private void onRenombrar() {
        String antes = Theme.activo().nombre();
        Dialogos.pedirTexto("Renombrar perfil", "Nuevo nombre para «" + antes + "».", "Nombre del perfil",
                true, "Renombrar", false)
                .ifPresent(n -> intentar("No se renombró el perfil", () -> {
                    Theme.renombrar(n);
                    Avisos.exito("Perfil renombrado", "«" + antes + "» ahora se llama «" + n.strip() + "».");
                }));
    }

    private void onEliminar() {
        String nombre = Theme.activo().nombre();
        if (Dialogos.confirmar("Eliminar perfil", "Se eliminará «" + nombre + "» de este equipo y se activará "
                + "«" + Theme.perfiles().get(0).nombre() + "». Los perfiles de serie no se tocan.", "Eliminar perfil", true)) {
            intentar("No se eliminó el perfil", () -> {
                Theme.eliminar();
                Avisos.info("Perfil eliminado", "«" + nombre + "» ya no está en este equipo.");
            });
        }
    }

    private void onRestablecer() {
        PerfilApariencia p = Theme.activo();
        Theme.restablecer();
        Avisos.info("Perfil restablecido", p.predefinido()
                ? "«" + p.nombre() + "» volvió a sus valores de serie."
                : "«" + p.nombre() + "» volvió a los valores del perfil Sala de control.");
    }

    private void onExportar() {
        FileChooser fc = selector("Exportar perfil de apariencia");
        fc.setInitialFileName(Theme.activo().nombre().replaceAll("[^\\p{L}\\p{N} _-]", "") + ".sica-perfil.properties");
        File f = fc.showSaveDialog(contenido.getScene().getWindow());
        if (f != null) {
            intentar("No se exportó el perfil", () -> {
                Theme.exportar(f.toPath());
                Avisos.exito("Perfil exportado", "Guardado en " + f.getName() + ". Impórtelo en otro equipo desde Ajustes.");
            });
        }
    }

    private void onImportar() {
        File f = selector("Importar perfil de apariencia").showOpenDialog(contenido.getScene().getWindow());
        if (f != null) {
            intentar("No se importó el perfil", () -> {
                PerfilApariencia p = Theme.importar(f.toPath());
                Avisos.exito("Perfil importado", "«" + p.nombre() + "» es ahora el perfil activo.");
            });
        }
    }

    private static FileChooser selector(String titulo) {
        FileChooser fc = new FileChooser();
        fc.setTitle(titulo);
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Perfil de SICA (*.properties)", "*.properties"),
                new FileChooser.ExtensionFilter("Todos los archivos", "*.*"));
        return fc;
    }

    private static void intentar(String titulo, Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException e) {
            Avisos.advertencia(titulo, e.getMessage());
        } catch (UncheckedIOException e) {
            Avisos.error(titulo, e.getMessage() + ". Compruebe que el archivo exista y que tenga permiso para usarlo.");
        }
    }

    // ------------------------------------------------------------------ piezas

    private static Node tarjeta(String titulo, String sub, Node... hijos) {
        Label t = new Label(titulo);
        t.getStyleClass().add("card-title");
        Label s = new Label(sub);
        s.getStyleClass().add("card-sub");
        s.setWrapText(true);
        VBox v = new VBox(12, new VBox(2, t, s));
        v.getChildren().addAll(hijos);
        v.getStyleClass().add("card");
        return v;
    }

    private static Node fila(String etiqueta, Node control) {
        HBox h = new HBox(14, etiqueta(etiqueta), control);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Label etiqueta(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("ajustes-etiqueta");
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static Label subtitulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("seccion-titulo");
        return l;
    }

    private static Button boton(String texto, org.kordamp.ikonli.Ikon icono, Runnable accion) {
        Button b = new Button(texto, new FontIcon(icono));
        b.setOnAction(e -> accion.run());
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    private static ToggleButton segmento(String texto, org.kordamp.ikonli.Ikon icono, ToggleGroup g) {
        ToggleButton t = icono == null ? new ToggleButton(texto) : new ToggleButton(texto, new FontIcon(icono));
        t.setToggleGroup(g);
        t.setMinWidth(Region.USE_PREF_SIZE);
        return t;
    }

    private static HBox segmentado(ToggleButton... botones) {
        for (int i = 0; i < botones.length; i++) {
            botones[i].getStyleClass().add(i == 0 ? Styles.LEFT_PILL
                    : i == botones.length - 1 ? Styles.RIGHT_PILL : Styles.CENTER_PILL);
        }
        return new HBox(botones);
    }

    /** Grupo de segmentos que nunca queda vacío; avisa el índice elegido si lo cambió la persona. */
    private void alElegir(ToggleGroup g, Consumer<Integer> accion) {
        g.selectedToggleProperty().addListener((o, antes, ahora) -> {
            if (ahora == null) {
                g.selectToggle(antes);
                return;
            }
            if (!pintando) {
                accion.accept(g.getToggles().indexOf(ahora));
            }
        });
    }

    private static Region rect(double w, double h, String color, String borde, double radio) {
        Region r = new Region();
        r.setMinSize(w, h);
        r.setPrefSize(w, h);
        r.setMaxSize(w, h);
        r.setStyle("-fx-background-color: " + color + "; -fx-background-radius: " + radio + ";"
                + (borde == null ? "" : " -fx-border-color: " + borde + "; -fx-border-radius: " + radio + ";"));
        return r;
    }
}
