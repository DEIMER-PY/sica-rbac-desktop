package com.acme.sica.it;

import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.PreRegistro;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.config.AppContext;
import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;
import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas de extremo a extremo de los 4 flujos del enunciado contra un MySQL real (Testcontainers). */
@Tag("integration")
class FlujosAccesoIntegrationTest {

    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withCopyFileToContainer(MountableFile.forHostPath("db/schema.sql"), "/docker-entrypoint-initdb.d/01-schema.sql")
            .withCopyFileToContainer(MountableFile.forHostPath("db/data.sql"), "/docker-entrypoint-initdb.d/02-data.sql")
            .withCopyFileToContainer(MountableFile.forHostPath("db/grants.sql"), "/docker-entrypoint-initdb.d/03-grants.sql");

    static HikariDataSource ds;
    static AppContext ctx;

    @BeforeAll
    static void start() {
        MYSQL.start();
        ds = new HikariDataSource();
        ds.setJdbcUrl("jdbc:mysql://" + MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306)
                + "/sica?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=LOCAL&forceConnectionTimeZoneToSession=true");
        ds.setUsername("sica_app");
        ds.setPassword("sica_app_change_me");
        ctx = new AppContext(ds);
    }

    @AfterAll
    static void stop() {
        ds.close();
        MYSQL.stop();
    }

    @AfterEach
    void logout() {
        ctx.authService().logout();
    }

    private static void login(String email, String pass) {
        ctx.authService().login(email, pass);
    }

    private static List<String> accionesRecientes(int n) {
        return ctx.auditoriaRepository().findAfter(Math.max(0, ctx.auditoriaRepository().maxId() - n), n)
                .stream().map(RegistroAuditoria::accion).toList();
    }

    @Test
    void flujo1_invitadoPreRegistradoHaceCheckIn() {
        login("guarda@acme.com", "Guarda2026*");
        FichaAcceso ficha = ctx.accesoService().consultarPorDocumento("2002002001").orElseThrow();
        assertEquals(EscenarioIngreso.PRE_REGISTRADO, ficha.escenarioSugerido());
        assertTrue(ficha.autorizado());

        ResultadoIngreso r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(ficha.persona().id(), false, null, null, null));

        assertEquals(EstadoVisita.DENTRO, r.visita().estado());
        assertFalse(r.requiereAprobacion());
        assertTrue(accionesRecientes(3).contains(AuditActions.CHECK_IN));
    }

    @Test
    void flujo2_invitadoNoAnunciadoEsAprobadoEnTiempoRealPorSuEmpresa() {
        login("guarda@acme.com", "Guarda2026*");
        Persona nuevo = ctx.personaService().crear(Persona.builder().nombre("Invitado Sorpresa").documento("9090909090")
                .tipo(TipoPersona.INVITADO).build());
        ResultadoIngreso r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(nuevo.id(), false, 1, "abc-123", "Demo"));
        assertEquals(EstadoVisita.PENDIENTE, r.visita().estado());
        assertTrue(r.requiereAprobacion());
        Integer visitaId = r.visita().id();
        ctx.authService().logout();

        // Un funcionario de OTRA empresa no puede resolverla
        login("funcionaria2@acme.com", "Func2026*");
        assertTrue(ctx.accesoService().pendientes().stream().noneMatch(v -> v.id().equals(visitaId)));
        assertThrows(BusinessException.class, () -> ctx.accesoService().resolverSolicitud(visitaId, true, null));
        ctx.authService().logout();

        login("funcionario@acme.com", "Func2026*");
        assertTrue(ctx.accesoService().pendientes().stream().anyMatch(v -> v.id().equals(visitaId)));
        Visita aprobada = ctx.accesoService().resolverSolicitud(visitaId, true, "Lo espero en sala 3");
        assertEquals(EstadoVisita.APROBADO, aprobada.estado());
        ctx.authService().logout();

        login("guarda@acme.com", "Guarda2026*");
        Visita dentro = ctx.accesoService().confirmarIngreso(visitaId);
        assertEquals(EstadoVisita.DENTRO, dentro.estado());
        Visita fuera = ctx.accesoService().registrarSalida(visitaId);
        assertEquals(EstadoVisita.FUERA, fuera.estado());
        assertTrue(fuera.fechaSalida() != null);
    }

    @Test
    void flujo3_trabajadorConCarnetOlvidadoQuedaPendienteParaSuEmpresa() {
        login("guarda@acme.com", "Guarda2026*");
        Persona valentina = ctx.personaService().buscarPorDocumento("1001001003").orElseThrow();

        ResultadoIngreso r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(valentina.id(), true, null, null, null));

        assertEquals(EscenarioIngreso.CARNET_OLVIDADO, r.escenario());
        assertEquals(EstadoVisita.PENDIENTE_OLVIDO, r.visita().estado());
        assertEquals(valentina.empresaId(), r.visita().empresaDestinoId());
        // no se permite duplicar la solicitud
        assertThrows(BusinessException.class,
                () -> ctx.accesoService().registrarIngreso(new SolicitudIngreso(valentina.id(), true, null, null, null)));
    }

    @Test
    void flujo4_salidaOlvidadaSeCierraPorSistemaSinBloquearIngreso() {
        login("guarda@acme.com", "Guarda2026*");
        Persona jorge = ctx.personaService().buscarPorDocumento("1001001002").orElseThrow();
        Visita abierta = ctx.visitaRepository().findAbiertaByPersona(jorge.id()).orElseThrow();

        ResultadoIngreso r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(jorge.id(), false, null, null, null));

        assertEquals(EstadoVisita.DENTRO, r.visita().estado());
        assertEquals(EstadoVisita.CERRADA_SISTEMA, ctx.visitaRepository().findById(abierta.id()).orElseThrow().estado());
        assertFalse(r.avisos().isEmpty());
        assertTrue(accionesRecientes(4).contains(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA));
    }

    @Test
    void personaBloqueadaEsRechazadaYQuedaAuditado() {
        login("guarda@acme.com", "Guarda2026*");
        Persona mateo = ctx.personaService().buscarPorDocumento("3003003001").orElseThrow();

        assertThrows(BusinessException.class,
                () -> ctx.accesoService().registrarIngreso(new SolicitudIngreso(mateo.id(), false, 1, null, null)));

        assertEquals(AuditActions.INGRESO_DENEGADO, accionesRecientes(1).get(0));
        assertTrue(ctx.visitaRepository().findPendienteByPersona(mateo.id()).isEmpty());
    }

    @Test
    void rbacNiegaOperacionesSinPermiso() {
        login("funcionario@acme.com", "Func2026*");
        assertThrows(AccessDeniedException.class,
                () -> ctx.accesoService().registrarIngreso(new SolicitudIngreso(1, false, null, null, null)));
        assertThrows(AccessDeniedException.class, () -> ctx.usuarioService().listar());
    }

    @Test
    void funcionarioPreRegistraInvitadoConCodigoDePase() {
        login("funcionario@acme.com", "Func2026*");
        Visita v = ctx.accesoService().preRegistrar(new PreRegistro("Nueva Invitada", "5550001112", null, null,
                LocalDateTime.now().plusHours(2), "Entrevista", null));
        assertEquals(EstadoVisita.APROBADO, v.estado());
        assertEquals(1, v.empresaDestinoId());
        assertTrue(v.codigoPase().startsWith("P-"));
    }

    @Test
    void bitacoraEsInmutableParaElUsuarioDeLaAplicacion() throws SQLException {
        try (Connection c = ds.getConnection()) {
            assertThrows(SQLException.class, () -> c.createStatement().executeUpdate("UPDATE bitacora_auditoria SET detalles = 'x'"));
            assertThrows(SQLException.class, () -> c.createStatement().executeUpdate("DELETE FROM bitacora_auditoria"));
        }
    }

    @Test
    void sondeoPublicaEventosDeOtrasInstanciasEnTiempoReal() throws Exception {
        var recibidos = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var poller = new com.acme.sica.events.RemoteEventPoller(ctx.auditoriaRepository(),
                com.acme.sica.events.EventBus.get(), 100);
        try (var sub = com.acme.sica.events.EventBus.get().subscribe(e -> recibidos.add(e.accion()), AuditActions.VISITAS)) {
            poller.start();
            Thread.sleep(300);   // primer ciclo: fija el último id
            login("guarda@acme.com", "Guarda2026*");
            Persona nuevo = ctx.personaService().crear(Persona.builder().nombre("Invitado Tiempo Real")
                    .documento("7070707070").tipo(TipoPersona.INVITADO).build());
            ctx.accesoService().registrarIngreso(new SolicitudIngreso(nuevo.id(), false, 2, null, "Prueba"));
            long limite = System.currentTimeMillis() + 3000;
            while (!recibidos.contains(AuditActions.SOLICITUD_INGRESO) && System.currentTimeMillis() < limite) {
                Thread.sleep(50);
            }
        } finally {
            poller.close();
        }
        assertTrue(recibidos.contains(AuditActions.SOLICITUD_INGRESO));
    }

    @Test
    void supervisorRegistraIncidenteYGeneraReportes() throws Exception {
        login("supervisor@acme.com", "Super2026*");
        var incidente = ctx.incidenteService().registrar(3, "Persona olvidó devolver la tarjeta de visitante.");
        assertTrue(incidente.id() > 0);
        assertEquals(AuditActions.REGISTRO_INCIDENTE, accionesRecientes(1).get(0));

        var resumen = ctx.reporteService().resumen(LocalDateTime.now().minusDays(7), LocalDateTime.now().plusDays(1));
        assertTrue(resumen.totalVisitas() > 0);

        var tabla = ctx.reporteService().reporteEvacuacion();
        var pdf = java.nio.file.Files.createTempFile("evacuacion", ".pdf");
        ctx.reporteService().exportar(tabla, new com.acme.sica.report.PdfReportExporter(), pdf);
        assertTrue(java.nio.file.Files.size(pdf) > 500);
        assertEquals(AuditActions.EXPORTACION_REPORTE, accionesRecientes(1).get(0));
    }

    @Test
    void loginFallidoQuedaRegistrado() {
        assertThrows(BusinessException.class, () -> ctx.authService().login("guarda@acme.com", "incorrecta"));
        assertEquals(AuditActions.LOGIN_FALLIDO, accionesRecientes(1).get(0));
    }

    // ---------------------------------------------------------------- normalización (4FN)

    @Test
    void funcionario_guarda_su_empresa_en_la_especializacion_y_la_pierde_al_cambiar_de_rol() {
        login("admin@acme.com", "Admin2026*");
        Usuario creado = ctx.usuarioService().crear(
                new Usuario(null, "Funcionaria Nueva", "nueva@acme.com", null, 4, null, true, 3, null), "Clave2026*");
        Usuario leido = ctx.usuarioService().listar().stream().filter(u -> u.id().equals(creado.id())).findFirst().orElseThrow();
        assertEquals(3, leido.empresaId());

        ctx.usuarioService().actualizar(new Usuario(creado.id(), "Funcionaria Nueva", "nueva@acme.com", null, 3, null, true, null, null), null);
        Usuario guarda = ctx.usuarioService().listar().stream().filter(u -> u.id().equals(creado.id())).findFirst().orElseThrow();
        assertEquals(null, guarda.empresaId());
    }

    @Test
    void la_base_rechaza_asociar_una_empresa_a_quien_no_es_funcionario() throws SQLException {
        try (Connection c = ds.getConnection()) {
            SQLException e = assertThrows(SQLException.class, () -> c.createStatement()
                    .executeUpdate("INSERT INTO funcionarios_empresa (usuario_id, empresa_id) VALUES (3, 1)"));
            assertTrue(e.getMessage().contains("Funcionario de Empresa"));
        }
    }

    @Test
    void funcionarioSoloVeEnElHistorialLasVisitasASuEmpresa() {
        LocalDateTime desde = LocalDateTime.now().minusDays(30);
        LocalDateTime hasta = LocalDateTime.now().plusDays(3);
        // garantiza visitas a dos empresas distintas en el rango
        login("admin@acme.com", "Admin2026*");
        ctx.accesoService().preRegistrar(new PreRegistro("Invitada Otra Empresa", "7070707070", null, 2,
                LocalDateTime.now().plusHours(2), "Reunión", null));
        List<Visita> todas = ctx.accesoService().visitas(desde, hasta);
        assertTrue(todas.stream().map(Visita::empresaDestinoId).distinct().count() > 1);
        ctx.authService().logout();

        login("funcionario@acme.com", "Func2026*");
        Integer suEmpresa = ctx.session().usuario().map(Usuario::empresaId).orElseThrow();
        List<Visita> propias = ctx.accesoService().visitas(desde, hasta);
        assertFalse(propias.isEmpty());
        assertTrue(propias.stream().allMatch(v -> suEmpresa.equals(v.empresaDestinoId())),
                "un funcionario no debe ver visitantes de otras empresas");
        assertTrue(propias.size() < todas.size());
    }

    @Test
    void losEventosDeIngresoLlevanElNombreDeLaPersonaParaLosAvisos() {
        login("guarda@acme.com", "Guarda2026*");
        Persona mateo = ctx.personaService().buscarPorDocumento("3003003001").orElseThrow();
        assertThrows(BusinessException.class,
                () -> ctx.accesoService().registrarIngreso(new SolicitudIngreso(mateo.id(), false, 1, null, null)));
        RegistroAuditoria denegado = ultimoRegistro();
        assertEquals(AuditActions.INGRESO_DENEGADO, denegado.accion());
        assertTrue(denegado.detalles().contains(mateo.nombre()), denegado.detalles());

        Persona pedro = ctx.personaService().buscarPorDocumento("1001001004").orElseThrow();
        ctx.accesoService().registrarIngreso(new SolicitudIngreso(pedro.id(), false, null, null, null));
        RegistroAuditoria ingreso = ctx.auditoriaRepository().findAfter(Math.max(0, ctx.auditoriaRepository().maxId() - 5), 5)
                .stream().filter(r -> AuditActions.CHECK_IN.equals(r.accion())).reduce((a, b) -> b).orElseThrow();
        assertTrue(ingreso.detalles().contains(pedro.nombre()), ingreso.detalles());
    }

    @Test
    void confirmarIngresoNoDejaDosVisitasAbiertasDeLaMismaPersona() {
        login("admin@acme.com", "Admin2026*");
        Visita primera = ctx.accesoService().preRegistrar(new PreRegistro("Invitado Repetido", "6060606060", null, 2,
                LocalDateTime.now(), "Primera", null));
        ctx.accesoService().confirmarIngreso(primera.id());
        Visita segunda = ctx.accesoService().preRegistrar(new PreRegistro("Invitado Repetido", "6060606060", null, 2,
                LocalDateTime.now(), "Segunda", null));
        ctx.accesoService().confirmarIngreso(segunda.id());

        long abiertas = ctx.accesoService().personasDentro().stream()
                .filter(v -> v.personaId().equals(segunda.personaId())).count();
        assertEquals(1, abiertas);
        assertEquals(EstadoVisita.CERRADA_SISTEMA, ctx.accesoService().visita(primera.id()).orElseThrow().estado());
        assertTrue(accionesRecientes(3).contains(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA));
    }

    private static RegistroAuditoria ultimoRegistro() {
        long max = ctx.auditoriaRepository().maxId();
        return ctx.auditoriaRepository().findAfter(max - 1, 1).get(0);
    }
}
