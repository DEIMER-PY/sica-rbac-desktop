package com.acme.sica.repository.jdbc;

import com.acme.sica.model.Incidente;
import com.acme.sica.repository.IncidenteRepository;

import java.util.List;

public class JdbcIncidenteRepository extends AbstractJdbcRepository implements IncidenteRepository {

    public JdbcIncidenteRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public Incidente insert(Incidente i) {
        long id = insert("INSERT INTO incidentes (visita_id, reportado_por_id, fecha, descripcion) VALUES (?, ?, ?, ?)",
                i.visitaId(), i.reportadoPorId(), i.fecha(), i.descripcion());
        return i.conId((int) id);
    }

    @Override
    public List<Incidente> findAll() {
        return query("""
                SELECT i.id, i.visita_id, p.nombre AS persona_nombre, i.reportado_por_id, u.nombre AS reportado_por,
                       i.fecha, i.descripcion
                FROM incidentes i
                LEFT JOIN visitas v ON v.id = i.visita_id
                LEFT JOIN personas p ON p.id = v.persona_id
                LEFT JOIN usuarios u ON u.id = i.reportado_por_id
                ORDER BY i.fecha DESC""",
                rs -> new Incidente(rs.getInt("id"), intOrNull(rs, "visita_id"), rs.getString("persona_nombre"),
                        intOrNull(rs, "reportado_por_id"), rs.getString("reportado_por"),
                        dateTime(rs, "fecha"), rs.getString("descripcion")));
    }
}
