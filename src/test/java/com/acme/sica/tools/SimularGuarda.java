package com.acme.sica.tools;

import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;

/**
 * Herramienta de demo: simula desde OTRO proceso al guarda registrando un invitado no anunciado.
 * Uso: SimularGuarda nombre documento empresaId
 */
public final class SimularGuarda {

    public static void main(String[] args) {
        AppContext ctx = new AppContext(DataSourceProvider.get());
        ctx.authService().login("guarda@acme.com", "Guarda2026*");
        Persona p = ctx.personaService().buscarPorDocumento(args[1]).orElseGet(() -> ctx.personaService().crear(
                Persona.builder().nombre(args[0]).documento(args[1]).tipo(TipoPersona.INVITADO).build()));
        var r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(p.id(), false, Integer.valueOf(args[2]),
                null, "Visita de demostración"));
        System.out.println("solicitud: visita #" + r.visita().id() + " estado " + r.visita().estado());
        ctx.authService().logout();
        DataSourceProvider.shutdown();
    }
}
