package com.acme.sica.repository;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VisitaRepository {
    Visita insert(Visita visita);

    Optional<Visita> findById(int id);

    Optional<Visita> findByCodigoPase(String codigo);

    /** Visita en estado 'Dentro' de la persona (debería existir como máximo una). */
    Optional<Visita> findAbiertaByPersona(int personaId);

    /** Visita 'Aprobado' de la persona programada para la fecha dada (o sin fecha programada). */
    Optional<Visita> findAprobadaParaFecha(int personaId, LocalDate fecha);

    Optional<Visita> findPendienteByPersona(int personaId);

    /** Pendientes de aprobación; {@code empresaId} null = todas las empresas. */
    List<Visita> findPendientes(Integer empresaId);

    List<Visita> findByEstado(EstadoVisita estado);

    List<Visita> findBetween(LocalDateTime desde, LocalDateTime hasta);

    List<Visita> findProgramadas(Integer empresaId, LocalDate desde);

    void cambiarEstado(int visitaId, EstadoVisita estado, Integer aprobadaPor);

    void registrarEntrada(int visitaId, LocalDateTime fecha);

    void registrarSalida(int visitaId, LocalDateTime fecha, EstadoVisita estadoFinal);
}
