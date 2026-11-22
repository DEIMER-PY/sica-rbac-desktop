package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Visita;
import com.acme.sica.report.CsvReportExporter;
import com.acme.sica.report.PdfReportExporter;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Exportador;
import com.acme.sica.view.Filtros;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Paleta;
import com.acme.sica.view.Ui;
import com.acme.sica.view.plano.EstadoPlano;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.SetChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Modo evacuación como pase de lista (problema de seguridad n.º 1 del enunciado):
 * <ol>
 *   <li>En reposo muestra quién está dentro y permite dar la alarma (real o simulacro).</li>
 *   <li>Al iniciar, todos los puestos reciben la alerta y aquí se confirma a cada persona en el punto de encuentro.</li>
 *   <li>El recuento y el plano muestran solo a quienes faltan; al llegar a cero se ve «Todos a salvo».</li>
 * </ol>
 */
public class EvacuacionController implements Disposable {

    private final AppContext ctx;
    private final SesionEvacuacion sesion = SesionEvacuacion.get();
    private final ObservableList<Visita> datos = FXCollections.observableArrayList();
    private final Map<Integer, Integer> indiceEmpresa = new HashMap<>();
    private final InvalidationListener alCambiarEstado = o -> pintarEstado();
    private final SetChangeListener<Integer> alConfirmar = c -> alCambiarPaseDeLista();
    private FilteredList<Visita> filtrada;
    private SortedList<Visita> ordenada;
    private Comparator<Visita> orden;
    private Runnable aplicar = () -> { };
    private List<Empresa> empresas = List.of();
    /** Edificio elegido en el resumen para filtrar el pase de lista (null = todos). */
    private Integer edificioFiltro;
    private EventBus.Subscription sub;
    private Timeline segundero;
    private Timeline recarga;
    private PlanoEnVivo planoEnVivo;

    @FXML private HBox barraEstado;
    @FXML private FontIcon estadoIcono;
    @FXML private Label estadoTitulo;
    @FXML private Label estadoTexto;
    @FXML private Label cronometro;
    @FXML private CheckBox simulacroCheck;
    @FXML private Button iniciarButton;
    @FXML private Button finalizarButton;
    @FXML private VBox panelRecuento;
    @FXML private Label recuentoEtiqueta;
    @FXML private Label contador;
    @FXML private Label recuentoTexto;
    @FXML private ProgressBar progreso;
    @FXML private Label aSalvoTexto;
    @FXML private Label actualizado;
    @FXML private Label planoTitulo;
    @FXML private Label planoNota;
    @FXML private javafx.scene.layout.FlowPane edificios;
    @FXML private Button quitarFiltro;
    @FXML private Label listaAyuda;
    @FXML private TextField filtro;
    @FXML private CheckBox soloPendientes;
    @FXML private ListView<Visita> lista;

    public EvacuacionController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        new Filtros().texto(filtro).casilla(soloPendientes).colocarTras(soloPendientes);

