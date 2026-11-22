package com.acme.sica.repository;

import com.acme.sica.model.RegistroAuditoria;

import java.time.LocalDateTime;
import java.util.List;

/** Solo inserción y lectura: la bitácora es inmutable por diseño (no hay update ni delete). */
public interface AuditoriaRepository {
    long insert(RegistroAuditoria registro);

    List<RegistroAuditoria> findAfter(long lastId, int limit);

    List<RegistroAuditoria> findBetween(LocalDateTime desde, LocalDateTime hasta, int limit);

    long maxId();

    /** Último registro con alguna de esas acciones (p. ej. para saber si hay una evacuación en curso). */
    java.util.Optional<RegistroAuditoria> ultimaDe(String... acciones);
}
