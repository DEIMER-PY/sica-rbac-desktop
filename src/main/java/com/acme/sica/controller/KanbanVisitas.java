package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Avisos;
import com.acme.sica.view.Dialogos;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Fx;
import com.acme.sica.view.Ui;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Kanban del día: las visitas pasan de «Por aprobar» a «Esperados», a «Dentro» y a «Salieron». Cada tarjeta se
 * puede arrastrar a la columna siguiente o mover con su botón (teclado); el paso llama al mismo servicio auditado
 * que usan Portería y Solicitudes, así que respeta permisos y la máquina de estados de la visita.
 */
final class KanbanVisitas implements Disposable {

    private static final PseudoClass DESTINO = PseudoClass.getPseudoClass("destino");
    private static final PseudoClass ARRASTRANDO = PseudoClass.getPseudoClass("arrastrando");

    /** Columnas del tablero, en orden de avance. */
    enum Columna {
        POR_APROBAR("Por aprobar", "warning", Feather.INBOX, "Nadie espera aprobación."),
        ESPERADOS("Esperados", "accent", Feather.CALENDAR, "Ningún invitado aprobado por llegar."),
        DENTRO("Dentro", "success", Feather.LOG_IN, "Nadie dentro del complejo."),
        SALIERON("Salieron hoy", "neutral", Feather.LOG_OUT, "Todavía no ha salido nadie hoy.");

        final String titulo;
        final String variante;
        final Ikon icono;
        final String vacio;

        Columna(String titulo, String variante, Ikon icono, String vacio) {
            this.titulo = titulo;
            this.variante = variante;
            this.icono = icono;
            this.vacio = vacio;
        }

        Columna siguiente() {
            return this == SALIERON ? null : values()[ordinal() + 1];
        }
    }

    private final AppContext ctx;
    private final Runnable alCambiar;
    private final HBox raiz = new HBox(12);
    private final Map<Columna, VBox> listas = new EnumMap<>(Columna.class);
    private final Map<Columna, Label> conteos = new EnumMap<>(Columna.class);
    private final Map<Columna, VBox> columnas = new EnumMap<>(Columna.class);
    private final Map<Integer, Visita> porId = new LinkedHashMap<>();
    private final EventBus.Subscription sub;
    private Columna origenArrastre;