        filtrada = new FilteredList<>(datos);
        aplicar = () -> {
            String t = filtro.getText() == null ? "" : filtro.getText().toLowerCase().trim();
            boolean pendientes = soloPendientes.isSelected();
            Integer edificio = edificioFiltro;
            filtrada.setPredicate(v -> (!pendientes || !sesion.aSalvo.contains(v.id()))
                    && (edificio == null || edificio.equals(v.empresaDestinoId())) && (t.isEmpty()
                    || (v.personaNombre() + " " + v.personaDocumento() + " " + v.empresaDestinoNombre()).toLowerCase().contains(t)));
        };
        filtro.textProperty().addListener((o, a, b) -> aplicar.run());
        soloPendientes.selectedProperty().addListener((o, a, b) -> aplicar.run());
        // Agrupado por edificio (en el orden de las placas A, B, C…); en cada uno, primero quienes faltan
        orden = Comparator.<Visita>comparingInt(v -> indiceEmpresa.getOrDefault(v.empresaDestinoId(), Integer.MAX_VALUE))
                .thenComparing(v -> Objects.toString(v.empresaDestinoNombre(), ""))
                .thenComparing(v -> sesion.activa.get() && sesion.aSalvo.contains(v.id()))
                .thenComparing(Visita::personaNombre);
        ordenada = new SortedList<>(filtrada, orden);
        lista.setItems(ordenada);
        lista.setCellFactory(lv -> new PersonaCell());
        lista.setPlaceholder(Ui.vacio(Feather.CHECK_CIRCLE, "Nadie dentro del complejo",
                "Todas las personas registradas ya salieron. El complejo está despejado."));
        lista.setOnKeyPressed(e -> {
            Visita v = lista.getSelectionModel().getSelectedItem();
            if (v != null && sesion.activa.get() && (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.ENTER)) {
                // tras marcar, la selección queda en la misma posición: la siguiente persona por confirmar
                int pos = lista.getSelectionModel().getSelectedIndex();
                alternar(v);
                if (!lista.getItems().isEmpty()) {
                    int nueva = Math.min(pos, lista.getItems().size() - 1);
                    lista.getSelectionModel().clearAndSelect(nueva);
                    lista.scrollTo(Math.max(0, nueva - 3));
                }
                e.consume();
            }
        });

        planoEnVivo = new PlanoEnVivo(ctx, null).alCambiar(this::recordarEdificios);
        Ui.show(quitarFiltro, false);

