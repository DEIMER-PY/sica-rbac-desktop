package com.acme.sica.service;

import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.PreRegistro;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Visita;
import com.acme.sica.security.RequiresPermission;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Control de acceso. La auditoría de estos métodos se hace dentro de la misma transacción del cambio
 * (la acción registrada depende del resultado: CHECK_IN, SOLICITUD_INGRESO, CIERRE_SISTEMA...).
 */
public interface AccesoService {

    @RequiresPermission(Permiso.REGISTRAR_VISITA)
    Optional<FichaAcceso> consultarPorDocumento(String documento);

    /** Procesa un ingreso en portería aplicando la cadena de validación y la estrategia del escenario. */
    @RequiresPermission(Permiso.REGISTRAR_VISITA)
    ResultadoIngreso registrarIngreso(SolicitudIngreso solicitud);

    /** Completa el check-in de una solicitud que ya fue aprobada por el funcionario. */
    @RequiresPermission(Permiso.REGISTRAR_VISITA)
    Visita confirmarIngreso(Integer visitaId);

    @RequiresPermission(Permiso.REGISTRAR_SALIDA)
    Visita registrarSalida(Integer visitaId);

    @RequiresPermission(Permiso.PRE_REGISTRAR_VISITA)
    Visita preRegistrar(PreRegistro preRegistro);

    @RequiresPermission(Permiso.APROBAR_VISITA)
    Visita resolverSolicitud(Integer visitaId, boolean aprobar, String observacion);

    /** Pendientes visibles para el usuario: las de su empresa si es funcionario, todas en otro caso. */
    @RequiresPermission(Permiso.VER_VISITAS)
    List<Visita> pendientes();

    @RequiresPermission(Permiso.VER_VISITAS)
    List<Visita> programadas();

    @RequiresPermission(Permiso.VER_VISITAS)
    List<Visita> visitas(LocalDateTime desde, LocalDateTime hasta);

    @RequiresPermission(Permiso.VER_VISITAS)
    Optional<Visita> visita(Integer id);

    /** Personas actualmente dentro del complejo (recuento para evacuación). */
    @RequiresPermission(Permiso.MODO_EVACUACION)
    List<Visita> personasDentro();
}
