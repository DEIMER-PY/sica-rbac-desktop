package com.acme.sica.config;

import com.acme.sica.acceso.VisitaFactory;
import com.acme.sica.acceso.chain.EjecutarEstrategiaHandler;
import com.acme.sica.acceso.chain.IngresoHandler;
import com.acme.sica.acceso.chain.PersonaBloqueadaHandler;
import com.acme.sica.acceso.chain.SalidaOlvidadaHandler;
import com.acme.sica.acceso.chain.SolicitudDuplicadaHandler;
import com.acme.sica.acceso.strategy.IngresoStrategyResolver;
import com.acme.sica.acceso.strategy.PreRegistradoStrategy;
import com.acme.sica.acceso.strategy.SolicitudAprobacionStrategy;
import com.acme.sica.acceso.strategy.TrabajadorStrategy;
import com.acme.sica.events.EventBus;
import com.acme.sica.events.RemoteEventPoller;
import com.acme.sica.repository.AuditoriaRepository;
import com.acme.sica.repository.IncidenteRepository;
import com.acme.sica.repository.jdbc.JdbcIncidenteRepository;
import com.acme.sica.service.BitacoraService;
import com.acme.sica.service.IncidenteService;
import com.acme.sica.service.ReporteService;
import com.acme.sica.service.impl.BitacoraServiceImpl;
import com.acme.sica.service.impl.IncidenteServiceImpl;
import com.acme.sica.service.impl.ReporteServiceImpl;
import com.acme.sica.repository.EmpresaRepository;
import com.acme.sica.repository.PersonaRepository;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.repository.jdbc.JdbcAuditoriaRepository;
import com.acme.sica.repository.jdbc.JdbcEmpresaRepository;
import com.acme.sica.repository.jdbc.JdbcPersonaRepository;
import com.acme.sica.repository.jdbc.JdbcRolRepository;
import com.acme.sica.repository.jdbc.JdbcUsuarioRepository;
import com.acme.sica.repository.jdbc.JdbcVisitaRepository;
import com.acme.sica.repository.jdbc.TransactionManager;
import com.acme.sica.security.AuthorizationGuard;
import com.acme.sica.security.SecuredServiceProxy;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.AccesoService;
import com.acme.sica.service.AuditLogger;
import com.acme.sica.service.AuthService;
import com.acme.sica.service.EmpresaService;
import com.acme.sica.service.PersonaService;
import com.acme.sica.service.UsuarioService;
import com.acme.sica.service.impl.AccesoServiceImpl;
import com.acme.sica.service.impl.AuthServiceImpl;
import com.acme.sica.service.impl.DbAuditLogger;
import com.acme.sica.service.impl.EmpresaServiceImpl;
import com.acme.sica.service.impl.PersonaServiceImpl;
import com.acme.sica.service.impl.UsuarioServiceImpl;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Raíz de composición (inyección de dependencias manual, sin frameworks).
 * Es el ÚNICO lugar que conoce las implementaciones concretas: el resto del sistema depende de interfaces (DIP).
 * Todos los servicios de negocio se entregan envueltos en {@link SecuredServiceProxy} (RBAC + auditoría).
 */
public final class AppContext {

    private final TransactionManager tx;
    private final SessionContext session = SessionContext.get();

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final AuditoriaRepository auditoriaRepository;
    private final EmpresaRepository empresaRepository;
    private final PersonaRepository personaRepository;
    private final VisitaRepository visitaRepository;

    private final AuditLogger auditLogger;
    private final AuthorizationGuard guard;

    private final AuthService authService;
    private final UsuarioService usuarioService;
    private final EmpresaService empresaService;
    private final PersonaService personaService;
    private final AccesoService accesoService;
    private final IncidenteService incidenteService;
    private final BitacoraService bitacoraService;
    private final ReporteService reporteService;
    private final RemoteEventPoller eventPoller;

