package com.acme.sica.repository.jdbc;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.VisitaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JdbcVisitaRepository extends AbstractJdbcRepository implements VisitaRepository {

    private static final String SELECT = """
            SELECT v.id, v.persona_id, p.nombre AS persona_nombre, p.documento_identidad, p.url_foto, tp.nombre_tipo AS tipo_persona,
                   v.fecha_entrada, v.fecha_salida, v.estado_visita_id, v.vehiculo_placa,
                   v.visita_aprobada_por, ua.nombre AS aprobada_por_nombre,
                   v.empresa_destino_id, e.nombre AS empresa_nombre,
                   v.fecha_programada, v.motivo, v.codigo_pase, v.creado_por, v.creado_en
            FROM visitas v
            JOIN personas p ON p.id = v.persona_id
            JOIN tipos_persona tp ON tp.id = p.tipo_persona_id
            LEFT JOIN usuarios ua ON ua.id = v.visita_aprobada_por
            LEFT JOIN empresas e ON e.id = v.empresa_destino_id
            """;

    private static final RowMapper<Visita> MAPPER = rs -> Visita.builder()
            .id(rs.getInt("id"))
            .personaId(rs.getInt("persona_id"))
            .personaNombre(rs.getString("persona_nombre"))
            .personaDocumento(rs.getString("documento_identidad"))
            .personaFoto(rs.getString("url_foto"))
            .tipoPersona(TipoPersona.from(rs.getString("tipo_persona")))
            .fechaEntrada(dateTime(rs, "fecha_entrada"))
            .fechaSalida(dateTime(rs, "fecha_salida"))
            .estado(EstadoVisita.fromId(rs.getInt("estado_visita_id")))
            .vehiculoPlaca(rs.getString("vehiculo_placa"))
            .aprobadaPor(intOrNull(rs, "visita_aprobada_por"), rs.getString("aprobada_por_nombre"))
            .empresaDestino(intOrNull(rs, "empresa_destino_id"), rs.getString("empresa_nombre"))
            .fechaProgramada(dateTime(rs, "fecha_programada"))
            .motivo(rs.getString("motivo"))
            .codigoPase(rs.getString("codigo_pase"))
            .creadoPor(intOrNull(rs, "creado_por"))
            .creadoEn(dateTime(rs, "creado_en"))
            .build();

    public JdbcVisitaRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public Visita insert(Visita v) {
        long id = insert("""
                        INSERT INTO visitas (persona_id, fecha_entrada, fecha_salida, estado_visita_id, vehiculo_placa,
                                             visita_aprobada_por, empresa_destino_id, fecha_programada, motivo, codigo_pase, creado_por)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                v.personaId(), v.fechaEntrada(), v.fechaSalida(), v.estado(), v.vehiculoPlaca(), v.aprobadaPorId(),
                v.empresaDestinoId(), v.fechaProgramada(), v.motivo(), v.codigoPase(), v.creadoPor());
        return findById((int) id).orElseThrow();
    }

    @Override
    public Optional<Visita> findById(int id) {
        return queryOne(SELECT + " WHERE v.id = ?", MAPPER, id);
    }

    @Override
    public Optional<Visita> findByCodigoPase(String codigo) {
        return queryOne(SELECT + " WHERE v.codigo_pase = ?", MAPPER, codigo);
    }

    @Override
    public Optional<Visita> findAbiertaByPersona(int personaId) {
        return queryOne(SELECT + " WHERE v.persona_id = ? AND v.estado_visita_id = ? ORDER BY v.id DESC",
                MAPPER, personaId, EstadoVisita.DENTRO);
    }

    @Override
    public Optional<Visita> findAprobadaParaFecha(int personaId, LocalDate fecha) {
        return queryOne(SELECT + """
                         WHERE v.persona_id = ? AND v.estado_visita_id = ?
                           AND (v.fecha_programada IS NULL OR DATE(v.fecha_programada) = ?)
                         ORDER BY v.id DESC""",
                MAPPER, personaId, EstadoVisita.APROBADO, fecha);
    }

    @Override
    public Optional<Visita> findPendienteByPersona(int personaId) {
        return queryOne(SELECT + " WHERE v.persona_id = ? AND v.estado_visita_id IN (?, ?) ORDER BY v.id DESC",
                MAPPER, personaId, EstadoVisita.PENDIENTE, EstadoVisita.PENDIENTE_OLVIDO);
    }

    @Override
    public List<Visita> findPendientes(Integer empresaId) {
        String sql = SELECT + " WHERE v.estado_visita_id IN (?, ?)"
                + (empresaId == null ? "" : " AND v.empresa_destino_id = ?") + " ORDER BY v.creado_en";
        return empresaId == null
                ? query(sql, MAPPER, EstadoVisita.PENDIENTE, EstadoVisita.PENDIENTE_OLVIDO)
                : query(sql, MAPPER, EstadoVisita.PENDIENTE, EstadoVisita.PENDIENTE_OLVIDO, empresaId);
    }

    @Override
    public List<Visita> findByEstado(EstadoVisita estado) {
        return query(SELECT + " WHERE v.estado_visita_id = ? ORDER BY v.fecha_entrada DESC", MAPPER, estado);
    }

    @Override
    public List<Visita> findBetween(LocalDateTime desde, LocalDateTime hasta) {
        return query(SELECT + """
                         WHERE COALESCE(v.fecha_entrada, v.fecha_programada, v.creado_en) BETWEEN ? AND ?
                         ORDER BY COALESCE(v.fecha_entrada, v.fecha_programada, v.creado_en) DESC""",
                MAPPER, desde, hasta);
    }

    @Override
    public List<Visita> findProgramadas(Integer empresaId, LocalDate desde) {
        String sql = SELECT + " WHERE v.estado_visita_id = ? AND (v.fecha_programada IS NULL OR DATE(v.fecha_programada) >= ?)"
                + (empresaId == null ? "" : " AND v.empresa_destino_id = ?") + " ORDER BY v.fecha_programada";
        return empresaId == null
                ? query(sql, MAPPER, EstadoVisita.APROBADO, desde)
                : query(sql, MAPPER, EstadoVisita.APROBADO, desde, empresaId);
    }

    @Override
    public void cambiarEstado(int visitaId, EstadoVisita estado, Integer aprobadaPor) {
        if (aprobadaPor == null) {
            update("UPDATE visitas SET estado_visita_id = ? WHERE id = ?", estado, visitaId);
        } else {
            update("UPDATE visitas SET estado_visita_id = ?, visita_aprobada_por = ? WHERE id = ?", estado, aprobadaPor, visitaId);
        }
    }

    @Override
    public void registrarEntrada(int visitaId, LocalDateTime fecha) {
        update("UPDATE visitas SET estado_visita_id = ?, fecha_entrada = ? WHERE id = ?", EstadoVisita.DENTRO, fecha, visitaId);
    }

    @Override
    public void registrarSalida(int visitaId, LocalDateTime fecha, EstadoVisita estadoFinal) {
        update("UPDATE visitas SET estado_visita_id = ?, fecha_salida = ? WHERE id = ?", estadoFinal, fecha, visitaId);
    }
}
