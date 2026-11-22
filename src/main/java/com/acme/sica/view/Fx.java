package com.acme.sica.view;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.TableColumn;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Utilidades de la capa de vista: tareas en segundo plano, manejo uniforme de errores y columnas con lambdas. */
public final class Fx {

    private static final Logger log = LoggerFactory.getLogger(Fx.class);
    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Selectores de fecha tolerantes: si se escribe algo que no es una fecha, el campo vuelve al valor anterior
     * y se explica el formato, en lugar de lanzar una excepción. Acepta 20/11/2026, 20-11-2026 y 20.11.2026.
     */
    public static void fechasSeguras(javafx.scene.Node raiz) {
        raiz.lookupAll(".date-picker").forEach(n -> {
            if (n instanceof javafx.scene.control.DatePicker dp && !(dp.getConverter() instanceof ConversorFecha)) {
                dp.setConverter(new ConversorFecha(dp));
                dp.setPromptText(dp.getPromptText() == null ? "dd/mm/aaaa" : dp.getPromptText());
            }
        });
    }

    private static final class ConversorFecha extends javafx.util.StringConverter<java.time.LocalDate> {
        private final javafx.scene.control.DatePicker dp;

        ConversorFecha(javafx.scene.control.DatePicker dp) {
            this.dp = dp;
        }

        @Override
        public String toString(java.time.LocalDate d) {
            return d == null ? "" : d.format(FECHA);
        }

        @Override
        public java.time.LocalDate fromString(String texto) {
            if (texto == null || texto.isBlank()) {
                return null;
            }
            try {
                return java.time.LocalDate.parse(texto.trim().replace('-', '/').replace('.', '/'),
                        DateTimeFormatter.ofPattern("d/M/uuuu"));
            } catch (java.time.format.DateTimeParseException e) {
                Avisos.advertencia("Fecha no válida", "«" + texto.trim() + "» no es una fecha. Escríbala como día/mes/año, "
                        + "por ejemplo " + java.time.LocalDate.now().format(FECHA) + ", o elíjala en el calendario.");
                java.time.LocalDate anterior = dp.getValue();
                Platform.runLater(() -> dp.getEditor().setText(toString(anterior)));
                return anterior;
            }
        }
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "sica-ui-worker");
        t.setDaemon(true);
        return t;
    });

    private Fx() {
    }

    /**
     * Ejecuta {@code work} fuera del hilo de JavaFX (la interfaz nunca se congela esperando a MySQL)
     * y entrega el resultado en el hilo de JavaFX.
     */
    public static <T> void async(Supplier<T> work, Consumer<T> onSuccess) {
        async(work, onSuccess, Fx::error);
    }

    public static <T> void async(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> onError.accept(task.getException()));
        POOL.submit(task);
    }

    public static void asyncRun(Runnable work, Runnable onSuccess) {
        async(() -> {
            work.run();
            return Boolean.TRUE;
        }, ok -> onSuccess.run());
    }

    public static void ui(Runnable r) {
        if (Platform.isFxApplicationThread()) {
            r.run();
        } else {
            Platform.runLater(r);
        }
    }

    /** Traduce excepciones a mensajes comprensibles para el usuario. */
    public static String mensaje(Throwable t) {
        ErrorUsuario e = ErrorUsuario.de(t);
        return e.mensaje() + (e.sugerencia() == null ? "" : " " + e.sugerencia());
    }

    /**
     * Muestra un error entendible: qué pasó, qué hacer y el detalle técnico plegado.
     * Los errores inesperados se registran en el log con el mismo código que ve la persona.
     */
    public static void error(Throwable t) {
        ErrorUsuario e = ErrorUsuario.de(t);
        if (e.grave()) {
            log.error("Error en la interfaz{}", e.referencia() == null ? "" : " [" + e.referencia() + "]", t);
        }
        ui(() -> Dialogos.error(e));
    }

    public static boolean confirmar(String titulo, String mensaje) {
        return Dialogos.confirmar(titulo, mensaje, "Sí, continuar", false);
    }

    /** Confirmación para acciones irreversibles: el botón principal dice qué se hará y va en rojo. */
    public static boolean confirmarPeligro(String titulo, String mensaje, String textoAccion) {
        return Dialogos.confirmar(titulo, mensaje, textoAccion, true);
    }

    public static void info(String titulo, String mensaje) {
        Dialogos.info(titulo, mensaje);
    }

    /** Configura una columna de texto a partir de una función (lambda) sobre la fila. */
    public static <S> TableColumn<S, String> col(TableColumn<S, String> c, Function<S, Object> f) {
        c.setCellValueFactory(cd -> {
            Object v = f.apply(cd.getValue());
            return new SimpleStringProperty(v == null ? "" : v instanceof LocalDateTime t ? t.format(FECHA_HORA) : v.toString());
        });
        return c;
    }

    public static <S, T> TableColumn<S, T> colObj(TableColumn<S, T> c, Function<S, T> f) {
        c.setCellValueFactory(cd -> new SimpleObjectProperty<>(f.apply(cd.getValue())));
        return c;
    }

    public static String fecha(LocalDateTime t) {
        return t == null ? "—" : t.format(FECHA_HORA);
    }

    /** Eje numérico que solo muestra enteros (conteos de visitas). */
    public static void ejeEntero(javafx.scene.chart.NumberAxis eje) {
        eje.setTickUnit(1);
        eje.setMinorTickVisible(false);
        eje.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number n) {
                return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
            }

            @Override
            public Number fromString(String s) {
                return Integer.parseInt(s);
            }
        });
    }
}