        sesion.activa.addListener(alCambiarEstado);
        sesion.simulacro.addListener(alCambiarEstado);
        sesion.aSalvo.addListener(alConfirmar);
        segundero = new Timeline(new KeyFrame(Duration.seconds(1), e -> pintarCronometro()));
        segundero.setCycleCount(Animation.INDEFINITE);
        segundero.play();

        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::cargar));
        recarga = new Timeline(new KeyFrame(Duration.seconds(30), e -> cargar()));
        recarga.setCycleCount(Animation.INDEFINITE);
        recarga.play();
        pintarEstado();
        cargar();
    }

    private void recordarEdificios(EstadoPlano e) {
        empresas = e.empresas();
        indiceEmpresa.clear();
        for (int i = 0; i < empresas.size(); i++) {
            indiceEmpresa.put(empresas.get(i).id(), i);
        }
        reordenar();
        pintarEdificios();
    }

    private void cargar() {
        Fx.async(() -> ctx.accesoService().personasDentro(), dentro -> {
            datos.setAll(dentro);
            // quien ya salió por portería deja de contar en el pase de lista
            sesion.aSalvo.retainAll(dentro.stream().map(Visita::id).toList());
            actualizado.setText("Actualizado " + LocalDateTime.now().format(Fx.HORA) + " · se actualiza solo");
            pintarRecuento();
        });
        planoEnVivo.cargar();
    }

    private void alCambiarPaseDeLista() {
        reordenar();
        pintarRecuento();
        planoEnVivo.cargar();
    }

    /** El orden y el filtro dependen del pase de lista: se recalculan cuando alguien se marca. */
    private void reordenar() {
        aplicar.run();
        ordenada.setComparator(null);
        ordenada.setComparator(orden);
        lista.refresh();
    }

    // ---------- Estado: reposo / en curso / completa ----------

    private void pintarEstado() {
        boolean activa = sesion.activa.get();
        boolean simulacro = sesion.simulacro.get();
        barraEstado.getStyleClass().removeAll("reposo", "activa", "simulacro", "completa");
        barraEstado.getStyleClass().add(!activa ? "reposo" : simulacro ? "simulacro" : "activa");
        Ui.show(simulacroCheck, !activa);
        Ui.show(iniciarButton, !activa);
        Ui.show(finalizarButton, activa);
        Ui.show(cronometro, activa);
        planoTitulo.setText(activa ? "Edificios por evacuar" : "Ocupación por edificio");
        planoNota.setText(activa ? "En rojo, los edificios con personas sin confirmar. Pulse uno para pasar lista solo ahí."
                : "Pulse un edificio para ver solo a quienes están en él.");
        listaAyuda.setText(activa ? "Marque a cada persona al llegar al punto de encuentro (clic o barra espaciadora)"
                : "Personas dentro del complejo en este momento");
        Ui.show(soloPendientes, activa);
        if (!activa) {
            soloPendientes.setSelected(false);
        }
        reordenar();
        pintarCronometro();
        pintarRecuento();
        planoEnVivo.cargar();
    }

    private void pintarCronometro() {
        if (!sesion.activa.get()) {
            estadoIcono.setIconCode(Feather.SHIELD);
            estadoTitulo.setText("Sin evacuación en curso");
            estadoTexto.setText("Al iniciar, todos los puestos reciben la alerta y aquí podrá pasar lista en el punto de encuentro.");
            return;
        }
        boolean simulacro = sesion.simulacro.get();
        estadoIcono.setIconCode(simulacro ? Feather.ACTIVITY : Feather.ALERT_TRIANGLE);
        estadoTitulo.setText(simulacro ? "Simulacro de evacuación en curso" : "Evacuación en curso");
        LocalDateTime inicio = sesion.inicio.get();
        String quien = sesion.iniciadaPor.get();
        estadoTexto.setText("Alarma a las " + (inicio == null ? "—" : inicio.format(Fx.HORA))
                + (quien == null ? "" : " por " + quien)
                + ". Confirme a cada persona en el punto de encuentro y finalice cuando no falte nadie.");
        cronometro.setText(SesionEvacuacion.reloj(sesion.segundos()));
    }

    /** Resumen por edificio: placa, nombre, faltan / dentro y barra de avance del pase de lista. */
    private void pintarEdificios() {
        boolean activa = sesion.activa.get();
        Map<Integer, List<Visita>> porEmpresa = datos.stream()
                .filter(v -> v.empresaDestinoId() != null)
                .collect(java.util.stream.Collectors.groupingBy(Visita::empresaDestinoId));
        edificios.getChildren().clear();
        for (int i = 0; i < empresas.size(); i++) {
            Empresa e = empresas.get(i);
            List<Visita> dentro = porEmpresa.getOrDefault(e.id(), List.of());
            long salvo = dentro.stream().filter(v -> sesion.aSalvo.contains(v.id())).count();
            long faltan = dentro.size() - salvo;
            if (activa && dentro.isEmpty()) {
                continue;   // durante la evacuación solo importan los edificios con gente
            }
            Label placa = new Label(EstadoPlano.codigo(i));
            placa.getStyleClass().add("edificio-placa");
            placa.setStyle("-fx-background-color: " + Paleta.edificio(i) + ";");
            Label nombre = new Label(e.nombre());
            nombre.getStyleClass().add("edificio-nombre");
            nombre.setMinWidth(0);
            String texto = dentro.isEmpty() ? "Sin ocupantes"
                    : !activa ? dentro.size() + (dentro.size() == 1 ? " persona dentro" : " personas dentro")
                    : faltan == 0 ? "Despejado · " + salvo + " a salvo"
                    : "Faltan " + faltan + " de " + dentro.size();
            Label estado = new Label(texto);
            estado.getStyleClass().add("evac-edificio-estado");
            VBox textos = new VBox(1, nombre, estado);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);
            HBox cabeza = new HBox(10, placa, textos);
            cabeza.setAlignment(Pos.CENTER_LEFT);
            ProgressBar barra = new ProgressBar(dentro.isEmpty() ? 0 : activa ? (double) salvo / dentro.size() : 1);
            barra.setMaxWidth(Double.MAX_VALUE);
            barra.getStyleClass().add("evac-progreso");
            Button b = new Button(null, new VBox(10, cabeza, barra));
            b.getStyleClass().add("evac-edificio");
            if (activa && !dentro.isEmpty()) {
                b.getStyleClass().add(faltan > 0 ? "pendiente" : "despejado");
            }
            if (e.id().equals(edificioFiltro)) {
                b.getStyleClass().add("elegido");
            }
            b.setPrefWidth(225);
            if (dentro.isEmpty()) {
                // no se deshabilita (atenuaría el texto dos veces): se ve más suave y no filtra
                b.getStyleClass().add("vacio");
                b.setFocusTraversable(false);
            }
            b.setAccessibleText("Edificio " + placa.getText() + ", " + e.nombre() + ": " + texto + ". Pulse para filtrar el pase de lista.");
            b.setOnAction(ev -> {
                if (dentro.isEmpty()) {
                    return;
                }
                edificioFiltro = e.id().equals(edificioFiltro) ? null : e.id();
                Ui.show(quitarFiltro, edificioFiltro != null);
                aplicar.run();
                pintarEdificios();
            });
            edificios.getChildren().add(b);
        }
    }

    @FXML
    private void onVerTodos() {
        edificioFiltro = null;
        Ui.show(quitarFiltro, false);
        aplicar.run();
        pintarEdificios();
    }

    private void pintarRecuento() {
        pintarEdificios();
        int total = datos.size();
        long aSalvo = datos.stream().filter(v -> sesion.aSalvo.contains(v.id())).count();
        long faltan = total - aSalvo;
        boolean activa = sesion.activa.get();
        boolean completa = activa && total > 0 && faltan == 0;
        panelRecuento.getStyleClass().removeAll("completa", "reposo");
        if (completa) {
            panelRecuento.getStyleClass().add("completa");
        } else if (!activa) {
            panelRecuento.getStyleClass().add("reposo");
        }
        barraEstado.getStyleClass().remove("completa");
        finalizarButton.getStyleClass().removeAll("success", "button-outlined");
        // con todos a salvo, finalizar pasa a ser la acción principal
        finalizarButton.getStyleClass().add(completa || (activa && total == 0) ? "success" : "button-outlined");
        if (completa) {
            barraEstado.getStyleClass().add("completa");
        }
        if (!activa) {
            recuentoEtiqueta.setText("Dentro ahora");
            contador.setText(String.valueOf(total));
            recuentoTexto.setText(total == 1 ? "persona dentro del complejo" : "personas dentro del complejo");
            Ui.show(progreso, false);
            Ui.show(aSalvoTexto, false);
            return;
        }
        Ui.show(progreso, true);
        Ui.show(aSalvoTexto, true);
        progreso.setProgress(total == 0 ? 1 : (double) aSalvo / total);
        if (completa || total == 0) {
            recuentoEtiqueta.setText("Pase de lista completo");
            contador.setText("✓");
            recuentoTexto.setText(total == 0 ? "No había nadie dentro" : "Todos a salvo en " + SesionEvacuacion.reloj(sesion.segundos()));
            aSalvoTexto.setText(aSalvo + " de " + total + " confirmadas. Ya puede finalizar la evacuación.");
        } else {
            recuentoEtiqueta.setText("Por confirmar");
            contador.setText(String.valueOf(faltan));
            recuentoTexto.setText("de " + total + (total == 1 ? " persona dentro" : " personas dentro"));
            aSalvoTexto.setText(aSalvo + (aSalvo == 1 ? " persona a salvo" : " personas a salvo"));
        }
        contador.setAccessibleText(recuentoEtiqueta.getText() + ": " + contador.getText() + " " + recuentoTexto.getText());
    }

    // ---------- Acciones ----------

    @FXML
    private void onIniciar() {
        boolean simulacro = simulacroCheck.isSelected();
        boolean ok = simulacro
                ? Fx.confirmar("¿Iniciar el simulacro de evacuación?",
                "Todos los puestos verán el aviso de simulacro y podrá pasar lista a las " + datos.size() + " personas dentro.")
                : Fx.confirmarPeligro("¿Dar la alarma de evacuación?",
                "Todos los puestos verán la alerta de evacuación real. Quedará registrado en la bitácora con su nombre y la hora.",
                "Iniciar evacuación");
        if (!ok) {
            return;
        }
        Fx.async(() -> ctx.reporteService().iniciarEvacuacion(simulacro), n -> {
            sesion.iniciar(LocalDateTime.now(), simulacro, ctx.session().usuario().map(u -> u.nombre()).orElse(null));
            Avisos.mostrar(simulacro ? Avisos.Tipo.ADVERTENCIA : Avisos.Tipo.ALERTA,
                    simulacro ? "Simulacro iniciado" : "Evacuación iniciada",
                    "Se avisó a todos los puestos. Hay " + n + (n == 1 ? " persona" : " personas") + " por confirmar.", null, null);
            Platform.runLater(lista::requestFocus);
        }, err -> {
            Fx.error(err);
            SesionEvacuacion.get().conectar(ctx);   // otro puesto pudo iniciarla: sincroniza
        });
    }

    @FXML
    private void onFinalizar() {
        int total = datos.size();
        int aSalvo = (int) datos.stream().filter(v -> sesion.aSalvo.contains(v.id())).count();
        int faltan = total - aSalvo;
        boolean ok = faltan == 0
                ? Fx.confirmar("¿Finalizar la evacuación?", "Las " + total + " personas fueron confirmadas a salvo. "
                + "El resultado y la duración quedarán en la bitácora.")
                : Fx.confirmarPeligro((faltan == 1 ? "Aún falta 1 persona" : "Aún faltan " + faltan + " personas") + " por confirmar",
                "Si finaliza ahora, quedará registrado que no se confirmó a " + (faltan == 1 ? "esa persona" : "esas personas")
                        + ". Verifique primero con los brigadistas.", "Finalizar de todos modos");
        if (!ok) {
            return;
        }
        boolean simulacro = sesion.simulacro.get();
        long segundos = sesion.segundos();
        Fx.async(() -> ctx.reporteService().finalizarEvacuacion(simulacro, aSalvo, faltan, segundos), r -> {
            sesion.terminar();
            Avisos.mostrar(faltan == 0 ? Avisos.Tipo.EXITO : Avisos.Tipo.ADVERTENCIA,
                    simulacro ? "Simulacro finalizado" : "Evacuación finalizada",
                    aSalvo + " de " + total + " personas a salvo en " + SesionEvacuacion.reloj(segundos)
                            + (faltan == 0 ? "." : ". " + faltan + " sin confirmar quedaron registradas."), null, null);
        }, err -> {
            Fx.error(err);
            SesionEvacuacion.get().conectar(ctx);
        });
    }

    private void alternar(Visita v) {
        if (!sesion.aSalvo.remove(v.id())) {
            sesion.aSalvo.add(v.id());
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

    private void exportar(ReportExporter formato) {
        List<Integer> aSalvo = List.copyOf(sesion.aSalvo);
        boolean conPaseDeLista = sesion.activa.get();
        Exportador.exportar(lista.getScene().getWindow(), ctx.reporteService(),
                () -> conPaseDeLista ? ctx.reporteService().reporteEvacuacion(aSalvo) : ctx.reporteService().reporteEvacuacion(),
                formato, conPaseDeLista ? "pase-de-lista" : "evacuacion");
    }

    @Override
    public void dispose() {
        sesion.activa.removeListener(alCambiarEstado);
        sesion.simulacro.removeListener(alCambiarEstado);
        sesion.aSalvo.removeListener(alConfirmar);
        if (sub != null) {
            sub.close();
        }
        segundero.stop();
        recarga.stop();
        planoEnVivo.dispose();
    }

    /** Fila del pase de lista: persona, edificio (placa y color del plano), hora de entrada y botón «A salvo». */
    private final class PersonaCell extends ListCell<Visita> {
        private final ToggleButton marcar = new ToggleButton();
        private final Label nombre = new Label();
        private final Label detalle = new Label();
        private final Label placa = new Label();
        private final Label empresa = new Label();
        private final Label entrada = new Label();
        private final StackPane avatar = new StackPane();
        private final HBox fila;
        private final Label grupo = new Label();
        private final VBox caja;

        PersonaCell() {
            setPrefWidth(0);
            nombre.getStyleClass().add("pase-nombre");
            detalle.getStyleClass().add("muted");
            placa.getStyleClass().add("placa-mini");
            placa.setMinWidth(USE_PREF_SIZE);
            empresa.getStyleClass().add("pase-empresa");
            entrada.getStyleClass().add("muted");
            entrada.setMinWidth(USE_PREF_SIZE);
            marcar.getStyleClass().add("pase-marcar");
            marcar.setMinWidth(150);   // mismo ancho con «Marcar a salvo» y «A salvo»: columnas alineadas
            marcar.setFocusTraversable(false);   // la fila se marca con espacio; el botón es para el ratón
            marcar.setOnAction(e -> {
                if (getItem() != null) {
                    alternar(getItem());
                }
            });
            VBox textos = new VBox(2, nombre, detalle);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);
            HBox edificio = new HBox(8, placa, empresa);
            edificio.setAlignment(Pos.CENTER_LEFT);
            edificio.setMinWidth(200);
            edificio.setPrefWidth(240);
            fila = new HBox(14, avatar, textos, edificio, entrada, marcar);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("pase-fila");
            grupo.getStyleClass().add("pase-grupo");
            grupo.setMaxWidth(Double.MAX_VALUE);
            caja = new VBox(4, grupo, fila);
        }

        /** Cabecera «A · NovaTech Solutions — 1 de 3 a salvo» en la primera fila de cada edificio. */
        private boolean primeraDelEdificio(Visita v) {
            int i = getIndex();
            if (i <= 0 || getListView() == null || i > getListView().getItems().size() - 1) {
                return true;
            }
            return !Objects.equals(getListView().getItems().get(i - 1).empresaDestinoId(), v.empresaDestinoId());
        }

        @Override
        protected void updateItem(Visita v, boolean empty) {
            super.updateItem(v, empty);
            getStyleClass().remove("a-salvo");
            if (empty || v == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            boolean activa = sesion.activa.get();
            boolean seguro = sesion.aSalvo.contains(v.id());
            avatar.getChildren().setAll(Ui.avatar(v.personaFoto(), v.personaNombre(), 38));
            nombre.setText(v.personaNombre());
            detalle.setText("Doc. " + v.personaDocumento() + (v.tipoPersona() == null ? "" : " · " + v.tipoPersona()));
            Integer i = indiceEmpresa.get(v.empresaDestinoId());
            placa.setText(i == null ? "·" : EstadoPlano.codigo(i));
            placa.setStyle(i == null ? "" : "-fx-background-color: " + Paleta.edificio(i) + ";");
            empresa.setText(Objects.toString(v.empresaDestinoNombre(), "Sin empresa"));
            entrada.setText(v.fechaEntrada() == null ? "" : "Entró " + v.fechaEntrada().format(Fx.HORA));
            Ui.show(marcar, activa);
            marcar.setSelected(seguro);
            marcar.setText(seguro ? "A salvo" : "Marcar a salvo");
            marcar.setGraphic(new FontIcon(seguro ? Feather.CHECK_CIRCLE : Feather.CIRCLE));
            if (activa && seguro) {
                getStyleClass().add("a-salvo");
            }
            boolean cabecera = primeraDelEdificio(v);
            if (cabecera) {
                List<Visita> mismos = datos.stream().filter(x -> Objects.equals(x.empresaDestinoId(), v.empresaDestinoId())).toList();
                long salvo = mismos.stream().filter(x -> sesion.aSalvo.contains(x.id())).count();
                grupo.setText(placa.getText() + " · " + empresa.getText() + "  —  "
                        + (activa ? salvo + " de " + mismos.size() + " a salvo"
                        : mismos.size() + (mismos.size() == 1 ? " persona" : " personas")));
            }
            Ui.show(grupo, cabecera);
            setGraphic(caja);
            setAccessibleText(v.personaNombre() + ", " + empresa.getText()
                    + (activa ? (seguro ? ", a salvo" : ", por confirmar. Pulse espacio para marcar a salvo") : ""));
        }
    }
}
