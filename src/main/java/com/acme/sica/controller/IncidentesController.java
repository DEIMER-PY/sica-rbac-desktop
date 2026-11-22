package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.Permiso;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Incidentes de seguridad como línea de tiempo: cifras del período arriba, una tarjeta por incidente ordenada por
 * fecha y, al elegir una, el relato completo con la persona, quién lo reportó y sus otros incidentes.
 */
public class IncidentesController implements Disposable {

    private static final PseudoClass ELEGIDA = PseudoClass.getPseudoClass("elegida");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-CO"));

    private final AppContext ctx;
    private List<Incidente> datos = List.of();
    private Incidente elegido;
    private final Map<Integer, Node> nodos = new HashMap<>();
    private EventBus.Subscription sub;

    @FXML private TextField buscar;
    @FXML private Button pdfBtn;
    @FXML private Button csvBtn;
    @FXML private HBox cifras;
    @FXML private Label listaTitulo;
    @FXML private VBox linea;
    @FXML private VBox detalle;

    public IncidentesController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        new Filtros().texto(buscar).colocarTras(buscar);
        buscar.textProperty().addListener((o, a, t) -> pintarLinea());
        boolean exporta = ctx.session().puede(Permiso.GENERAR_REPORTE);
        Ui.show(pdfBtn, exporta);
        Ui.show(csvBtn, exporta);
        sub = EventBus.get().subscribe(e -> Platform.runLater(this::cargar), AuditActions.REGISTRO_INCIDENTE);
        pintarDetalle();
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.incidenteService().listar(), lista -> {
            datos = lista.stream().sorted(Comparator.comparing(Incidente::fecha, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
            if (elegido != null) {
                elegido = datos.stream().filter(i -> i.id().equals(elegido.id())).findFirst().orElse(null);
            }
            if (elegido == null && !datos.isEmpty()) {
                elegido = datos.get(0);
            }
            pintarCifras();
            pintarLinea();
            pintarDetalle();
        });
    }

