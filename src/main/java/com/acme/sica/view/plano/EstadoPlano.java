package com.acme.sica.view.plano;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Visita;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fotografía inmutable de la ocupación del complejo, lista para dibujarse en el plano.
 * Es lógica pura (sin JavaFX): agrupa a las personas dentro y las solicitudes pendientes por edificio.
 */
public record EstadoPlano(List<Empresa> empresas,
                          Map<Integer, List<Visita>> dentroPorEmpresa,
                          Map<Integer, Long> pendientesPorEmpresa,
                          List<Visita> dentroSinEmpresa) {

    public static final EstadoPlano VACIO = new EstadoPlano(List.of(), Map.of(), Map.of(), List.of());

    public static EstadoPlano de(List<Empresa> empresas, List<Visita> dentro, List<Visita> pendientes) {
        List<Empresa> ordenadas = empresas.stream().sorted(Comparator.comparing(Empresa::id)).toList();
        Set<Integer> ids = ordenadas.stream().map(Empresa::id).collect(Collectors.toSet());
        Map<Integer, List<Visita>> porEmpresa = dentro.stream()
                .filter(v -> ids.contains(v.empresaDestinoId()))
                .collect(Collectors.groupingBy(Visita::empresaDestinoId));
        Map<Integer, Long> pend = pendientes.stream()
                .map(Visita::empresaDestinoId)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()));
        List<Visita> sinEmpresa = dentro.stream().filter(v -> !ids.contains(v.empresaDestinoId())).toList();
        return new EstadoPlano(ordenadas, Map.copyOf(porEmpresa), Map.copyOf(pend), sinEmpresa);
    }

    public List<Visita> dentro(Integer empresaId) {
        return dentroPorEmpresa.getOrDefault(empresaId, List.of());
    }

    public long pendientes(Integer empresaId) {
        return pendientesPorEmpresa.getOrDefault(empresaId, 0L);
    }

    public int totalDentro() {
        return dentroPorEmpresa.values().stream().mapToInt(List::size).sum() + dentroSinEmpresa.size();
    }

    public long totalPendientes() {
        return pendientesPorEmpresa.values().stream().mapToLong(Long::longValue).sum();
    }

    /** Visitas que están dentro ahora y no estaban en {@code anterior}: se animan desde la portería. */
    public List<Visita> llegadasDesde(EstadoPlano anterior) {
        Set<Integer> antes = anterior.idsDentro();
        return todasDentro().stream().filter(v -> !antes.contains(v.id())).toList();
    }

    /** Visitas que estaban dentro en {@code anterior} y ya no: se animan hacia la portería. */
    public List<Visita> salidasDesde(EstadoPlano anterior) {
        Set<Integer> ahora = idsDentro();
        return anterior.todasDentro().stream().filter(v -> !ahora.contains(v.id())).toList();
    }

    /** Código de señalética del edificio: A, B, C… según su posición. */
    public static String codigo(int indice) {
        return indice < 26 ? String.valueOf((char) ('A' + indice)) : "E" + (indice + 1);
    }

    /** Descripción para lectores de pantalla. */
    public String describir(Empresa e) {
        int n = dentro(e.id()).size();
        long p = pendientes(e.id());
        return e.nombre() + ": " + (n == 1 ? "1 persona dentro" : n + " personas dentro")
                + (p == 0 ? "" : p == 1 ? ", 1 solicitud pendiente" : ", " + p + " solicitudes pendientes");
    }

    private List<Visita> todasDentro() {
        return java.util.stream.Stream.concat(dentroPorEmpresa.values().stream().flatMap(List::stream), dentroSinEmpresa.stream())
                .toList();
    }

    private Set<Integer> idsDentro() {
        return todasDentro().stream().map(Visita::id).collect(Collectors.toSet());
    }
}
