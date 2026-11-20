package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Visita;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.util.Duration;
import org.kordamp.ikonli.material2.Material2AL;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Recuento instantáneo de quién está dentro (resuelve el problema de seguridad n.º 1 del enunciado). */
public class EvacuacionController implements Disposable {

    private final AppContext ctx;
    private final ObservableList<Visita> datos = FXCollections.observableArrayList();
    private EventBus.Subscription sub;
    private Timeline reloj;

    @FXML private Label contador;
    @FXML private Label actualizado;
    @FXML private FlowPane porEmpresa;
    @FXML private TextField filtro;
    @FXML private TableView<Visita> tabla;
    @FXML private TableColumn<Visita, String> colNombre;
    @FXML private TableColumn<Visita, String> colDoc;
    @FXML private TableColumn<Visita, String> colTipo;
    @FXML private TableColumn<Visita, String> colEmpresa;
    @FXML private TableColumn<Visita, String> colEntrada;
    @FXML private TableColumn<Visita, String> colPlaca;

    public EvacuacionController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        Fx.col(colNombre, Visita::personaNombre);
        Fx.col(colDoc, Visita::personaDocumento);
        Fx.col(colTipo, Visita::tipoPersona);
        Fx.col(colEmpresa, Visita::empresaDestinoNombre);
        Fx.col(colEntrada, v -> v.fechaEntrada());
        Fx.col(colPlaca, Visita::vehiculoPlaca);

        FilteredList<Visita> filtrada = new FilteredList<>(datos);
        filtro.textProperty().addListener((o, a, t) -> filtrada.setPredicate(v -> t == null || t.isBlank()
                || (v.personaNombre() + v.personaDocumento() + v.empresaDestinoNombre()).toLowerCase().contains(t.toLowerCase())));
        SortedList<Visita> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        tabla.setPlaceholder(new Label("Nadie dentro del complejo."));

        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::cargar));
        reloj = new Timeline(new KeyFrame(Duration.seconds(30), e -> cargar()));
        reloj.setCycleCount(Timeline.INDEFINITE);
        reloj.play();
        cargar();
    }

    private void cargar() {
        Fx.async(() -> ctx.accesoService().personasDentro(), lista -> {
            datos.setAll(lista);
            contador.setText(String.valueOf(lista.size()));
            actualizado.setText("Actualizado " + LocalDateTime.now().format(Fx.HORA) + " · se actualiza automáticamente");
            Map<String, Long> conteo = lista.stream().collect(Collectors.groupingBy(
                    v -> Optional.ofNullable(v.empresaDestinoNombre()).orElse("Sin empresa"), TreeMap::new, Collectors.counting()));
            porEmpresa.getChildren().setAll(conteo.entrySet().stream().map(en -> {
                var k = Ui.kpi(Material2AL.BUSINESS, en.getKey(), "danger");
                Ui.setKpi(k, en.getValue());
                return k;
            }).toList());
        });
    }

    @FXML
    private void onPdf() {
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteEvacuacion(),
                new PdfReportExporter(), "evacuacion");
    }

    @FXML
    private void onCsv() {
        Exportador.exportar(tabla.getScene().getWindow(), ctx.reporteService(), () -> ctx.reporteService().reporteEvacuacion(),
                new CsvReportExporter(), "evacuacion");
    }

    @Override
    public void dispose() {
        if (sub != null) {
            sub.close();
        }
        if (reloj != null) {
            reloj.stop();
        }
    }
}
