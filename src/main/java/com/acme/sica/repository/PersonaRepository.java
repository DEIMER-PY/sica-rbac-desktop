package com.acme.sica.repository;

import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Persona;

import java.util.List;
import java.util.Optional;

public interface PersonaRepository {
    List<Persona> findAll();

    Optional<Persona> findById(int id);

    Optional<Persona> findByDocumento(String documento);

    Persona insert(Persona persona);

    void update(Persona persona);

    void updateEstadoAcceso(int personaId, EstadoAcceso estado);

    void delete(int id);
}
