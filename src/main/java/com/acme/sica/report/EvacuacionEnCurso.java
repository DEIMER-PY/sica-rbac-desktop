package com.acme.sica.report;

import java.time.LocalDateTime;

/**
 * Evacuación iniciada y aún no finalizada, tal como consta en la bitácora.
 *
 * @param inicio      momento en que se dio la alarma
 * @param simulacro   true si es un simulacro (ejercicio), false si es real
 * @param iniciadaPor nombre de quien la inició
 */
public record EvacuacionEnCurso(LocalDateTime inicio, boolean simulacro, String iniciadaPor) {
}
