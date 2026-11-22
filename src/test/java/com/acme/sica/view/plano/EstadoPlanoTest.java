package com.acme.sica.view.plano;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EstadoPlanoTest {

    private static final List<Empresa> EMPRESAS = List.of(new Empresa(2, "Andina", null), new Empresa(1, "NovaTech", null));

    private static Visita visita(int id, Integer empresaId, EstadoVisita estado) {
        return Visita.builder().id(id).personaId(id).estado(estado).empresaDestino(empresaId, null).build();
    }

    @Test
    void agrupa_por_edificio_y_ordena_las_empresas_por_id() {
        EstadoPlano e = EstadoPlano.de(EMPRESAS,
                List.of(visita(1, 1, EstadoVisita.DENTRO), visita(2, 1, EstadoVisita.DENTRO), visita(3, 9, EstadoVisita.DENTRO)),
                List.of(visita(4, 2, EstadoVisita.PENDIENTE)));

        assertEquals(List.of(1, 2), e.empresas().stream().map(Empresa::id).toList());
        assertEquals(2, e.dentro(1).size());
        assertEquals(1, e.dentroSinEmpresa().size());
        assertEquals(3, e.totalDentro());
        assertEquals(1, e.pendientes(2));
        assertEquals("Andina: 0 personas dentro, 1 solicitud pendiente", e.describir(EMPRESAS.get(0)));
    }

    @Test
    void detecta_llegadas_y_salidas_entre_dos_fotografias() {
        EstadoPlano antes = EstadoPlano.de(EMPRESAS, List.of(visita(1, 1, EstadoVisita.DENTRO), visita(2, 2, EstadoVisita.DENTRO)), List.of());
        EstadoPlano ahora = EstadoPlano.de(EMPRESAS, List.of(visita(2, 2, EstadoVisita.DENTRO), visita(3, 1, EstadoVisita.DENTRO)), List.of());

        assertEquals(List.of(3), ahora.llegadasDesde(antes).stream().map(Visita::id).toList());
        assertEquals(List.of(1), ahora.salidasDesde(antes).stream().map(Visita::id).toList());
        assertEquals("C", EstadoPlano.codigo(2));
    }
}
