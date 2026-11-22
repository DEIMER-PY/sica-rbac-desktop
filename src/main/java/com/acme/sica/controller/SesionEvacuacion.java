package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.view.Fx;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Estado de la evacuación en este puesto: si hay una en curso (real o simulacro), desde cuándo y a quién
 * ya se confirmó a salvo en el pase de lista. Sobrevive a la navegación entre módulos; se sincroniza con
 * los demás puestos a través de la bitácora (eventos EVACUACION_INICIADA / EVACUACION_FINALIZADA).
 */
final class SesionEvacuacion {

    private static final SesionEvacuacion INSTANCIA = new SesionEvacuacion();

    final BooleanProperty activa = new SimpleBooleanProperty();
    final BooleanProperty simulacro = new SimpleBooleanProperty();
    final ObjectProperty<LocalDateTime> inicio = new SimpleObjectProperty<>();
    final StringProperty iniciadaPor = new SimpleStringProperty();
    /** Ids de las visitas confirmadas a salvo en el punto de encuentro. */
    final ObservableSet<Integer> aSalvo = FXCollections.observableSet();

    private EventBus.Subscription sub;

    private SesionEvacuacion() {
    }

    static SesionEvacuacion get() {
        return INSTANCIA;
    }

    /** Al iniciar sesión: consulta si hay una evacuación en curso y escucha las alarmas de otros puestos. */
    void conectar(AppContext ctx) {
        if (sub == null) {
            sub = EventBus.get().subscribe(e -> e.is(AuditActions.EVACUACION_INICIADA, AuditActions.EVACUACION_FINALIZADA),
                    e -> Fx.ui(() -> recibir(e)));
        }
        Fx.async(() -> ctx.reporteService().evacuacionEnCurso(),
                en -> en.ifPresentOrElse(ev -> iniciar(ev.inicio(), ev.simulacro(), ev.iniciadaPor()), this::terminar),
                err -> { });
    }

    void desconectar() {
        if (sub != null) {
            sub.close();
            sub = null;
        }
        terminar();
    }

    private void recibir(DomainEvent e) {
        if (e.is(AuditActions.EVACUACION_INICIADA)) {
            iniciar(e.fecha(), e.detalle("simulacro").map(Boolean::parseBoolean).orElse(false), null);
        } else {
            terminar();
        }
    }

    void iniciar(LocalDateTime cuando, boolean esSimulacro, String quien) {
        if (!activa.get()) {
            aSalvo.clear();   // un pase de lista nuevo empieza vacío
        }
        inicio.set(cuando == null ? LocalDateTime.now() : cuando);
        simulacro.set(esSimulacro);
        if (quien != null) {
            iniciadaPor.set(quien);
        }
        activa.set(true);
    }

    void terminar() {
        activa.set(false);
        aSalvo.clear();
        inicio.set(null);
        iniciadaPor.set(null);
    }

    long segundos() {
        LocalDateTime t = inicio.get();
        return t == null ? 0 : Math.max(0, Duration.between(t, LocalDateTime.now()).getSeconds());
    }

    static String reloj(long segundos) {
        long h = segundos / 3600;
        long m = (segundos % 3600) / 60;
        long s = segundos % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }
}
