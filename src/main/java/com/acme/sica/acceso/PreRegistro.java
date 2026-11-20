package com.acme.sica.acceso;

import java.time.LocalDateTime;

/**
 * Datos que un Funcionario captura para pre-registrar a un invitado.
 * Si el documento ya existe se reutiliza la persona; si no, se crea como invitado.
 *
 * @param empresaId empresa anfitriona; si el funcionario tiene empresa asignada, se usa la suya
 */
public record PreRegistro(String nombre,
                          String documento,
                          String urlFoto,
                          Integer empresaId,
                          LocalDateTime fechaProgramada,
                          String motivo,
                          String vehiculoPlaca) {
}