    KanbanVisitas(AppContext ctx, Runnable alCambiar) {
        this.ctx = ctx;
        this.alCambiar = alCambiar;
        raiz.getStyleClass().add("kanban");
        for (Columna c : Columna.values()) {
            raiz.getChildren().add(columna(c));
        }
        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::cargar));
    }

    /** El kanban muestra visitas: requiere poder consultarlas. */
    static boolean disponible(AppContext ctx) {
        return ctx.session().puede(Permiso.VER_VISITAS);
    }

    Node vista() {
        return raiz;
    }

    void cargar() {
        boolean verDentro = ctx.session().puede(Permiso.MODO_EVACUACION);
        Fx.async(() -> {
            LocalDate hoy = LocalDate.now();
            LocalDateTime inicio = hoy.atStartOfDay();
            List<Visita> recientes = ctx.accesoService().visitas(inicio.minusDays(2), inicio.plusDays(1));
            Map<Columna, List<Visita>> m = new EnumMap<>(Columna.class);
            m.put(Columna.POR_APROBAR, ordenar(ctx.accesoService().pendientes(), Visita::creadoEn));
            List<Visita> esperados = new ArrayList<>(ctx.accesoService().programadas().stream()
                    .filter(v -> v.fechaProgramada() == null || !v.fechaProgramada().toLocalDate().isAfter(hoy)).toList());
            recientes.stream().filter(v -> v.estado() == EstadoVisita.APROBADO)
                    .filter(v -> esperados.stream().noneMatch(x -> x.id().equals(v.id()))).forEach(esperados::add);
            m.put(Columna.ESPERADOS, ordenar(esperados, v -> v.fechaProgramada() != null ? v.fechaProgramada() : v.creadoEn()));
            m.put(Columna.DENTRO, ordenar(verDentro ? ctx.accesoService().personasDentro()
                    : recientes.stream().filter(v -> v.estado() == EstadoVisita.DENTRO).toList(), Visita::fechaEntrada));
            m.put(Columna.SALIERON, ordenar(recientes.stream()
                    .filter(v -> v.fechaSalida() != null && v.fechaSalida().toLocalDate().equals(hoy)).toList(),
                    Visita::fechaSalida).reversed());
            return m;
        }, this::pintar, err -> { });
    }

    private static List<Visita> ordenar(List<Visita> l, Function<Visita, LocalDateTime> clave) {
        return l.stream().sorted(Comparator.comparing(clave, Comparator.nullsLast(Comparator.naturalOrder()))).toList();
    }

    private void pintar(Map<Columna, List<Visita>> m) {
        porId.clear();
        m.forEach((c, vs) -> {
            vs.forEach(v -> porId.put(v.id(), v));
            conteos.get(c).setText(String.valueOf(vs.size()));
            VBox lista = listas.get(c);
            if (vs.isEmpty()) {
                Label vacio = new Label(c.vacio);
                vacio.getStyleClass().add("kanban-vacio");
                vacio.setWrapText(true);
                lista.getChildren().setAll(vacio);
            } else {
                lista.getChildren().setAll(vs.stream().map(v -> tarjeta(v, c)).toList());
            }
        });
    }

    // ------------------------------------------------------------------ columnas

    private Node columna(Columna c) {
        FontIcon icono = new FontIcon(c.icono);
        Label titulo = new Label(c.titulo, icono);
        titulo.getStyleClass().add("kanban-titulo");
        Label conteo = new Label("0");
        conteo.getStyleClass().addAll("badge", c.variante);
        conteos.put(c, conteo);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox cabeza = new HBox(8, titulo, sp, conteo);
        cabeza.setAlignment(Pos.CENTER_LEFT);

        VBox lista = new VBox(8);
        lista.getStyleClass().add("kanban-lista");
        listas.put(c, lista);
        ScrollPane sc = new ScrollPane(lista);
        sc.setFitToWidth(true);
        sc.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sc.getStyleClass().addAll("edge-to-edge", "kanban-scroll");
        sc.setMaxHeight(360);   // crece con las tarjetas hasta este tope; luego se desplaza
        VBox.setVgrow(sc, Priority.ALWAYS);

        VBox col = new VBox(10, cabeza, sc);
        col.getStyleClass().addAll("kanban-columna", "kanban-" + c.variante);
        HBox.setHgrow(col, Priority.ALWAYS);
        col.setMinWidth(0);
        col.setPrefWidth(240);
        columnas.put(c, col);

        // soltar: solo acepta tarjetas de la columna anterior (el siguiente paso válido de la visita)
        col.setOnDragOver(e -> {
            if (acepta(c) && e.getDragboard().hasString()) {
                e.acceptTransferModes(TransferMode.MOVE);
                col.pseudoClassStateChanged(DESTINO, true);
            }
            e.consume();
        });
        col.setOnDragExited(e -> col.pseudoClassStateChanged(DESTINO, false));
        col.setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            boolean ok = false;
            if (acepta(c) && db.hasString()) {
                Visita v = porId.get(Integer.valueOf(db.getString()));
                if (v != null) {
                    avanzar(v, c);
                    ok = true;
                }
            }
            e.setDropCompleted(ok);
            e.consume();
        });
        return col;
    }

    private boolean acepta(Columna destino) {
        return origenArrastre != null && origenArrastre.siguiente() == destino && puedeMover(origenArrastre);
    }

    /** ¿El rol puede mover tarjetas desde esta columna? */
    private boolean puedeMover(Columna desde) {
        return switch (desde) {
            case POR_APROBAR -> ctx.session().puede(Permiso.APROBAR_VISITA);
            case ESPERADOS -> ctx.session().puede(Permiso.REGISTRAR_VISITA);
            case DENTRO -> ctx.session().puede(Permiso.REGISTRAR_SALIDA);
            case SALIERON -> false;
        };
    }

    // ------------------------------------------------------------------ tarjetas

    private Node tarjeta(Visita v, Columna c) {
        Label nombre = new Label(v.personaNombre());
        nombre.getStyleClass().add("kanban-nombre");
        nombre.setMinWidth(0);
        Label empresa = new Label(Objects.requireNonNullElse(v.empresaDestinoNombre(), "Sin empresa"));
        empresa.getStyleClass().add("kanban-meta");
        empresa.setMinWidth(0);
        VBox textos = new VBox(1, nombre, empresa);
        textos.setMinWidth(0);
        HBox.setHgrow(textos, Priority.ALWAYS);
        Label hora = new Label(hora(v, c));
        hora.getStyleClass().add("kanban-hora");
        hora.setMinWidth(Region.USE_PREF_SIZE);
        HBox cabeza = new HBox(10, Ui.avatar(v.personaFoto(), v.personaNombre(), 32), textos, hora);
        cabeza.setAlignment(Pos.CENTER_LEFT);
        VBox caja = new VBox(8, cabeza);
        caja.getStyleClass().add("kanban-tarjeta");

        if (v.estado() == EstadoVisita.PENDIENTE_OLVIDO) {
            caja.getChildren().add(etiqueta("Carnet olvidado", "warning"));
        } else if (v.motivo() != null && !v.motivo().isBlank() && c != Columna.SALIERON) {
            Label motivo = new Label(v.motivo());
            motivo.getStyleClass().add("kanban-motivo");
            caja.getChildren().add(motivo);
        }
        if (c == Columna.SALIERON && v.estado() == EstadoVisita.CERRADA_SISTEMA) {
            caja.getChildren().add(etiqueta("Salida cerrada por el sistema", "danger"));
        }

        if (puedeMover(c)) {
            HBox acciones = new HBox(6);
            acciones.setAlignment(Pos.CENTER_RIGHT);
            if (c == Columna.POR_APROBAR) {
                Button rechazar = new Button("Rechazar");
                rechazar.getStyleClass().addAll("small", "flat", "kanban-rechazar");
                rechazar.setOnAction(e -> rechazar(v));
                acciones.getChildren().add(rechazar);
            }
            Button avanzar = new Button(textoAvance(c), new FontIcon(Feather.ARROW_RIGHT));
            avanzar.getStyleClass().addAll("small", "kanban-avanzar");
            avanzar.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            avanzar.setOnAction(e -> avanzar(v, c.siguiente()));
            acciones.getChildren().add(avanzar);
            caja.getChildren().add(acciones);

            caja.setOnDragDetected(e -> {
                origenArrastre = c;
                Dragboard db = caja.startDragAndDrop(TransferMode.MOVE);
                db.setDragView(caja.snapshot(null, null));
                ClipboardContent cc = new ClipboardContent();
                cc.putString(String.valueOf(v.id()));
                db.setContent(cc);
                caja.pseudoClassStateChanged(ARRASTRANDO, true);
                columnas.get(c.siguiente()).getStyleClass().add("kanban-sugerida");
                e.consume();
            });
            caja.setOnDragDone(e -> {
                origenArrastre = null;
                caja.pseudoClassStateChanged(ARRASTRANDO, false);
                columnas.values().forEach(col -> col.getStyleClass().remove("kanban-sugerida"));
            });
            caja.getStyleClass().add("arrastrable");
        }
        caja.setAccessibleText(v.personaNombre() + ", " + empresa.getText() + ", " + c.titulo + ", " + hora.getText());
        return caja;
    }

    private static Label etiqueta(String texto, String variante) {
        Label l = new Label(texto);
        l.getStyleClass().addAll("badge", variante);
        return l;
    }

    private static String textoAvance(Columna c) {
        return switch (c) {
            case POR_APROBAR -> "Aprobar";
            case ESPERADOS -> "Registrar ingreso";
            case DENTRO -> "Registrar salida";
            case SALIERON -> "";
        };
    }

    private static String hora(Visita v, Columna c) {
        LocalDateTime t = switch (c) {
            case POR_APROBAR -> v.creadoEn();
            case ESPERADOS -> v.fechaProgramada() != null ? v.fechaProgramada() : v.creadoEn();
            case DENTRO -> v.fechaEntrada();
            case SALIERON -> v.fechaSalida();
        };
        if (t == null) {
            return "";
        }
        if (c == Columna.POR_APROBAR) {
            long min = java.time.Duration.between(t, LocalDateTime.now()).toMinutes();
            return min < 1 ? "ahora" : min < 60 ? "hace " + min + " min" : "hace " + (min / 60) + " h";
        }
        return t.toLocalDate().equals(LocalDate.now()) ? t.format(Fx.HORA)
                : t.format(java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm", java.util.Locale.forLanguageTag("es")));
    }

    // ------------------------------------------------------------------ acciones

    private void avanzar(Visita v, Columna destino) {
        String quien = v.personaNombre();
        switch (destino) {
            case ESPERADOS -> ejecutar(() -> ctx.accesoService().resolverSolicitud(v.id(), true, null),
                    "Ingreso aprobado", quien + " ya puede entrar: portería lo verá como esperado.");
            case DENTRO -> ejecutar(() -> ctx.accesoService().confirmarIngreso(v.id()),
                    "Ingreso registrado", quien + " entró a " + Objects.requireNonNullElse(v.empresaDestinoNombre(), "el complejo") + ".");
            case SALIERON -> ejecutar(() -> ctx.accesoService().registrarSalida(v.id()),
                    "Salida registrada", quien + " salió del complejo.");
            default -> { }
        }
    }

    private void rechazar(Visita v) {
        Dialogos.pedirTexto("Rechazar ingreso", "Portería verá el rechazo de " + v.personaNombre() + " al instante.",
                        "Motivo (opcional)", false, "Rechazar ingreso", true)
                .ifPresent(motivo -> ejecutar(() -> ctx.accesoService().resolverSolicitud(v.id(), false,
                                motivo.isBlank() ? null : motivo),
                        "Ingreso rechazado", v.personaNombre() + " no podrá entrar."));
    }

    private void ejecutar(java.util.function.Supplier<Visita> accion, String titulo, String texto) {
        Fx.async(accion::get, r -> {
            Avisos.exito(titulo, texto);
            cargar();
            alCambiar.run();
        }, err -> {
            Fx.error(err);
            cargar();
        });
    }

    @Override
    public void dispose() {
        sub.close();
    }
}