    public AppContext(DataSource dataSource) {
        this.tx = new TransactionManager(dataSource);

        usuarioRepository = new JdbcUsuarioRepository(tx);
        rolRepository = new JdbcRolRepository(tx);
        auditoriaRepository = new JdbcAuditoriaRepository(tx);
        empresaRepository = new JdbcEmpresaRepository(tx);
        personaRepository = new JdbcPersonaRepository(tx);
        visitaRepository = new JdbcVisitaRepository(tx);

        auditLogger = new DbAuditLogger(auditoriaRepository, session);
        guard = new AuthorizationGuard(rolRepository, session);

        authService = new AuthServiceImpl(usuarioRepository, rolRepository, auditLogger, session);
        usuarioService = secured(UsuarioService.class, new UsuarioServiceImpl(usuarioRepository, rolRepository, session));
        empresaService = secured(EmpresaService.class, new EmpresaServiceImpl(empresaRepository));
        personaService = secured(PersonaService.class, new PersonaServiceImpl(personaRepository));
        accesoService = secured(AccesoService.class, buildAccesoService());

        IncidenteRepository incidenteRepository = new JdbcIncidenteRepository(tx);
        incidenteService = secured(IncidenteService.class,
                new IncidenteServiceImpl(incidenteRepository, visitaRepository, session, LocalDateTime::now));
        bitacoraService = secured(BitacoraService.class, new BitacoraServiceImpl(auditoriaRepository));
        reporteService = secured(ReporteService.class,
                new ReporteServiceImpl(visitaRepository, incidenteRepository, auditoriaRepository, session));
        eventPoller = new RemoteEventPoller(auditoriaRepository, EventBus.get(),
                AppConfig.get().intValue("sica.realtime.poll.ms", 1500));
    }

    private AccesoServiceImpl buildAccesoService() {
        VisitaFactory factory = new VisitaFactory();
        IngresoStrategyResolver resolver = new IngresoStrategyResolver(List.of(
                new PreRegistradoStrategy(visitaRepository, auditLogger),
                new TrabajadorStrategy(visitaRepository, factory, auditLogger),
                SolicitudAprobacionStrategy.noAnunciado(visitaRepository, factory, auditLogger),
                SolicitudAprobacionStrategy.carnetOlvidado(visitaRepository, factory, auditLogger)
        ), visitaRepository);

        IngresoHandler cadena = new PersonaBloqueadaHandler(auditLogger);
        cadena.enlazar(new SolicitudDuplicadaHandler(visitaRepository))
                .enlazar(new SalidaOlvidadaHandler(visitaRepository, auditLogger))
                .enlazar(new EjecutarEstrategiaHandler(resolver));

        return new AccesoServiceImpl(personaRepository, visitaRepository, cadena, resolver, factory,
                auditLogger, tx, session, LocalDateTime::now);
    }

    private <T> T secured(Class<T> type, T impl) {
        return SecuredServiceProxy.wrap(type, impl, guard, auditLogger);
    }

    public SessionContext session() {
        return session;
    }

    public TransactionManager tx() {
        return tx;
    }

    public AuditLogger auditLogger() {
        return auditLogger;
    }

    public AuditoriaRepository auditoriaRepository() {
        return auditoriaRepository;
    }

    public PersonaRepository personaRepository() {
        return personaRepository;
    }

    public VisitaRepository visitaRepository() {
        return visitaRepository;
    }

    public EmpresaRepository empresaRepository() {
        return empresaRepository;
    }

    public AuthorizationGuard guard() {
        return guard;
    }

    public AuthService authService() {
        return authService;
    }

    public UsuarioService usuarioService() {
        return usuarioService;
    }

    public EmpresaService empresaService() {
        return empresaService;
    }

    public PersonaService personaService() {
        return personaService;
    }

    public AccesoService accesoService() {
        return accesoService;
    }

    public IncidenteService incidenteService() {
        return incidenteService;
    }

    public BitacoraService bitacoraService() {
        return bitacoraService;
    }

    public ReporteService reporteService() {
        return reporteService;
    }

    public RemoteEventPoller eventPoller() {
        return eventPoller;
    }
}
