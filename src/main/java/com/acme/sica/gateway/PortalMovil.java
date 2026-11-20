package com.acme.sica.gateway;

import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Visita;
import com.acme.sica.service.AccesoService;
import com.acme.sica.service.EmpresaService;
import com.acme.sica.service.PersonaService;

import java.util.List;
import java.util.Optional;

/**
 * Reglas del canal de autoservicio móvil. No contiene lógica de acceso propia: delega en los mismos casos de uso
 * que usa la portería (por eso pasan por el Proxy RBAC y quedan auditados). Solo restringe el canal:
 * desde un teléfono únicamente se pueden <em>solicitar</em> ingresos de invitados no anunciados.
 */
public class PortalMovil {

    /** Datos que el teléfono necesita para seguir su solicitud. */
    public record Seguimiento(Integer visitaId, String persona, String empresa, EstadoVisita estado, boolean nueva) {
    }

    private final AccesoService acceso;
    private final PersonaService personas;
    private final EmpresaService empresas;

    public PortalMovil(AccesoService acceso, PersonaService personas, EmpresaService empresas) {
        this.acceso = acceso;
        this.personas = personas;
        this.empresas = empresas;
    }

    public List<Empresa> empresas() {
        return empresas.listar();
    }

    public Seguimiento solicitar(String nombre, String documento, Integer empresaId, String motivo) {
        if (empresaId == null) {
            throw new BusinessException("Seleccione la empresa que va a visitar.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new BusinessException("Indique brevemente el motivo de su visita.");
        }
        String doc = documento == null ? "" : documento.trim();
        Optional<FichaAcceso> ficha = acceso.consultarPorDocumento(doc);
        if (ficha.isPresent()) {
            FichaAcceso f = ficha.get();
            if (f.persona().tipo() == TipoPersona.TRABAJADOR) {
                throw new BusinessException("Los trabajadores del complejo ingresan directamente por portería con su carnet.");
            }
            if (f.visitaPendiente().isPresent()) {   // ya tiene una solicitud: se retoma su seguimiento
                Visita v = f.visitaPendiente().get();
                return new Seguimiento(v.id(), v.personaNombre(), v.empresaDestinoNombre(), v.estado(), false);
            }
            if (f.visitaAprobadaHoy().isPresent()) {
                Visita v = f.visitaAprobadaHoy().get();
                return new Seguimiento(v.id(), v.personaNombre(), v.empresaDestinoNombre(), v.estado(), false);
            }
            if (f.escenarioSugerido() != EscenarioIngreso.NO_ANUNCIADO && !f.persona().bloqueada()) {
                throw new BusinessException("Su ingreso debe gestionarse directamente en portería.");
            }
        }
        Persona p = ficha.map(FichaAcceso::persona).orElseGet(() -> personas.crear(Persona.builder()
                .nombre(nombre)
                .documento(doc)
                .tipo(TipoPersona.INVITADO)
                .build()));
        // Si la persona tiene prohibición, el caso de uso la rechaza y registra INGRESO_DENEGADO en la bitácora
        ResultadoIngreso r = acceso.registrarIngreso(new SolicitudIngreso(p.id(), false, empresaId, null,
                "[Portal móvil] " + motivo.trim()));
        Visita v = r.visita();
        return new Seguimiento(v.id(), v.personaNombre(), v.empresaDestinoNombre(), v.estado(), true);
    }

    public Optional<Visita> visita(Integer id) {
        return acceso.visita(id);
    }
}
