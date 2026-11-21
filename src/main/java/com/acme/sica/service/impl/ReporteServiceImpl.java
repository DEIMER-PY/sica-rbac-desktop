package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.AuditoriaRepository;
import com.acme.sica.repository.IncidenteRepository;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.report.ResumenOperativo;
import com.acme.sica.report.TablaReporte;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.ReporteService;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Reportes construidos con lambdas y la API Stream (agrupaciones, conteos y promedios en memoria). */
public class ReporteServiceImpl implements ReporteService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final VisitaRepository visitas;
    private final IncidenteRepository incidentes;
    private final AuditoriaRepository auditoria;
    private final SessionContext session;

    public ReporteServiceImpl(VisitaRepository visitas, IncidenteRepository incidentes,
                              AuditoriaRepository auditoria, SessionContext session) {
        this.visitas = visitas;
        this.incidentes = incidentes;
        this.auditoria = auditoria;
        this.session = session;
    }

    @Override
    public ResumenOperativo resumen(LocalDateTime desde, LocalDateTime hasta) {
        List<Visita> lista = visitas.findBetween(desde, hasta);

        Map<String, Long> porEstado = lista.stream()
                .collect(Collectors.groupingBy(v -> v.estado().toString(), TreeMap::new, Collectors.counting()));
        Map<String, Long> porEmpresa = lista.stream()
                .collect(Collectors.groupingBy(v -> Optional.ofNullable(v.empresaDestinoNombre()).orElse("Sin empresa"),
                        TreeMap::new, Collectors.counting()));
        Map<Integer, Long> porHora = lista.stream()
                .map(Visita::fechaEntrada)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(LocalDateTime::getHour, TreeMap::new, Collectors.counting()));
        double permanencia = lista.stream()
                .filter(v -> v.fechaEntrada() != null && v.fechaSalida() != null)
                .mapToLong(v -> Duration.between(v.fechaEntrada(), v.fechaSalida()).toMinutes())
                .average()
                .orElse(0);
        long incidentesPeriodo = incidentes.findAll().stream()
                .filter(i -> !i.fecha().isBefore(desde) && !i.fecha().isAfter(hasta))
                .count();

        return new ResumenOperativo(
                lista.size(),
                visitas.findByEstado(EstadoVisita.DENTRO).size(),
                visitas.findPendientes(null).size(),
                lista.stream().filter(v -> v.estado() == EstadoVisita.CERRADA_SISTEMA).count(),
                incidentesPeriodo,
                permanencia,
                porEstado, porEmpresa, porHora);
    }

    @Override
    public TablaReporte reporteVisitas(LocalDateTime desde, LocalDateTime hasta) {
        return tabla("Reporte de visitas", "Del " + desde.format(FMT) + " al " + hasta.format(FMT),
                List.of("#", "Persona", "Documento", "Tipo", "Empresa", "Estado", "Entrada", "Salida", "Placa", "Aprobó"),
                visitas.findBetween(desde, hasta).stream().map(v -> List.of(
                        str(v.id()), v.personaNombre(), v.personaDocumento(), str(v.tipoPersona()),
                        str(v.empresaDestinoNombre()), v.estado().toString(), fecha(v.fechaEntrada()),
                        fecha(v.fechaSalida()), str(v.vehiculoPlaca()), str(v.aprobadaPorNombre()))));
    }

    @Override
    public TablaReporte reporteIncidentes() {
        return tabla("Reporte de incidentes", null,
                List.of("#", "Fecha", "Visita", "Persona", "Reportado por", "Descripción"),
                incidentes.findAll().stream().map(i -> List.of(
                        str(i.id()), fecha(i.fecha()), str(i.visitaId()), str(i.personaNombre()),
                        str(i.reportadoPorNombre()), i.descripcion())));
    }

    @Override
    public TablaReporte reporteBitacora(LocalDateTime desde, LocalDateTime hasta) {
        return tabla("Bitácora de auditoría", "Del " + desde.format(FMT) + " al " + hasta.format(FMT),
                List.of("#", "Fecha/hora", "Usuario", "Acción", "Tabla", "Registro", "Detalles"),
                auditoria.findBetween(desde, hasta, 5000).stream().map(a -> List.of(
                        str(a.id()), fecha(a.fechaHora()), str(a.usuarioNombre()), a.accion(),
                        str(a.tabla()), str(a.registroId()), str(a.detalles()))));
    }

    @Override
    public TablaReporte reporteEvacuacion(java.util.Collection<Integer> visitasASalvo) {
        LocalDateTime ahora = LocalDateTime.now();
        java.util.Set<Integer> aSalvo = new java.util.HashSet<>(visitasASalvo);
        List<Visita> dentro = visitas.findByEstado(EstadoVisita.DENTRO);
        long faltan = dentro.stream().filter(v -> !aSalvo.contains(v.id())).count();
        return tabla("PASE DE LISTA DE EVACUACIÓN", faltan + " por confirmar de " + dentro.size() + " personas dentro",
                List.of("Pase de lista", "Persona", "Documento", "Tipo", "Empresa", "Entrada", "Tiempo dentro"),
                dentro.stream()
                        .sorted(java.util.Comparator.<Visita, Boolean>comparing(v -> aSalvo.contains(v.id()))
                                .thenComparing(v -> str(v.empresaDestinoNombre()))
                                .thenComparing(v -> str(v.personaNombre())))
                        .map(v -> List.of(aSalvo.contains(v.id()) ? "A salvo" : "POR CONFIRMAR", v.personaNombre(),
                                v.personaDocumento(), str(v.tipoPersona()), str(v.empresaDestinoNombre()),
                                fecha(v.fechaEntrada()), duracion(v.fechaEntrada(), ahora))));
    }

    @Override
    public int iniciarEvacuacion(boolean simulacro) {
        if (evacuacionEnCurso().isPresent()) {
            throw new BusinessException("Ya hay una evacuación en curso. Finalícela antes de iniciar otra.");
        }
        return visitas.findByEstado(EstadoVisita.DENTRO).size();
    }

    @Override
    public int finalizarEvacuacion(boolean simulacro, int personasASalvo, int personasSinConfirmar, long duracionSegundos) {
        if (evacuacionEnCurso().isEmpty()) {
            throw new BusinessException("No hay ninguna evacuación en curso: ya fue finalizada desde otro puesto.");
        }
        return personasSinConfirmar;
    }

    @Override
    public Optional<com.acme.sica.report.EvacuacionEnCurso> evacuacionEnCurso() {
        return auditoria.ultimaDe(com.acme.sica.events.AuditActions.EVACUACION_INICIADA,
                        com.acme.sica.events.AuditActions.EVACUACION_FINALIZADA)
                .filter(r -> com.acme.sica.events.AuditActions.EVACUACION_INICIADA.equals(r.accion()))
                // una alarma olvidada no debe quedar activa para siempre
                .filter(r -> r.fechaHora() != null && r.fechaHora().isAfter(LocalDateTime.now().minusHours(12)))
                .map(r -> new com.acme.sica.report.EvacuacionEnCurso(r.fechaHora(),
                        com.acme.sica.util.Json.extract(r.detalles(), "simulacro").map(Boolean::parseBoolean).orElse(false),
                        r.usuarioNombre()));
    }

    @Override
    public TablaReporte reporteEvacuacion() {
        LocalDateTime ahora = LocalDateTime.now();
        List<Visita> dentro = visitas.findByEstado(EstadoVisita.DENTRO);
        return tabla("LISTADO DE EVACUACIÓN", dentro.size() + " personas dentro del complejo",
                List.of("Persona", "Documento", "Tipo", "Empresa", "Entrada", "Tiempo dentro", "Placa"),
                dentro.stream()
                        .sorted((a, b) -> str(a.empresaDestinoNombre()).compareTo(str(b.empresaDestinoNombre())))
                        .map(v -> List.of(v.personaNombre(), v.personaDocumento(), str(v.tipoPersona()),
                                str(v.empresaDestinoNombre()), fecha(v.fechaEntrada()),
                                duracion(v.fechaEntrada(), ahora), str(v.vehiculoPlaca()))));
    }

    @Override
    public Path exportar(TablaReporte reporte, ReportExporter formato, Path destino) {
        try {
            formato.exportar(reporte, destino);
            return destino;
        } catch (IOException e) {
            throw new BusinessException("No se pudo exportar el reporte: " + e.getMessage());
        }
    }

    private TablaReporte tabla(String titulo, String subtitulo, List<String> columnas, Stream<List<String>> filas) {
        String autor = session.usuario().map(Usuario::nombre).orElse("Sistema");
        return new TablaReporte(titulo, subtitulo, columnas, filas.toList(), LocalDateTime.now(), autor);
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String fecha(LocalDateTime t) {
        return t == null ? "" : t.format(FMT);
    }

    private static String duracion(LocalDateTime desde, LocalDateTime hasta) {
        if (desde == null) {
            return "";
        }
        Duration d = Duration.between(desde, hasta);
        return d.toHours() + " h " + d.toMinutesPart() + " min";
    }
}
