package com.acme.sica.tools;

import com.acme.sica.acceso.PreRegistro;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.model.Persona;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Agrega actividad del día por los servicios (auditados, como en la app real) para revisar el kanban, la agenda y la
 * bandeja de solicitudes con datos: dos invitados pre-registrados, uno que ya entró y una solicitud no anunciada.
 * No borra nada; para volver al estado inicial use scripts/db-load.ps1.
 * Uso: java ... com.acme.sica.tools.DatosDemo
 */
public final class DatosDemo {

    public static void main(String[] args) {
        AppContext ctx = new AppContext(DataSourceProvider.get());
        ctx.authService().login("admin@acme.com", "Admin2026*");
        try {
            LocalDate hoy = LocalDate.now();
            var a = ctx.accesoService().preRegistrar(new PreRegistro("Martina Gómez", "5005005001",
                    "https://randomuser.me/api/portraits/women/65.jpg", 1, hoy.atTime(LocalTime.of(15, 0)), "Entrevista de trabajo", null));
            var b = ctx.accesoService().preRegistrar(new PreRegistro("Tomás Rivera", "5005005002",
                    "https://randomuser.me/api/portraits/men/52.jpg", 2, hoy.atTime(LocalTime.of(16, 30)), "Auditoría externa", "QWE987"));
            ctx.accesoService().preRegistrar(new PreRegistro("Elena Duarte", "5005005003",
                    "https://randomuser.me/api/portraits/women/33.jpg", 3, hoy.plusDays(1).atTime(LocalTime.of(9, 0)), "Capacitación", null));
            ctx.accesoService().confirmarIngreso(a.id());
            System.out.println("Pre-registrados: " + a.codigoPase() + ", " + b.codigoPase() + "; " + a.personaNombre() + " ya entró");
            Persona ana = ctx.personaService().buscarPorDocumento("1001001001").orElseThrow();
            ctx.accesoService().registrarIngreso(new SolicitudIngreso(ana.id(), false, 1, null, "Jornada laboral"));
            Persona ricardo = ctx.personaService().buscarPorDocumento("2002002002").orElseThrow();
            var r = ctx.accesoService().registrarIngreso(new SolicitudIngreso(ricardo.id(), false, 2, null, "Entrega de documentos"));
            System.out.println("Solicitud no anunciada: " + r.visita().personaNombre() + " -> " + r.visita().estado());
        } finally {
            ctx.authService().logout();
        }
        System.exit(0);
    }
}
