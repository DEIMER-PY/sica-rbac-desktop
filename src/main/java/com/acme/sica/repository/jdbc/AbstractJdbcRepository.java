package com.acme.sica.repository.jdbc;

import com.acme.sica.exception.DataAccessException;
import com.acme.sica.model.DbValue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Patrón Template Method: define el esqueleto fijo de toda operación JDBC
 * (obtener conexión → preparar → enlazar parámetros → ejecutar → mapear → liberar recursos)
 * y deja a las subclases solo el SQL y el {@link RowMapper} (normalmente una lambda).
 */
public abstract class AbstractJdbcRepository {

    protected final TransactionManager tx;

    protected AbstractJdbcRepository(TransactionManager tx) {
        this.tx = tx;
    }

    @FunctionalInterface
    private interface ConnectionCallback<T> {
        T doWith(Connection con) throws SQLException;
    }

    private <T> T execute(ConnectionCallback<T> callback) {
        Connection txCon = tx.currentConnection();
        try {
            if (txCon != null) {
                return callback.doWith(txCon);      // dentro de una transacción: no se cierra la conexión
            }
            try (Connection con = tx.dataSource().getConnection()) {
                return callback.doWith(con);
            }
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            throw new com.acme.sica.exception.ConstraintViolationException("Restricción de integridad: " + e.getMessage(), e);
        } catch (SQLException e) {
            throw new DataAccessException("Error de base de datos: " + e.getMessage(), e);
        }
    }

    protected <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        return execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    List<T> out = new ArrayList<>();
                    while (rs.next()) {
                        out.add(mapper.map(rs));
                    }
                    return out;
                }
            }
        });
    }

    protected <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        return query(sql, mapper, params).stream().findFirst();
    }

    protected int update(String sql, Object... params) {
        return execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                bind(ps, params);
                return ps.executeUpdate();
            }
        });
    }

    /** Ejecuta un INSERT y devuelve la llave autogenerada. */
    protected long insert(String sql, Object... params) {
        return execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, params);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getLong(1);
                    }
                    throw new SQLException("No se generó llave primaria");
                }
            }
        });
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof LocalDateTime ldt) {
                ps.setTimestamp(i + 1, Timestamp.valueOf(ldt));
            } else if (p instanceof DbValue dv) {
                ps.setObject(i + 1, dv.dbValue());
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    // ---------- utilidades de mapeo ----------

    protected static LocalDateTime dateTime(ResultSet rs, String col) throws SQLException {
        Timestamp ts = rs.getTimestamp(col);
        return ts == null ? null : ts.toLocalDateTime();
    }

    protected static Integer intOrNull(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