    private void pintarCifras() {
        LocalDate hoy = LocalDate.now();
        long semana = datos.stream().filter(i -> i.fecha() != null && !i.fecha().toLocalDate().isBefore(hoy.minusDays(6))).count();
        long mes = datos.stream().filter(i -> i.fecha() != null && !i.fecha().toLocalDate().isBefore(hoy.minusDays(29))).count();
        long reincidentes = datos.stream().map(Incidente::personaNombre).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(n -> n, Collectors.counting())).values().stream().filter(n -> n > 1).count();
        cifras.getChildren().setAll(
                cifra(datos.size(), "registrados", Feather.ALERT_TRIANGLE, "danger"),
                cifra(semana, "últimos 7 días", Feather.CALENDAR, semana == 0 ? "success" : "warning"),
                cifra(mes, "últimos 30 días", Feather.BAR_CHART_2, "accent"),
                cifra(reincidentes, reincidentes == 1 ? "persona con más de uno" : "personas con más de uno", Feather.USERS,
                        reincidentes == 0 ? "success" : "danger"));
    }

    private static Node cifra(long n, String texto, org.kordamp.ikonli.Ikon icono, String variante) {
        Label ic = new Label(null, new FontIcon(icono));
        ic.getStyleClass().addAll("bitacora-icono", "grande", variante);
        Label num = new Label(String.valueOf(n));
        num.getStyleClass().add("empresa-cifra");
        Label t = new Label(texto);
        t.getStyleClass().add("fila-sub");
        HBox h = new HBox(12, ic, new VBox(0, num, t));
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("incidente-cifra");
        HBox.setHgrow(h, Priority.ALWAYS);
        h.setMaxWidth(Double.MAX_VALUE);
        return h;
    }

    private void pintarLinea() {
        String t = buscar.getText() == null ? "" : buscar.getText().toLowerCase().trim();
        List<Incidente> visibles = datos.stream().filter(i -> t.isEmpty()
                || (i.descripcion() + " " + Objects.toString(i.personaNombre(), "") + " " + i.reportadoPorNombre())
                .toLowerCase().contains(t)).toList();
        listaTitulo.setText(visibles.size() == datos.size()
                ? "Línea de tiempo, del más reciente al más antiguo"
                : visibles.size() + " de " + datos.size() + " incidentes coinciden");
        nodos.clear();
        if (visibles.isEmpty()) {
            linea.getChildren().setAll(datos.isEmpty()
                    ? Ui.vacio(Feather.SHIELD, "Sin incidentes registrados", "Cuando un supervisor reporte un incidente aparecerá aquí.")
                    : Ui.vacio(Feather.SEARCH, "Ningún incidente coincide", "Pruebe con otra persona, reportante o palabra."));
            return;
        }
        linea.getChildren().clear();
        LocalDate dia = null;
        for (Incidente i : visibles) {
            LocalDate d = i.fecha() == null ? null : i.fecha().toLocalDate();
            if (d != null && !d.equals(dia)) {
                dia = d;
                Label l = new Label(nombreDia(d));
                l.getStyleClass().add("incidente-dia");
                linea.getChildren().add(l);
            }
            linea.getChildren().add(tarjeta(i));
        }
    }

    private static String nombreDia(LocalDate d) {
        if (d.equals(LocalDate.now())) {
            return "Hoy";
        }
        if (d.equals(LocalDate.now().minusDays(1))) {
            return "Ayer";
        }
        String s = d.format(DIA);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Punto en la línea + tarjeta con persona, hora, extracto y reportante. */
    private Node tarjeta(Incidente i) {
        Region punto = new Region();
        punto.getStyleClass().add("incidente-punto");
        Region trazo = new Region();
        trazo.getStyleClass().add("incidente-trazo");
        VBox.setVgrow(trazo, Priority.ALWAYS);
        VBox riel = new VBox(punto, trazo);
        riel.setAlignment(Pos.TOP_CENTER);
        riel.setMinWidth(22);

        Label quien = new Label(Objects.requireNonNullElse(i.personaNombre(), "Persona sin registrar"));
        quien.getStyleClass().add("fila-nombre");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label hora = new Label(i.fecha() == null ? "" : i.fecha().format(Fx.HORA));
        hora.getStyleClass().add("fila-sub");
        HBox cab = new HBox(10, Ui.avatar(null, quien.getText(), 30), quien, sp, hora);
        cab.setAlignment(Pos.CENTER_LEFT);
        Label extracto = new Label(i.descripcion());
        extracto.getStyleClass().add("incidente-extracto");
        extracto.setWrapText(true);
        extracto.setMaxHeight(42);
        Label rep = new Label("Reportó " + i.reportadoPorNombre() + " · visita #" + i.visitaId(), new FontIcon(Feather.FLAG));
        rep.getStyleClass().add("fila-sub");
        VBox caja = new VBox(8, cab, extracto, rep);
        caja.getStyleClass().add("incidente-tarjeta");
        HBox.setHgrow(caja, Priority.ALWAYS);
        caja.setFocusTraversable(true);
        caja.setAccessibleText("Incidente de " + quien.getText() + " a las " + hora.getText() + ". " + i.descripcion());
        caja.pseudoClassStateChanged(ELEGIDA, elegido != null && elegido.id().equals(i.id()));
        caja.setOnMouseClicked(e -> elegir(i));
        caja.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER, SPACE -> elegir(i);
                default -> { }
            }
        });
        nodos.put(i.id(), caja);
        HBox fila = new HBox(10, riel, caja);
        fila.setPadding(new javafx.geometry.Insets(0, 0, 10, 0));
        return fila;
    }

    private void elegir(Incidente i) {
        elegido = i;
        nodos.forEach((id, n) -> n.pseudoClassStateChanged(ELEGIDA, id.equals(i.id())));
        pintarDetalle();
    }

    private void pintarDetalle() {
        Incidente i = elegido;
        if (i == null) {
            detalle.getChildren().setAll(Ui.vacio(Feather.MOUSE_POINTER, "Elija un incidente",
                    "Verá el relato completo, quién lo reportó y si la persona tiene otros incidentes."));
            return;
        }
        Label titulo = new Label("Incidente #" + i.id());
        titulo.getStyleClass().add("title-3");
        Label fecha = new Label(i.fecha() == null ? "" : Fx.fecha(i.fecha()), new FontIcon(Feather.CLOCK));
        fecha.getStyleClass().addAll("badge", "neutral");
        Label visita = new Label("Visita #" + i.visitaId(), new FontIcon(Feather.HASH));
        visita.getStyleClass().addAll("badge", "neutral");
        HBox chips = new HBox(8, fecha, visita);

        String nombre = Objects.requireNonNullElse(i.personaNombre(), "Persona sin registrar");
        Label pn = new Label(nombre);
        pn.getStyleClass().add("fila-nombre");
        Label pr = new Label("Persona involucrada");
        pr.getStyleClass().add("fila-sub");
        HBox persona = new HBox(12, Ui.avatar(null, nombre, 44), new VBox(1, pn, pr));
        persona.setAlignment(Pos.CENTER_LEFT);
        persona.getStyleClass().add("incidente-persona");

        Label relatoT = new Label("Lo ocurrido");
        relatoT.getStyleClass().add("fila-sub");
        Label relato = new Label(i.descripcion());
        relato.setWrapText(true);
        relato.getStyleClass().add("incidente-relato");

        Label reporta = new Label("Reportado por " + i.reportadoPorNombre(), new FontIcon(Feather.FLAG));
        reporta.getStyleClass().add("fila-sub");

        detalle.getChildren().setAll(new VBox(8, titulo, chips), persona, new VBox(6, relatoT, relato), reporta);

        List<Incidente> otros = datos.stream().filter(x -> !x.id().equals(i.id()) && Objects.equals(x.personaNombre(), i.personaNombre())).toList();
        if (!otros.isEmpty()) {
            Label ot = new Label(otros.size() == 1 ? "Otro incidente de esta persona" : otros.size() + " incidentes más de esta persona");
            ot.getStyleClass().addAll("badge", "danger");
            VBox lista = new VBox(6);
            otros.forEach(x -> {
                Button b = new Button("#" + x.id() + " · " + (x.fecha() == null ? "" : Fx.fecha(x.fecha())));
                b.getStyleClass().addAll("flat", "small");
                b.setOnAction(e -> elegir(x));
                lista.getChildren().add(b);
            });
            detalle.getChildren().add(new VBox(8, ot, lista));
        }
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
        Exportador.exportar(linea.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteIncidentes(),
                f, "incidentes");
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
    }
}
