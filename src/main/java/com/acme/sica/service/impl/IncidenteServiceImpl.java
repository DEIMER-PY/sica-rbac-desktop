package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.IncidenteRepository;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.IncidenteService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

public class IncidenteServiceImpl implements IncidenteService {

    private final IncidenteRepository incidentes;
    private final VisitaRepository visitas;
    private final SessionContext session;
    private final Supplier<LocalDateTime> reloj;

    public IncidenteServiceImpl(IncidenteRepository incidentes, VisitaRepository visitas,
                                SessionContext session, Supplier<LocalDateTime> reloj) {
        this.incidentes = incidentes;
        this.visitas = visitas;
        this.session = session;
        this.reloj = reloj;
    }

    @Override
    public List<Incidente> listar() {
        return incidentes.findAll();
    }

    @Override
    public Incidente registrar(Integer visitaId, String descripcion) {
        if (visitaId == null || visitas.findById(visitaId).isEmpty()) {
            throw new BusinessException("Seleccione la visita durante la cual ocurrió el incidente.");
        }
        String texto = Validaciones.texto(descripcion, "descripción", 2000);
        if (texto.length() < 10) {
            throw new BusinessException("Describa el incidente con al menos 10 caracteres.");
        }
        Usuario u = session.usuario().orElseThrow();
        return incidentes.insert(new Incidente(null, visitaId, null, u.id(), u.nombre(), reloj.get().withNano(0), texto));
    }
}
