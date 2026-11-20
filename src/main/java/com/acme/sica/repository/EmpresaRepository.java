package com.acme.sica.repository;

import com.acme.sica.model.Empresa;

import java.util.List;
import java.util.Optional;

public interface EmpresaRepository {
    List<Empresa> findAll();

    Optional<Empresa> findById(int id);

    Empresa insert(Empresa empresa);

    void update(Empresa empresa);

    void delete(int id);
}
