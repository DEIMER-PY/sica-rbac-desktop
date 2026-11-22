package com.acme.sica.view;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Cronograma de visitas (tipo Gantt): un bloque por día y una fila por visita; la barra va de la entrada a la
 * salida y lleva el color del edificio. Quien sigue dentro tiene la barra abierta hasta ahora; las visitas que no
 * llegaron a entrar (pendientes, rechazadas, expiradas) se marcan con un punto en su hora de solicitud.
 */
public class Cronograma extends VBox {

    private static final PseudoClass ELEGIDA = PseudoClass.getPseudoClass("elegida");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-CO"));
    private static final double ANCHO_NOMBRE = 190;
    private static final double ANCHO_HORAS = 150;

    private final ObjectProperty<Visita> seleccion = new SimpleObjectProperty<>();
    private final Map<Integer, Node> barras = new HashMap<>();
    private Map<Integer, Integer> indiceEmpresa = Map.of();

    public Cronograma() {
        super(18);
        getStyleClass().add("cronograma");
        seleccion.addListener((o, a, b) -> {
            if (a != null && barras.containsKey(a.id())) {
                barras.get(a.id()).pseudoClassStateChanged(ELEGIDA, false);
            }
            if (b != null && barras.containsKey(b.id())) {
                barras.get(b.id()).pseudoClassStateChanged(ELEGIDA, true);
            }
        });
    }

    /** Visita elegida en el cronograma (se sincroniza con la tabla). */
    public ObjectProperty<Visita> seleccionProperty() {
        return seleccion;
    }

