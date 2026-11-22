package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.AccionAuditoria;
import com.acme.sica.view.AccionAuditoria.Categoria;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bitácora de auditoría: cada acción con texto e ícono legibles, fichas por categoría (accesos, alertas, sesiones…),
 * el ritmo de eventos por hora y un panel con los detalles en claro. Es de solo lectura: la base de datos impide
 * modificar o borrar registros.
 */
public class BitacoraController implements Disposable {

    private static final String TODAS = "(todas)";
    private static final String TODOS = "(todos)";

    private final AppContext ctx;
    private final ObservableList<RegistroAuditoria> datos = FXCollections.observableArrayList();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(600));
    private EventBus.Subscription sub;
    private Categoria categoria;
    private Runnable aplicar = () -> { };

    @FXML private DatePicker desde;
    @FXML private DatePicker hasta;
    @FXML private ComboBox<String> accion;
    @FXML private ComboBox<String> usuario;
    @FXML private TextField buscar;
    @FXML private FlowPane categorias;
    @FXML private Label ritmoTitulo;
    @FXML private HBox ritmo;
    @FXML private TableView<RegistroAuditoria> tabla;
    @FXML private TableColumn<RegistroAuditoria, String> colId;
    @FXML private TableColumn<RegistroAuditoria, LocalDateTime> colFecha;
    @FXML private TableColumn<RegistroAuditoria, String> colUsuario;
    @FXML private TableColumn<RegistroAuditoria, String> colAccion;
    @FXML private TableColumn<RegistroAuditoria, String> colDetalles;
    @FXML private VBox detalle;
    @FXML private Label resumen;

    public BitacoraController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        desde.setValue(LocalDate.now().minusDays(1));
        hasta.setValue(LocalDate.now());
        new Filtros().valor(desde, desde.getValue()).valor(hasta, hasta.getValue()).valor(accion, null)
                .valor(usuario, null).texto(buscar).colocarTras(buscar);
        accion.setCellFactory(l -> celdaAccion());
        accion.setButtonCell(celdaAccion());

        Fx.col(colId, RegistroAuditoria::id);
        // se ordena por la fecha real; se muestra corta («hoy 11:42», «21 nov 18:05»)
        Fx.colObj(colFecha, RegistroAuditoria::fechaHora);
        colFecha.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime f, boolean empty) {
                super.updateItem(f, empty);
                setText(empty || f == null ? null : f.toLocalDate().equals(LocalDate.now()) ? "hoy " + f.format(Fx.HORA)
                        : f.format(java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm", java.util.Locale.forLanguageTag("es"))));
            }
        });
        Fx.col(colUsuario, BitacoraController::nombreUsuario);
        Fx.col(colAccion, RegistroAuditoria::accion);
        colAccion.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String codigo, boolean empty) {
                super.updateItem(codigo, empty);
                setText(null);
                setGraphic(empty || codigo == null ? null : etiqueta(AccionAuditoria.de(codigo)));
            }
        });
        Fx.col(colDetalles, r -> AccionAuditoria.resumen(r.detalles()));
        tabla.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(RegistroAuditoria r, boolean empty) {
                super.updateItem(r, empty);
                getStyleClass().removeAll("row-danger", "row-warning");
                if (!empty && r != null && AccionAuditoria.de(r.accion()).categoria() == Categoria.ALERTAS) {
                    getStyleClass().add(r.accion().contains("DENEGADO") || r.accion().contains("FALLIDO") ? "row-danger" : "row-warning");
                }
            }
        });

        FilteredList<RegistroAuditoria> filtrada = new FilteredList<>(datos);
        aplicar = () -> {
            String a = accion.getValue();
            String u = usuario.getValue();
            String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
            filtrada.setPredicate(r -> (a == null || TODAS.equals(a) || a.equals(r.accion()))
                    && (categoria == null || AccionAuditoria.de(r.accion()).categoria() == categoria)
                    && (u == null || TODOS.equals(u) || u.equals(nombreUsuario(r)))
                    && (t.isEmpty() || (Objects.toString(r.detalles(), "") + " " + AccionAuditoria.de(r.accion()).texto())
                    .toLowerCase().contains(t)));
        };
        accion.valueProperty().addListener((o, x, y) -> aplicar.run());
        usuario.valueProperty().addListener((o, x, y) -> aplicar.run());
        buscar.textProperty().addListener((o, x, y) -> aplicar.run());
        SortedList<RegistroAuditoria> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(Ui.vacio(Feather.SHIELD, "Sin registros en este rango", "Amplíe las fechas o quite filtros para ver más acciones auditadas."));
        resumen.textProperty().bind(Bindings.createStringBinding(
                () -> filtrada.size() + " de " + datos.size() + " registros", filtrada, datos));
        filtrada.addListener((javafx.collections.ListChangeListener<RegistroAuditoria>) c -> pintarRitmo(filtrada));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, r) -> pintarDetalle(r));
        pintarDetalle(null);

        desde.valueProperty().addListener((o, a, b) -> cargar());
        hasta.valueProperty().addListener((o, a, b) -> cargar());
        // Agrupa ráfagas de eventos en una sola recarga
        debounce.setOnFinished(e -> cargar());
        sub = EventBus.get().subscribe(e -> true, e -> Platform.runLater(debounce::playFromStart));
        cargar();
    }

    private static String nombreUsuario(RegistroAuditoria r) {
        return r.usuarioNombre() == null ? "Sistema" : r.usuarioNombre();
    }

    private static ListCell<String> celdaAccion() {
        return new ListCell<>() {
            @Override
            protected void updateItem(String codigo, boolean empty) {
                super.updateItem(codigo, empty);
                setText(empty || codigo == null ? null : TODAS.equals(codigo) ? "Todas las acciones" : AccionAuditoria.de(codigo).texto());
            }
        };
    }

    /** Ícono en su color de categoría + texto de la acción. */
    private static Node etiqueta(AccionAuditoria a) {
        FontIcon i = new FontIcon(a.icono());
        Label ic = new Label(null, i);
        ic.getStyleClass().addAll("bitacora-icono", a.categoria().variante);
        Label t = new Label(a.texto());
        t.getStyleClass().add("bitacora-accion");
        HBox h = new HBox(8, ic, t);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private LocalDateTime inicio() {
        return (desde.getValue() == null ? LocalDate.now() : desde.getValue()).atStartOfDay();
    }

    private LocalDateTime fin() {
        return (hasta.getValue() == null ? LocalDate.now() : hasta.getValue()).plusDays(1).atStartOfDay();
    }

    private void cargar() {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Fx.async(() -> ctx.bitacoraService().consultar(d, h), lista -> {
            datos.setAll(lista);
            actualizarCombo(accion, TODAS, lista, RegistroAuditoria::accion);
            actualizarCombo(usuario, TODOS, lista, BitacoraController::nombreUsuario);
            pintarCategorias(lista);
            aplicar.run();
        });
    }

    private static void actualizarCombo(ComboBox<String> combo, String todos, List<RegistroAuditoria> lista,
                                        Function<RegistroAuditoria, String> campo) {
        String actual = combo.getValue();
        List<String> valores = lista.stream().map(campo).filter(Objects::nonNull).distinct()
                .sorted(Comparator.naturalOrder()).toList();
        combo.getItems().setAll(todos);
        combo.getItems().addAll(valores);
        combo.setValue(actual != null && combo.getItems().contains(actual) ? actual : null);
    }

    /** Fichas «Todas · Accesos 40 · Alertas 3 …»: un clic filtra por categoría. */
    private void pintarCategorias(List<RegistroAuditoria> lista) {
        Map<Categoria, Long> cuenta = lista.stream().collect(Collectors.groupingBy(
                r -> AccionAuditoria.de(r.accion()).categoria(), () -> new EnumMap<>(Categoria.class), Collectors.counting()));
        ToggleGroup g = new ToggleGroup();
        categorias.getChildren().clear();
        java.util.function.BiConsumer<Categoria, String> ficha = (c, texto) -> {
            ToggleButton b = new ToggleButton(texto);
            b.getStyleClass().add("ficha-filtro");
            if (c != null) {
                javafx.scene.shape.Circle punto = new javafx.scene.shape.Circle(4);
                punto.getStyleClass().addAll("bitacora-punto", c.variante);
                b.setGraphic(punto);
            }
            b.setToggleGroup(g);
            b.setSelected(c == categoria);
            b.setOnAction(e -> {
                categoria = b.isSelected() ? c : null;
                if (!b.isSelected()) {
                    g.getToggles().get(0).setSelected(true);
                }
                aplicar.run();
            });
            categorias.getChildren().add(b);
        };
        ficha.accept(null, "Todas  " + lista.size());
        cuenta.forEach((c, n) -> ficha.accept(c, c.nombre + "  " + n));
        if (categoria != null && !cuenta.containsKey(categoria)) {
            categoria = null;
            g.getToggles().get(0).setSelected(true);
        }
    }

    /** Eventos por hora del día (suma del rango filtrado); la parte roja son alertas. */
    private void pintarRitmo(List<RegistroAuditoria> lista) {
        long[] total = new long[24];
        long[] alertas = new long[24];
        lista.forEach(r -> {
            int h = r.fechaHora().getHour();
            total[h]++;
            if (AccionAuditoria.de(r.accion()).categoria() == Categoria.ALERTAS) {
                alertas[h]++;
            }
        });
        long max = Math.max(1, java.util.Arrays.stream(total).max().orElse(1));
        ritmo.getChildren().clear();
        int pico = 0;
        for (int h = 0; h < 24; h++) {
            if (total[h] > total[pico]) {
                pico = h;
            }
            double alto = total[h] == 0 ? 2 : 4 + 34.0 * total[h] / max;
            double rojo = total[h] == 0 ? 0 : alto * alertas[h] / total[h];
            Region normal = new Region();
            normal.getStyleClass().add("ritmo-barra");
            fijarAlto(normal, alto - rojo);
            Region alerta = new Region();
            alerta.getStyleClass().add("ritmo-alerta");
            fijarAlto(alerta, rojo);
            VBox col = new VBox(alerta, normal);
            col.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(col, Priority.ALWAYS);
            col.setMaxWidth(Double.MAX_VALUE);
            col.setMinWidth(4);
            Tooltip.install(col, new Tooltip(String.format("%02d:00 – %02d:59: %d eventos%s", h, h, total[h],
                    alertas[h] == 0 ? "" : ", " + alertas[h] + " alertas")));
            ritmo.getChildren().add(col);
        }
        ritmoTitulo.setText(lista.isEmpty() ? "Actividad por hora"
                : String.format("Actividad por hora: pico a las %02d:00 (%d eventos)", pico, total[pico]));
    }

    private static void fijarAlto(Region r, double alto) {
        r.setMinHeight(alto);
        r.setPrefHeight(alto);
        r.setMaxHeight(alto);
        r.setMaxWidth(Double.MAX_VALUE);
    }

    /** Panel lateral: la acción en grande, quién y cuándo, y cada dato del registro en su propia fila. */
    private void pintarDetalle(RegistroAuditoria r) {
        if (r == null) {
            detalle.getChildren().setAll(Ui.vacio(Feather.MOUSE_POINTER, "Elija un registro",
                    "Verá aquí quién lo hizo, cuándo y todos sus datos."));
            return;
        }
        AccionAuditoria a = AccionAuditoria.de(r.accion());
        Label titulo = new Label(a.texto());
        titulo.getStyleClass().add("card-title");
        Label cat = new Label(a.categoria().nombre);
        cat.getStyleClass().addAll("badge", a.categoria().variante);
        Label ic = new Label(null, new FontIcon(a.icono()));
        ic.getStyleClass().addAll("bitacora-icono", "grande", a.categoria().variante);
        VBox cabTextos = new VBox(4, titulo, cat);
        HBox cab = new HBox(12, ic, cabTextos);
        cab.setAlignment(Pos.CENTER_LEFT);

        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        g.getStyleClass().add("bitacora-datos");
        int[] fila = {0};
        java.util.function.BiConsumer<String, String> dato = (k, v) -> {
            Label kl = new Label(k);
            kl.getStyleClass().add("fila-sub");
            kl.setMinWidth(Region.USE_PREF_SIZE);
            Label vl = new Label(v);
            vl.getStyleClass().add("bitacora-valor");
            vl.setWrapText(true);
            g.addRow(fila[0]++, kl, vl);
        };
        dato.accept("Registro", "#" + r.id());
        dato.accept("Fecha", Fx.fecha(r.fechaHora()));
        dato.accept("Usuario", nombreUsuario(r));
        if (r.tabla() != null) {
            dato.accept("Tabla", r.tabla() + (r.registroId() == null ? "" : " #" + r.registroId()));
        }
        dato.accept("Código", r.accion());
        AccionAuditoria.detalles(r.detalles()).forEach(dato);
        detalle.getChildren().setAll(cab, g);
    }

    @FXML
    private void onPdf() {
        exportar(new PdfReportExporter());
    }

    @FXML
    private void onCsv() {
        exportar(new CsvReportExporter());
    }

    private void exportar(ReportExporter f) {
        LocalDateTime d = inicio();
        LocalDateTime h = fin();
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteBitacora(d, h),
                f, "bitacora");
    }

    @Override
    public void dispose() {
        debounce.stop();
        if (sub != null) {
            sub.close();
        }
    }
}
