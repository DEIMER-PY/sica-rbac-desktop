package com.acme.sica.tools;

import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.model.Visita;

import java.util.List;

/**
 * Herramienta de demo: desde OTRO proceso, la funcionaria resuelve las solicitudes pendientes de su empresa
 * y el guarda confirma el ingreso de las aprobadas.
 * Uso: SimularFuncionario aprobar|rechazar|checkin
 */
public final class SimularFuncionario {

    public static void main(String[] args) {
        AppContext ctx = new AppContext(DataSourceProvider.get());
        String accion = args.length == 0 ? "aprobar" : args[0];
        if ("checkin".equals(accion)) {
            ctx.authService().login("guarda@acme.com", "Guarda2026*");
            List<Visita> hoy = ctx.accesoService().visitas(java.time.LocalDate.now().atStartOfDay(),
                    java.time.LocalDate.now().plusDays(1).atStartOfDay());
            hoy.stream().filter(v -> v.estado() == com.acme.sica.model.EstadoVisita.APROBADO
                            && v.motivo() != null && v.motivo().startsWith("[Portal móvil]"))
                    .forEach(v -> System.out.println("check-in: " + ctx.accesoService().confirmarIngreso(v.id()).personaNombre()));
        } else {
            ctx.authService().login("funcionario@acme.com", "Func2026*");
            for (Visita v : ctx.accesoService().pendientes()) {
                boolean aprobar = "aprobar".equals(accion);
                ctx.accesoService().resolverSolicitud(v.id(), aprobar, aprobar ? null : "Agenda completa hoy");
                System.out.println((aprobar ? "aprobada: " : "rechazada: ") + v.personaNombre());
            }
        }
        ctx.authService().logout();
        DataSourceProvider.shutdown();
    }
}
