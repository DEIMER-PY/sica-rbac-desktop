package com.acme.sica.view;

import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.exception.DataAccessException;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TableColumn;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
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
        if (t instanceof BusinessException || t instanceof AccessDeniedException) {
            return t.getMessage();
        }
        if (t instanceof DataAccessException) {
            return "No fue posible comunicarse con la base de datos. Verifique la conexión e intente de nuevo.";
        }
        return "Ocurrió un error inesperado: " + t.getMessage();
    }

    public static void error(Throwable t) {
        if (!(t instanceof BusinessException) && !(t instanceof AccessDeniedException)) {
            log.error("Error en la interfaz", t);
        }
        ui(() -> {
            Alert a = new Alert(Alert.AlertType.ERROR, mensaje(t), ButtonType.OK);
            a.setHeaderText(t instanceof AccessDeniedException ? "Permiso insuficiente" : "No se pudo completar la operación");
            a.setTitle("SICA");
            a.showAndWait();
        });
    }

    public static boolean confirmar(String titulo, String mensaje) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, mensaje, ButtonType.YES, ButtonType.NO);
        a.setTitle("SICA");
        a.setHeaderText(titulo);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ButtonType.YES;
    }

    public static void info(String titulo, String mensaje) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, mensaje, ButtonType.OK);
        a.setTitle("SICA");
        a.setHeaderText(titulo);
        a.showAndWait();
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
