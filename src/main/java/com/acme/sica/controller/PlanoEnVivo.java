package com.acme.sica.controller;

import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.events.EventBus;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Disposable;
import com.acme.sica.view.Fx;
import com.acme.sica.view.plano.EstadoPlano;
import com.acme.sica.view.plano.PlanoComplejo;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * Mantiene un {@link PlanoComplejo} sincronizado con la base de datos: carga inicial, recarga ante cualquier evento
 * de visitas (local o de otro equipo, vía EventBus) y una recarga de respaldo cada 20 s.
 * Lo comparten Inicio, Modo evacuación y Proyección en vivo.
 */
final class PlanoEnVivo implements Disposable {

    private final AppContext ctx;
    private final PlanoComplejo plano;
    private final EventBus.Subscription sub;
    private final Timeline respaldo;
    private Consumer<EstadoPlano> alCambiar = e -> { };
    private java.util.function.Predicate<Visita> incluir = v -> true;

    /** @param plano plano a mantener al día; {@code null} si solo interesa el estado (p. ej. el tablero por edificio) */
    PlanoEnVivo(AppContext ctx, PlanoComplejo plano) {
        this.ctx = ctx;
        this.plano = plano;
        sub = EventBus.get().subscribe(e -> e.is(AuditActions.VISITAS), e -> Platform.runLater(this::cargar));
        respaldo = new Timeline(new KeyFrame(Duration.seconds(20), e -> cargar()));
        respaldo.setCycleCount(Animation.INDEFINITE);
        respaldo.play();
    }

    /** El plano necesita saber quién está dentro: es información del modo evacuación. */
    static boolean disponible(AppContext ctx) {
        return ctx.session().puede(Permiso.MODO_EVACUACION);
    }

    PlanoEnVivo alCambiar(Consumer<EstadoPlano> accion) {
        alCambiar = accion;
        return this;
    }

    /** Solo muestra en el plano a las personas que cumplen el filtro (p. ej. las aún no confirmadas a salvo). */
    PlanoEnVivo filtrar(java.util.function.Predicate<Visita> filtro) {
        incluir = filtro;
        return this;
    }

    void cargar() {
        boolean verPendientes = ctx.session().puede(Permiso.VER_VISITAS);
        Fx.async(() -> EstadoPlano.de(
                        ctx.empresaService().listar(),
                        ctx.accesoService().personasDentro().stream().filter(incluir).toList(),
                        verPendientes ? ctx.accesoService().pendientes() : List.<Visita>of()),
                nuevo -> {
                    if (plano != null) {
                        plano.actualizar(nuevo);
                    }
                    alCambiar.accept(nuevo);
                },
                err -> { });
    }

    @Override
    public void dispose() {
        sub.close();
        respaldo.stop();
        if (plano != null) {
            plano.detener();
        }
    }
}
