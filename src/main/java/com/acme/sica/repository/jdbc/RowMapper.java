package com.acme.sica.repository.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;

/** Interfaz funcional para mapear una fila de {@link ResultSet} a un objeto (se implementa con lambdas). */
@FunctionalInterface
public interface RowMapper<T> {
    T map(ResultSet rs) throws SQLException;
}
