package com.acme.sica.repository.jdbc;

import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.repository.AuditoriaRepository;

import java.time.LocalDateTime;
import java.util.List;

public class JdbcAuditoriaRepository extends AbstractJdbcRepository implements AuditoriaRepository {

    private static final String SELECT = """
            SELECT b.id, b.usuario_id, u.nombre AS usuario_nombre, b.fecha_hora, b.accion_realizada,
                   b.tabla_afectada, b.registro_id_afectado, b.detalles
            FROM bitacora_auditoria b
            LEFT JOIN usuarios u ON u.id = b.usuario_id
            """;

    private static final RowMapper<RegistroAuditoria> MAPPER = rs -> new RegistroAuditoria(
            rs.getLong("id"),
            intOrNull(rs, "usuario_id"),
            rs.getString("usuario_nombre"),
            dateTime(rs, "fecha_hora"),
            rs.getString("accion_realizada"),
            rs.getString("tabla_afectada"),
            intOrNull(rs, "registro_id_afectado"),
            rs.getString("detalles"));

    public JdbcAuditoriaRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public long insert(RegistroAuditoria r) {
        return insert("""
                        INSERT INTO bitacora_auditoria (usuario_id, accion_realizada, tabla_afectada, registro_id_afectado, detalles)
                        VALUES (?, ?, ?, ?, ?)""",
                r.usuarioId(), r.accion(), r.tabla(), r.registroId(), r.detalles());
    }

    @Override
    public List<RegistroAuditoria> findAfter(long lastId, int limit) {
        return query(SELECT + " WHERE b.id > ? ORDER BY b.id LIMIT ?", MAPPER, lastId, limit);
    }

    @Override
    public List<RegistroAuditoria> findBetween(LocalDateTime desde, LocalDateTime hasta, int limit) {
        return query(SELECT + " WHERE b.fecha_hora BETWEEN ? AND ? ORDER BY b.id DESC LIMIT ?", MAPPER, desde, hasta, limit);
    }

    @Override
    public java.util.Optional<RegistroAuditoria> ultimaDe(String... acciones) {
        if (acciones.length == 0) {
            return java.util.Optional.empty();
        }
        String marcas = String.join(", ", java.util.Collections.nCopies(acciones.length, "?"));
        return query(SELECT + " WHERE b.accion_realizada IN (" + marcas + ") ORDER BY b.id DESC LIMIT 1", MAPPER,
                (Object[]) acciones).stream().findFirst();
    }

    @Override
    public long maxId() {
        return queryOne("SELECT COALESCE(MAX(id), 0) FROM bitacora_auditoria", rs -> rs.getLong(1)).orElse(0L);
    }
}
