package com.acme.sica.report;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Series diarias de los últimos 7 días y su comparación con los 7 anteriores, calculadas con Streams
 * sobre las visitas de 14 días. Alimentan los mini gráficos y el anillo de la pantalla de inicio.
 *
 * @param visitasPorDia       visitas de cada uno de los últimos 7 días (el último es hoy)
 * @param olvidadasPorDia     salidas olvidadas cerradas por el sistema, por día
 * @param solicitudesPorDia   solicitudes de ingreso (aprobadas, rechazadas o pendientes), por día
 * @param variacionVisitas    % de cambio de visitas frente a la semana anterior; {@code null} si no hay base
 * @param tasaAprobacion      aprobadas / solicitudes resueltas en 7 días (0..1); negativo si no hubo solicitudes
 */
public record IndicadoresSemana(List<Long> visitasPorDia,
                                List<Long> olvidadasPorDia,
                                List<Long> solicitudesPorDia,
                                Double variacionVisitas,
                                double tasaAprobacion) {

    public static IndicadoresSemana de(List<Visita> visitas, LocalDate hoy) {
        LocalDate inicio = hoy.minusDays(6);
        LocalDate inicioAnterior = hoy.minusDays(13);
        Map<LocalDate, List<Visita>> porDia = visitas.stream()
                .filter(v -> fecha(v) != null)
                .collect(Collectors.groupingBy(v -> fecha(v).toLocalDate()));

        List<Long> serie = serie(porDia, inicio, v -> true);
        List<Long> olvidadas = serie(porDia, inicio, v -> v.estado() == EstadoVisita.CERRADA_SISTEMA);
        List<Long> solicitudes = serie(porDia, inicio, IndicadoresSemana::esSolicitud);

        long semana = serie.stream().mapToLong(Long::longValue).sum();
        long anterior = IntStream.range(0, 7).mapToObj(inicioAnterior::plusDays)
                .mapToLong(d -> porDia.getOrDefault(d, List.of()).size()).sum();
        Double variacion = anterior == 0 ? null : (semana - anterior) * 100.0 / anterior;

        List<Visita> recientes = visitas.stream().filter(v -> fecha(v) != null && !fecha(v).toLocalDate().isBefore(inicio)).toList();
        long rechazadas = recientes.stream().filter(v -> v.estado() == EstadoVisita.RECHAZADO).count();
        long aprobadas = recientes.stream().filter(v -> v.aprobadaPorId() != null && v.estado() != EstadoVisita.RECHAZADO).count();
        double tasa = aprobadas + rechazadas == 0 ? -1 : (double) aprobadas / (aprobadas + rechazadas);

        return new IndicadoresSemana(serie, olvidadas, solicitudes, variacion, tasa);
    }

    private static List<Long> serie(Map<LocalDate, List<Visita>> porDia, LocalDate inicio, Predicate<Visita> filtro) {
        return IntStream.range(0, 7).mapToObj(inicio::plusDays)
                .map(d -> porDia.getOrDefault(d, List.of()).stream().filter(filtro).count())
                .toList();
    }

    /** Una visita fue una solicitud si pasó por aprobación: tiene quién la resolvió o sigue pendiente. */
    private static boolean esSolicitud(Visita v) {
        return v.aprobadaPorId() != null || v.estado() == EstadoVisita.RECHAZADO
                || v.estado() == EstadoVisita.PENDIENTE || v.estado() == EstadoVisita.PENDIENTE_OLVIDO;
    }

    /** Incidentes por día de los últimos 7 días. */
    public static List<Long> porDia(List<LocalDateTime> fechas, LocalDate hoy) {
        Map<LocalDate, Long> conteo = fechas.stream().filter(Objects::nonNull)
                .collect(Collectors.groupingBy(LocalDateTime::toLocalDate, Collectors.counting()));
        return IntStream.range(0, 7).mapToObj(hoy.minusDays(6)::plusDays).map(d -> conteo.getOrDefault(d, 0L)).toList();
    }

    /** Fecha de referencia de la visita: entrada real, o la programada/creación si aún no entra. */
    private static LocalDateTime fecha(Visita v) {
        if (v.fechaEntrada() != null) {
            return v.fechaEntrada();
        }
        return v.fechaProgramada() != null ? v.fechaProgramada() : v.creadoEn();
    }
}
