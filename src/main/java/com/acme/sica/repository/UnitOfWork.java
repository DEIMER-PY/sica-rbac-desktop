package com.acme.sica.repository;

import java.util.function.Supplier;

/**
 * Puerto de salida (arquitectura hexagonal) para delimitar una transacción ACID.
 * El núcleo de negocio depende de esta abstracción; el adaptador JDBC la implementa (DIP).
 */
public interface UnitOfWork {

    <T> T inTransaction(Supplier<T> work);

    default void inTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }
}
