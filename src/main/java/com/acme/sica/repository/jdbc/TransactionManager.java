package com.acme.sica.repository.jdbc;

import com.acme.sica.exception.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Gestiona transacciones ACID con JDBC usando una conexión ligada al hilo actual.
 * Los repositorios que se ejecutan dentro de {@link #inTransaction(Supplier)} comparten la misma conexión,
 * por lo que todas sus operaciones se confirman o se revierten juntas.
 */
public class TransactionManager {

    private final DataSource dataSource;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();

    public TransactionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T inTransaction(Supplier<T> work) {
        if (current.get() != null) {          // transacción anidada: se une a la existente
            return work.get();
        }
        try (Connection con = dataSource.getConnection()) {
            con.setAutoCommit(false);
            current.set(con);
            try {
                T result = work.get();
                con.commit();
                return result;
            } catch (RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                current.remove();
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error gestionando la transacción", e);
        }
    }

    public void inTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    /** Conexión de la transacción en curso, o {@code null} si no hay ninguna. */
    Connection currentConnection() {
        return current.get();
    }

    DataSource dataSource() {
        return dataSource;
    }
}
