package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.repository.PersonaRepository;
import com.acme.sica.service.PersonaService;

import java.util.List;
import java.util.Optional;

public class PersonaServiceImpl implements PersonaService {

    private final PersonaRepository repository;

    public PersonaServiceImpl(PersonaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Persona> listar() {
        return repository.findAll();
    }

    @Override
    public Optional<Persona> buscarPorDocumento(String documento) {
        if (documento == null || documento.isBlank()) {
            return Optional.empty();
        }
        return repository.findByDocumento(documento);
    }

    @Override
    public Persona crear(Persona persona) {
        Persona p = validar(persona);
        return Validaciones.unico(() -> repository.insert(p),
                "Ya existe una persona registrada con el documento " + p.documento() + ".");
    }

    @Override
    public Persona actualizar(Persona persona) {
        Persona p = validar(persona);
        Validaciones.unico(() -> {
            repository.update(p);
            return p;
        }, "Ya existe otra persona con el documento " + p.documento() + ".");
        return repository.findById(p.id()).orElse(p);
    }

    @Override
    public void eliminar(Integer id) {
        Validaciones.borrar(() -> repository.delete(id), "la persona");
    }

    @Override
    public Persona cambiarEstadoAcceso(Integer personaId, EstadoAcceso nuevoEstado, String motivo) {
        Persona actual = repository.findById(personaId)
                .orElseThrow(() -> new BusinessException("La persona no existe."));
        if (nuevoEstado == EstadoAcceso.PROHIBIDO) {
            Validaciones.texto(motivo, "motivo del bloqueo", 255);
        }
        if (actual.estadoAcceso() == nuevoEstado) {
            throw new BusinessException("La persona ya se encuentra en estado '" + nuevoEstado + "'.");
        }
        repository.updateEstadoAcceso(personaId, nuevoEstado);
        return actual.toBuilder().estadoAcceso(nuevoEstado).build();
    }

    private static Persona validar(Persona p) {
        String nombre = Validaciones.texto(p.nombre(), "nombre", 100);
        String documento = Validaciones.documento(p.documento());
        if (p.tipo() == null) {
            throw new BusinessException("Seleccione el tipo de persona.");
        }
        if (p.tipo() == TipoPersona.TRABAJADOR && p.empresaId() == null) {
            throw new BusinessException("Un trabajador debe pertenecer a una empresa.");
        }
        if (p.urlFoto() != null && !p.urlFoto().matches("^https?://.{3,240}$")) {
            throw new BusinessException("La URL de la foto debe iniciar con http:// o https://");
        }
        return p.toBuilder().nombre(nombre).documento(documento)
                .estadoAcceso(p.estadoAcceso() == null ? EstadoAcceso.ACTIVO : p.estadoAcceso())
                .build();
    }
}
