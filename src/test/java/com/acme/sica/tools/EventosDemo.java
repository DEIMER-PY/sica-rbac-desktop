package com.acme.sica.tools;

import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;

/**
 * Herramienta de pruebas: como guarda, provoca eventos que otros puestos deben ver como avisos — un intento de
 * ingreso de la persona con prohibición (Mateo Bloqueado) y la llegada del primer invitado aprobado de hoy.
 * Espera unos segundos antes de empezar para dar tiempo a que los otros puestos abran sesión.
 * Uso: java ... com.acme.sica.tools.EventosDemo [segundosDeEspera]
 */
public final class EventosDemo {

    public static void main(String[] args) throws Exception {
        Thread.sleep(1000L * (args.length > 0 ? Integer.parseInt(args[0]) : 0));
        AppContext ctx = new AppContext(DataSourceProvider.get());
        Persona bloqueada = personaBloqueada(ctx);
        // un invitado de Andina Data (empresa 2) aprobado para ahora, para que su llegada avise al anfitrión
        ctx.authService().login("admin@acme.com", "Admin2026*");
        try {
            ctx.accesoService().preRegistrar(new com.acme.sica.acceso.PreRegistro("Lucas Prieto", "5005005004",
                    "https://randomuser.me/api/portraits/men/22.jpg", 2, java.time.LocalDateTime.now().withSecond(0).withNano(0),
                    "Reunión de proyecto", null));
        } finally {
            ctx.authService().logout();
        }
        ctx.authService().login("guarda@acme.com", "Guarda2026*");
        try {
            try {
                ctx.accesoService().registrarIngreso(new SolicitudIngreso(bloqueada.id(), false, 1, null, "Visita"));
            } catch (RuntimeException esperado) {
                System.out.println("Denegado como se esperaba: " + esperado.getMessage());
            }
            ctx.accesoService().programadas().stream()
                    .filter(v -> v.estado() == EstadoVisita.APROBADO)
                    .filter(v -> v.fechaProgramada() != null && v.fechaProgramada().toLocalDate().equals(java.time.LocalDate.now()))
                    .findFirst()
                    .ifPresent(v -> {
                        ctx.accesoService().confirmarIngreso(v.id());
                        System.out.println("Ingresó " + v.personaNombre() + " (empresa " + v.empresaDestinoNombre() + ")");
                    });
        } finally {
            ctx.authService().logout();
        }
        System.exit(0);
    }

    /** La de data.sql (Mateo Bloqueado) o, si se borró, una persona de prueba bloqueada por el administrador. */
    private static Persona personaBloqueada(AppContext ctx) {
        ctx.authService().login("admin@acme.com", "Admin2026*");
        try {
            return ctx.personaService().listar().stream().filter(Persona::bloqueada).findFirst().orElseGet(() -> {
                Persona p = ctx.personaService().buscarPorDocumento("3003003001").orElseGet(() ->
                        ctx.personaService().crear(Persona.builder().nombre("Mateo Bloqueado").documento("3003003001")
                                .tipo(com.acme.sica.model.TipoPersona.INVITADO)
                                .estadoAcceso(com.acme.sica.model.EstadoAcceso.ACTIVO)
                                .urlFoto("https://randomuser.me/api/portraits/men/90.jpg").build()));
                return ctx.personaService().cambiarEstadoAcceso(p.id(), com.acme.sica.model.EstadoAcceso.PROHIBIDO,
                        "Persona de prueba para el aviso de ingreso denegado");
            });
        } finally {
            ctx.authService().logout();
        }
    }
}
