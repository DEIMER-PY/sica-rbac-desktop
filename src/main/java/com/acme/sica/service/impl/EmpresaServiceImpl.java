package com.acme.sica.service.impl;

import com.acme.sica.model.Empresa;
import com.acme.sica.repository.EmpresaRepository;
import com.acme.sica.service.EmpresaService;

import java.util.List;

public class EmpresaServiceImpl implements EmpresaService {

    private final EmpresaRepository repository;

    public EmpresaServiceImpl(EmpresaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Empresa> listar() {
        return repository.findAll();
    }

    @Override
    public Empresa crear(Empresa empresa) {
        return repository.insert(validar(empresa));
    }

    @Override
    public Empresa actualizar(Empresa empresa) {
        Empresa e = validar(empresa);
        repository.update(e);
        return e;
    }

    @Override
    public void eliminar(Integer id) {
        Validaciones.borrar(() -> repository.delete(id), "la empresa");
    }

    private static Empresa validar(Empresa e) {
        String contacto = e.contactoPrincipal() == null || e.contactoPrincipal().isBlank() ? null : e.contactoPrincipal().trim();
        return new Empresa(e.id(), Validaciones.texto(e.nombre(), "nombre", 100), contacto);
    }
}
