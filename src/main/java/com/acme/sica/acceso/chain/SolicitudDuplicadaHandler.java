package com.acme.sica.acceso.chain;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.repository.VisitaRepository;

/** Eslabón 3: evita crear una segunda solicitud mientras otra sigue pendiente de aprobación. */
public class SolicitudDuplicadaHandler extends IngresoHandler {

    private final VisitaRepository visitas;

    public SolicitudDuplicadaHandler(VisitaRepository visitas) {
        this.visitas = visitas;
    }

    @Override
    protected void manejar(ContextoIngreso ctx) {
        visitas.findPendienteByPersona(ctx.persona().id()).ifPresent(p -> {
            throw new BusinessException("Ya existe una solicitud pendiente (#" + p.id() + ") para "
                    + ctx.persona().nombre() + ". Espere la respuesta de " + p.empresaDestinoNombre() + ".");
        });
    }
}
