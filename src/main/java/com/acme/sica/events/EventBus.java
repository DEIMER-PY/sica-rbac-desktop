package com.acme.sica.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Patrón Observer (publicador/suscriptor) + Singleton.
 * Las vistas se suscriben con lambdas a los eventos que les interesan; el publicador no las conoce.
 * Es thread-safe: los eventos llegan desde el hilo del sondeo en segundo plano.
 */
public final class EventBus {

    private static final Logger log = LoggerFactory.getLogger(EventBus.class);
    private static final EventBus INSTANCE = new EventBus();

    private final List<Subscriber> subscribers = new CopyOnWriteArrayList<>();

    private record Subscriber(Predicate<DomainEvent> filter, Consumer<DomainEvent> handler) {
    }

    /** Suscripción cancelable (se cierra al salir de una vista para evitar fugas de memoria). */
    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    private EventBus() {
    }

    public static EventBus get() {
        return INSTANCE;
    }

    public Subscription subscribe(Predicate<DomainEvent> filter, Consumer<DomainEvent> handler) {
        Subscriber s = new Subscriber(filter, handler);
        subscribers.add(s);
        return () -> subscribers.remove(s);
    }

    public Subscription subscribe(Consumer<DomainEvent> handler, String... acciones) {
        return subscribe(e -> e.is(acciones), handler);
    }

    public void publish(DomainEvent event) {
        subscribers.stream()
                .filter(s -> s.filter().test(event))
                .forEach(s -> {
                    try {
                        s.handler().accept(event);
                    } catch (RuntimeException ex) {
                        log.warn("Suscriptor falló procesando {}", event.accion(), ex);
                    }
                });
    }

    public int subscriberCount() {
        return subscribers.size();
    }
}
