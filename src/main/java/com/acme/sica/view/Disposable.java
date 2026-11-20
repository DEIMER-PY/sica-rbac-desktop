package com.acme.sica.view;

/** Controladores que liberan recursos (suscripciones, timers) al salir de su vista. */
public interface Disposable {
    void dispose();
}
