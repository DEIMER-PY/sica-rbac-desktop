package com.acme.sica.service.impl;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.PreRegistro;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.acceso.VisitaFactory;
import com.acme.sica.acceso.chain.IngresoHandler;
import com.acme.sica.acceso.strategy.IngresoStrategyResolver;
import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.PersonaRepository;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.repository.UnitOfWork;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.AccesoService;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.util.Json;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public class AccesoServiceImpl implements AccesoService {

    private final PersonaRepository personas;
    private final VisitaRepository visitas;
    private final IngresoHandler cadenaIngreso;
    private final IngresoStrategyResolver resolver;
    private final VisitaFactory factory;
    private final AuditLogger audit;
    private final UnitOfWork tx;
    private final SessionContext session;
    private final Supplier<LocalDateTime> reloj;

    public AccesoServiceImpl(PersonaRepository personas, VisitaRepository visitas, IngresoHandler cadenaIngreso,
                             IngresoStrategyResolver resolver, VisitaFactory factory, AuditLogger audit,
                             UnitOfWork tx, SessionContext session, Supplier<LocalDateTime> reloj) {
        this.personas = personas;
        this.visitas = visitas;
        this.cadenaIngreso = cadenaIngreso;
        this.resolver = resolver;
        this.factory = factory;
        this.audit = audit;
        this.tx = tx;
        this.session = session;
        this.reloj = reloj;
    }

    private LocalDateTime ahora() {
        return reloj.get().withNano(0);
    }

    private Usuario operador() {
        return session.usuario().orElseThrow(() -> new BusinessException("No hay una sesión activa."));
    }

    @Override
    public Optional<FichaAcceso> consultarPorDocumento(String documento) {
        if (documento == null || documento.isBlank()) {
            return Optional.empty();
        }
        return personas.findByDocumento(documento).map(p -> {
            ContextoIngreso ctx = new ContextoIngreso(p, new SolicitudIngreso(p.id(), false, null, null, null),
                    operador(), ahora());
            return new FichaAcceso(p, resolver.detectar(ctx),
                    visitas.findAbiertaByPersona(p.id()),
                    visitas.findPendienteByPersona(p.id()),
                    visitas.findAprobadaParaFecha(p.id(), ctx.ahora().toLocalDate()));
        });
    }

    @Override
    public ResultadoIngreso registrarIngreso(SolicitudIngreso solicitud) {
        Persona persona = personas.findById(solicitud.personaId())
                .orElseThrow(() -> new BusinessException("La persona no existe."));
        SolicitudIngreso normalizada = new SolicitudIngreso(solicitud.personaId(), solicitud.sinDocumento(),
                solicitud.empresaDestinoId(), Validaciones.placaOpcional(solicitud.vehiculoPlaca()),
                solicitud.motivo() == null ? null : solicitud.motivo().trim());
        ContextoIngreso ctx = new ContextoIngreso(persona, normalizada, operador(), ahora());
        try {
            // Toda la cadena es atómica: cerrar la visita olvidada + crear la nueva + auditoría.
            tx.inTransaction(() -> cadenaIngreso.procesar(ctx));
        } catch (BusinessException e) {
            ctx.accionesAlRechazar().forEach(Runnable::run);
            throw e;
        }
        return ctx.resultado();
    }

    @Override
    public Visita confirmarIngreso(Integer visitaId) {
        return tx.inTransaction(() -> {
            Visita v = cargar(visitaId);
            v.estado().pasarA(EstadoVisita.DENTRO);
            // misma regla que la cadena de ingreso: una persona no puede tener dos visitas abiertas a la vez
            visitas.findAbiertaByPersona(v.personaId()).filter(abierta -> !abierta.id().equals(v.id())).ifPresent(abierta -> {
                visitas.cambiarEstado(abierta.id(), abierta.estado().pasarA(EstadoVisita.CERRADA_SISTEMA), null);
                audit.registrar(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA, "visitas", abierta.id(), Json.obj()
                        .put("persona_id", v.personaId()).put("persona", v.personaNombre())
                        .put("documento", v.personaDocumento())
                        .put("fecha_entrada_anterior", abierta.fechaEntrada()).put("detectado_en", ahora()));
            });
            visitas.registrarEntrada(v.id(), ahora());
            audit.registrar(AuditActions.CHECK_IN, "visitas", v.id(), Json.obj()
                    .put("persona_id", v.personaId()).put("persona", v.personaNombre()).put("documento", v.personaDocumento())
                    .put("empresa_destino_id", v.empresaDestinoId()).put("escenario", "APROBACION_PREVIA"));
            return cargar(visitaId);
        });
    }

    @Override
    public Visita registrarSalida(Integer visitaId) {
        return tx.inTransaction(() -> {
            Visita v = cargar(visitaId);
            EstadoVisita destino = v.estado().pasarA(EstadoVisita.FUERA);
            visitas.registrarSalida(v.id(), ahora(), destino);
            audit.registrar(AuditActions.CHECK_OUT, "visitas", v.id(), Json.obj()
                    .put("persona_id", v.personaId()).put("documento", v.personaDocumento())
                    .put("empresa_destino_id", v.empresaDestinoId()));
            return cargar(visitaId);
        });
    }

    @Override
    public Visita preRegistrar(PreRegistro pr) {
        Usuario u = operador();
        Integer empresaId = u.empresaId() != null ? u.empresaId() : pr.empresaId();
        if (empresaId == null) {
            throw new BusinessException("Seleccione la empresa anfitriona.");
        }
        LocalDateTime fecha = pr.fechaProgramada();
        if (fecha == null || fecha.toLocalDate().isBefore(ahora().toLocalDate())) {
            throw new BusinessException("La fecha de la visita debe ser hoy o una fecha futura.");
        }
        String documento = Validaciones.documento(pr.documento());
        String placa = Validaciones.placaOpcional(pr.vehiculoPlaca());
        String motivo = Validaciones.texto(pr.motivo(), "motivo", 255);

        return tx.inTransaction(() -> {
            Persona persona = personas.findByDocumento(documento).orElseGet(() -> {
                Persona nueva = personas.insert(Persona.builder()
                        .nombre(Validaciones.texto(pr.nombre(), "nombre", 100))
                        .documento(documento)
                        .tipo(TipoPersona.INVITADO)
                        .empresa(empresaId, null)
                        .urlFoto(pr.urlFoto())
                        .build());
                audit.registrar(AuditActions.CREACION_PERSONA, "personas", nueva.id(),
                        Json.obj().put("documento", documento).put("origen", "pre_registro"));
                return nueva;
            });
            if (persona.bloqueada()) {
                throw new BusinessException(persona.nombre() + " tiene prohibición de ingreso; no se puede pre-registrar.");
            }
            Visita v = visitas.insert(factory.preRegistro(persona, empresaId, u.id(), fecha, motivo, placa));
            audit.registrar(AuditActions.PRE_REGISTRO_VISITA, "visitas", v.id(), Json.obj()
                    .put("persona_id", persona.id()).put("documento", documento)
                    .put("empresa_destino_id", empresaId).put("fecha_programada", fecha)
                    .put("codigo", v.codigoPase()));
            return v;
        });
    }

    @Override
    public Visita resolverSolicitud(Integer visitaId, boolean aprobar, String observacion) {
        Usuario u = operador();
        return tx.inTransaction(() -> {
            Visita v = cargar(visitaId);
            if (u.empresaId() != null && !Objects.equals(u.empresaId(), v.empresaDestinoId())) {
                throw new BusinessException("Solo puede resolver solicitudes dirigidas a su empresa.");
            }
            if (!v.estado().esPendiente()) {
                throw new BusinessException("La solicitud ya fue resuelta (" + v.estado() + ").");
            }
            EstadoVisita destino = v.estado().pasarA(aprobar ? EstadoVisita.APROBADO : EstadoVisita.RECHAZADO);
            visitas.cambiarEstado(v.id(), destino, u.id());
            audit.registrar(aprobar ? AuditActions.APROBACION_VISITA : AuditActions.RECHAZO_VISITA, "visitas", v.id(),
                    Json.obj().put("persona_id", v.personaId()).put("persona", v.personaNombre())
                            .put("empresa_destino_id", v.empresaDestinoId())
                            .put("estado_anterior", v.estado().name())
                            .put("observacion", observacion == null || observacion.isBlank() ? null : observacion.trim())
                            .put("codigo", v.codigoPase()));
            return cargar(visitaId);
        });
    }

    @Override
    public List<Visita> pendientes() {
        return visitas.findPendientes(operador().empresaId());
    }

    @Override
    public List<Visita> programadas() {
        return visitas.findProgramadas(operador().empresaId(), ahora().toLocalDate());
    }

    @Override
    public List<Visita> visitas(LocalDateTime desde, LocalDateTime hasta) {
        // como pendientes() y programadas(): un funcionario solo ve las visitas a su empresa
        Integer empresa = operador().empresaId();
        List<Visita> todas = visitas.findBetween(desde, hasta);
        return empresa == null ? todas
                : todas.stream().filter(v -> Objects.equals(empresa, v.empresaDestinoId())).toList();
    }

    @Override
    public Optional<Visita> visita(Integer id) {
        return visitas.findById(id);
    }

    @Override
    public List<Visita> personasDentro() {
        return visitas.findByEstado(EstadoVisita.DENTRO);
    }

    private Visita cargar(Integer id) {
        return visitas.findById(id).orElseThrow(() -> new BusinessException("La visita #" + id + " no existe."));
    }
}
