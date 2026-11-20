package com.acme.sica.events;

import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.repository.AuditoriaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Concurrencia / tiempo real entre equipos: un hilo en segundo plano consulta periódicamente los registros
 * nuevos de la bitácora y los publica en el {@link EventBus}. Como todas las instancias de SICA (guardas,
 * funcionarios, monitor, portal móvil) escriben en la misma bitácora, cada una se entera de lo que hacen las demás
 * sin necesitar un servidor adicional.
 */
public class RemoteEventPoller implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RemoteEventPoller.class);

    private final AuditoriaRepository repository;
    private final EventBus bus;
    private final long intervalMs;
    private final AtomicLong lastId = new AtomicLong(-1);
    private ScheduledExecutorService executor;

    public RemoteEventPoller(AuditoriaRepository repository, EventBus bus, long intervalMs) {
        this.repository = repository;
        this.bus = bus;
        this.intervalMs = intervalMs;
    }

    public synchronized void start() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sica-event-poller");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::poll, 0, intervalMs, TimeUnit.MILLISECONDS);
        log.info("Sondeo de eventos iniciado cada {} ms", intervalMs);
    }

    void poll() {
        try {
            if (lastId.get() < 0) {
                lastId.set(repository.maxId());   // solo eventos nuevos desde que arranca la app
                return;
            }
            List<RegistroAuditoria> nuevos = repository.findAfter(lastId.get(), 200);
            nuevos.forEach(r -> {
                bus.publish(new DomainEvent(r.id(), r.accion(), r.usuarioId(), r.tabla(), r.registroId(),
                        r.detalles(), r.fechaHora()));
                lastId.set(r.id());
            });
        } catch (RuntimeException e) {
            // Un fallo transitorio de red/BD no debe matar el hilo programado
            log.warn("No se pudieron consultar eventos: {}", e.getMessage());
        }
    }

    @Override
    public synchronized void close() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
