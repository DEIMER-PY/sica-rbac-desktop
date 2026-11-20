package com.acme.sica.acceso;

/**
 * Datos que el guarda captura en portería.
 *
 * @param personaId        persona ya registrada
 * @param sinDocumento     el trabajador olvidó su carnet (activa el flujo 3)
 * @param empresaDestinoId empresa a visitar (obligatoria para invitados no anunciados)
 * @param vehiculoPlaca    placa opcional
 * @param motivo           motivo de la visita
 */
public record SolicitudIngreso(Integer personaId,
                               boolean sinDocumento,
                               Integer empresaDestinoId,
                               String vehiculoPlaca,
                               String motivo) {
}
