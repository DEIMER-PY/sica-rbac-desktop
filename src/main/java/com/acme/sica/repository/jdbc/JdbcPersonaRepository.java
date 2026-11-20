package com.acme.sica.repository.jdbc;

import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.repository.PersonaRepository;

import java.util.List;
import java.util.Optional;

public class JdbcPersonaRepository extends AbstractJdbcRepository implements PersonaRepository {

    private static final String SELECT = """
            SELECT p.id, p.nombre, p.documento_identidad, p.empresa_id, e.nombre AS empresa_nombre,
                   tp.nombre_tipo AS tipo_persona, p.estado_acceso_id, p.url_foto
            FROM personas p
            JOIN tipos_persona tp ON tp.id = p.tipo_persona_id
            LEFT JOIN empresas e ON e.id = p.empresa_id
            """;

    static final RowMapper<Persona> MAPPER = rs -> Persona.builder()
            .id(rs.getInt("id"))
            .nombre(rs.getString("nombre"))
            .documento(rs.getString("documento_identidad"))
            .empresa(intOrNull(rs, "empresa_id"), rs.getString("empresa_nombre"))
            .tipo(TipoPersona.from(rs.getString("tipo_persona")))
            .estadoAcceso(EstadoAcceso.fromId(rs.getInt("estado_acceso_id")))
            .urlFoto(rs.getString("url_foto"))
            .build();

    public JdbcPersonaRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Persona> findAll() {
        return query(SELECT + " ORDER BY p.nombre", MAPPER);
    }

    @Override
    public Optional<Persona> findById(int id) {
        return queryOne(SELECT + " WHERE p.id = ?", MAPPER, id);
    }

    @Override
    public Optional<Persona> findByDocumento(String documento) {
        return queryOne(SELECT + " WHERE p.documento_identidad = ?", MAPPER, documento.trim());
    }

    @Override
    public Persona insert(Persona p) {
        long id = insert("""
                        INSERT INTO personas (nombre, documento_identidad, empresa_id, tipo_persona_id, estado_acceso_id, url_foto)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                p.nombre(), p.documento(), p.empresaId(), p.tipo(), p.estadoAcceso(), p.urlFoto());
        return p.toBuilder().id((int) id).build();
    }

    @Override
    public void update(Persona p) {
        update("""
                        UPDATE personas SET nombre = ?, documento_identidad = ?, empresa_id = ?, tipo_persona_id = ?, url_foto = ?
                        WHERE id = ?""",
                p.nombre(), p.documento(), p.empresaId(), p.tipo(), p.urlFoto(), p.id());
    }

    @Override
    public void updateEstadoAcceso(int personaId, EstadoAcceso estado) {
        update("UPDATE personas SET estado_acceso_id = ? WHERE id = ?", estado, personaId);
    }

    @Override
    public void delete(int id) {
        update("DELETE FROM personas WHERE id = ?", id);
    }
}