    /** Pinta las visitas; el color de cada empresa sale de su posición por id, igual que en el tablero de Inicio. */
    public void mostrar(List<Visita> visitas, Node vacio) {
        barras.clear();
        List<Integer> ids = visitas.stream().map(Visita::empresaDestinoId).filter(Objects::nonNull).distinct().sorted().toList();
        indiceEmpresa = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            indiceEmpresa.put(ids.get(i), i);
        }
        if (visitas.isEmpty()) {
            getChildren().setAll(vacio);
            return;
        }
        int[] rango = rangoHoras(visitas);
        Map<LocalDate, List<Visita>> porDia = visitas.stream().collect(Collectors.groupingBy(
                (Visita v) -> referencia(v).toLocalDate(),
                () -> new TreeMap<LocalDate, List<Visita>>(Comparator.reverseOrder()), Collectors.toList()));
        getChildren().setAll(porDia.entrySet().stream().map(e -> dia(e.getKey(), e.getValue(), rango)).toList());
        getChildren().add(0, leyenda(visitas));
        if (seleccion.get() != null && barras.containsKey(seleccion.get().id())) {
            barras.get(seleccion.get().id()).pseudoClassStateChanged(ELEGIDA, true);
        }
    }

    /** Horas visibles: de la más temprana a la más tardia del conjunto, como mínimo de 7:00 a 19:00. */
    static int[] rangoHoras(List<Visita> visitas) {
        int min = 7;
        int max = 19;
        for (Visita v : visitas) {
            LocalDateTime a = referencia(v);
            LocalDateTime b = fin(v);
            min = Math.min(min, a.getHour());
            if (b != null) {
                max = Math.max(max, b.toLocalDate().isAfter(a.toLocalDate()) ? 24 : b.getHour() + 1);
            }
            max = Math.max(max, a.getHour() + 1);
        }
        return new int[]{min, Math.min(24, max)};
    }

    private static LocalDateTime referencia(Visita v) {
        if (v.fechaEntrada() != null) {
            return v.fechaEntrada();
        }
        if (v.fechaProgramada() != null) {
            return v.fechaProgramada();
        }
        return Objects.requireNonNullElse(v.creadoEn(), LocalDateTime.now());
    }

    private static LocalDateTime fin(Visita v) {
        if (v.fechaEntrada() == null) {
            return null;
        }
        if (v.fechaSalida() != null) {
            return v.fechaSalida();
        }
        return v.estado() == EstadoVisita.DENTRO ? LocalDateTime.now() : null;
    }

    private Node dia(LocalDate fecha, List<Visita> visitas, int[] rango) {
        String nombre = fecha.equals(LocalDate.now()) ? "Hoy" : fecha.equals(LocalDate.now().minusDays(1)) ? "Ayer"
                : capital(fecha.format(DIA));
        Label titulo = new Label(nombre);
        titulo.getStyleClass().add("crono-dia");
        long dentro = visitas.stream().filter(v -> v.estado() == EstadoVisita.DENTRO).count();
        Label cuenta = new Label(visitas.size() + (visitas.size() == 1 ? " visita" : " visitas")
                + (dentro == 0 ? "" : ", " + dentro + " dentro ahora"));
        cuenta.getStyleClass().add("crono-cuenta");
        HBox cabeza = new HBox(10, titulo, cuenta);
        cabeza.setAlignment(Pos.BASELINE_LEFT);

        VBox filas = new VBox(4);
        filas.getChildren().add(regla(rango));
        visitas.stream().sorted(Comparator.comparing(Cronograma::referencia)).forEach(v -> filas.getChildren().add(fila(v, rango)));
        VBox bloque = new VBox(8, cabeza, filas);
        bloque.getStyleClass().add("crono-bloque");
        return bloque;
    }

    /** Leyenda: color de cada empresa presente en el rango. */
    private Node leyenda(List<Visita> visitas) {
        javafx.scene.layout.FlowPane f = new javafx.scene.layout.FlowPane(14, 6);
        f.getStyleClass().add("crono-leyenda");
        visitas.stream().filter(v -> v.empresaDestinoId() != null)
                .collect(Collectors.toMap(Visita::empresaDestinoId, Visita::empresaDestinoNombre, (x, y) -> x, TreeMap::new))
                .forEach((id, nombre) -> {
                    Region m = new Region();
                    m.getStyleClass().add("crono-muestra");
                    m.setStyle("-fx-background-color: " + Paleta.edificio(indiceEmpresa.get(id)) + ";");
                    Label l = new Label(nombre, m);
                    l.getStyleClass().add("crono-empresa");
                    f.getChildren().add(l);
                });
        return f;
    }

    /** Regla de horas: una marca cada hora, con texto cada dos. */
    private Node regla(int[] rango) {
        Pane horas = new Pista(rango, null, null);
        for (int h = rango[0]; h <= rango[1]; h++) {
            Label l = new Label((h - rango[0]) % 2 == 0 ? String.format("%02d:00", h % 24) : "");
            l.getStyleClass().add("crono-hora");
            l.setUserData((double) h);
            horas.getChildren().add(l);
        }
        Region hueco = new Region();
        hueco.setMinWidth(ANCHO_NOMBRE);
        hueco.setPrefWidth(ANCHO_NOMBRE);
        Region hueco2 = new Region();
        hueco2.setMinWidth(ANCHO_HORAS);
        HBox.setHgrow(horas, Priority.ALWAYS);
        HBox r = new HBox(hueco, horas, hueco2);
        r.getStyleClass().add("crono-regla");
        return r;
    }

    private Node fila(Visita v, int[] rango) {
        Label nombre = new Label(v.personaNombre());
        nombre.getStyleClass().add("crono-nombre");
        Label empresa = new Label(Objects.requireNonNullElse(v.empresaDestinoNombre(), "Sin empresa"));
        empresa.getStyleClass().add("crono-empresa");
        VBox textos = new VBox(0, nombre, empresa);
        textos.setMinWidth(0);
        HBox quien = new HBox(8, Ui.avatar(v.personaFoto(), v.personaNombre(), 26), textos);
        quien.setAlignment(Pos.CENTER_LEFT);
        quien.setMinWidth(ANCHO_NOMBRE);
        quien.setPrefWidth(ANCHO_NOMBRE);
        quien.setMaxWidth(ANCHO_NOMBRE);

        LocalDateTime a = referencia(v);
        LocalDateTime b = fin(v);
        Integer idx = indiceEmpresa.get(v.empresaDestinoId());
        String color = idx == null ? "-color-fg-subtle" : Paleta.edificio(idx);
        Region barra = new Region();
        barra.getStyleClass().add(b == null ? "crono-punto" : "crono-barra");
        if (v.estado() == EstadoVisita.DENTRO) {
            barra.getStyleClass().add("abierta");
        }
        if (v.estado() == EstadoVisita.CERRADA_SISTEMA) {
            barra.getStyleClass().add("cerrada-sistema");
        }
        barra.setStyle("-fx-background-color: " + color + ";");
        Pista pista = new Pista(rango, a, b);
        pista.getStyleClass().add("crono-pista");
        pista.getChildren().add(barra);
        HBox.setHgrow(pista, Priority.ALWAYS);

        Label horas = new Label(rotulo(v, a, b));
        horas.getStyleClass().add("crono-horas");
        horas.setMinWidth(ANCHO_HORAS);
        horas.setPrefWidth(ANCHO_HORAS);
        HBox fila = new HBox(quien, pista, horas);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().add("crono-fila");
        fila.setFocusTraversable(true);
        String texto = describir(v, a, b);
        fila.setAccessibleText(texto);
        Tooltip t = new Tooltip(texto);
        t.setShowDelay(Duration.millis(150));
        Tooltip.install(fila, t);
        fila.setOnMouseClicked(e -> seleccion.set(v));
        fila.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                seleccion.set(v);
            }
        });
        barras.put(v.id(), fila);
        return fila;
    }

    private static String describir(Visita v, LocalDateTime a, LocalDateTime b) {
        String base = v.personaNombre() + " · " + Objects.requireNonNullElse(v.empresaDestinoNombre(), "sin empresa") + "\n";
        if (v.fechaEntrada() == null) {
            return base + v.estado() + " · solicitada a las " + a.format(Fx.HORA);
        }
        String dur = duracion(java.time.Duration.between(a, b == null ? a : b));
        return base + "Entró " + a.format(Fx.HORA)
                + (v.estado() == EstadoVisita.DENTRO ? " · sigue dentro (" + dur + ")"
                : b == null ? "" : " · salió " + b.format(Fx.HORA) + " (" + dur + ")")
                + (v.estado() == EstadoVisita.CERRADA_SISTEMA ? "\nSalida cerrada por el sistema" : "");
    }

    /** «07:04 → 15:30», «dentro desde 09:12» o el estado si no llegó a entrar. */
    private static String rotulo(Visita v, LocalDateTime a, LocalDateTime b) {
        if (v.fechaEntrada() == null) {
            return switch (v.estado()) {
                case PENDIENTE, PENDIENTE_OLVIDO -> "Por aprobar";
                case APROBADO -> "Esperado " + a.format(Fx.HORA);
                case RECHAZADO -> "Rechazado";
                case EXPIRADO -> "No llegó";
                default -> v.estado().toString();
            };
        }
        if (v.estado() == EstadoVisita.DENTRO) {
            return "dentro desde " + a.format(Fx.HORA);
        }
        if (b == null) {
            return a.format(Fx.HORA);
        }
        long dias = java.time.temporal.ChronoUnit.DAYS.between(a.toLocalDate(), b.toLocalDate());
        return a.format(Fx.HORA) + " → " + b.format(Fx.HORA) + (dias > 0 ? " +" + dias + " d" : "");
    }

    static String duracion(java.time.Duration d) {
        long min = Math.max(0, d.toMinutes());
        return min < 60 ? min + " min" : (min / 60) + " h" + (min % 60 == 0 ? "" : " " + (min % 60) + " min");
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Franja horaria que coloca a sus hijos según la hora: barras de entrada a salida y etiquetas de la regla. */
    private static final class Pista extends Pane {
        private final int[] rango;
        private final LocalDateTime desde;
        private final LocalDateTime hasta;

        Pista(int[] rango, LocalDateTime desde, LocalDateTime hasta) {
            this.rango = rango;
            this.desde = desde;
            this.hasta = hasta;
            setMinWidth(0);
            setPrefHeight(desde == null ? 18 : 34);
        }

        private double x(double hora) {
            double w = getWidth() - 12;
            return 6 + w * (hora - rango[0]) / Math.max(1, rango[1] - rango[0]);
        }

        private static double hora(LocalDateTime t, LocalDate dia) {
            double h = t.getHour() + t.getMinute() / 60.0;
            return t.toLocalDate().isAfter(dia) ? 24 : h;
        }

        @Override
        protected void layoutChildren() {
            for (Node n : getChildren()) {
                if (n instanceof Label l && l.getUserData() instanceof Double h) {
                    double w = l.prefWidth(-1);
                    l.resizeRelocate(Math.max(0, Math.min(getWidth() - w, x(h) - w / 2)), 0, w, l.prefHeight(-1));
                } else if (desde != null) {
                    double a = x(hora(desde, desde.toLocalDate()));
                    if (hasta == null) {
                        n.resizeRelocate(a - 6, getHeight() / 2 - 6, 12, 12);
                    } else {
                        double b = x(hora(hasta, desde.toLocalDate()));
                        n.resizeRelocate(a, getHeight() / 2 - 7, Math.max(8, b - a), 14);
                    }
                }
            }
        }
    }
}
