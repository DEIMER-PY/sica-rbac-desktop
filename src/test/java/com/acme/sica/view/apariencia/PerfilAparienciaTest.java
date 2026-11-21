package com.acme.sica.view.apariencia;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfilAparienciaTest {

    @Test
    void sobreviveAlIdaYVueltaPorMapa() {
        PerfilApariencia p = PerfilApariencia.predefinidos().get(1).conNombre("Mío").conTexto(17)
                .conDensidad(PerfilApariencia.Densidad.COMPACTA).conEsquinas(PerfilApariencia.Esquinas.RECTAS)
                .conMovimientoReducido(true);
        assertEquals(p, PerfilApariencia.deMapa(p.aMapa()));
    }

    @Test
    void toleraValoresInvalidosOAusentes() {
        Map<String, String> m = new HashMap<>();
        m.put("nombre", "Viejo");
        m.put("oscuro", "dia");          // un tema claro no vale como oscuro
        m.put("acento", "fucsia");       // no existe
        m.put("texto", "99");            // fuera de rango
        m.put("densidad", "apretada");
        PerfilApariencia p = PerfilApariencia.deMapa(m);
        assertEquals(TemaBase.NOCHE, p.oscuro());
        assertEquals(Acento.SENAL, p.acento());
        assertEquals(PerfilApariencia.TEXTO_MAX, p.texto());
        assertEquals(PerfilApariencia.Densidad.COMODA, p.densidad());
    }

    @Test
    void elegirUnTemaCambiaAlModoDeEseTema() {
        PerfilApariencia p = PerfilApariencia.porDefecto();
        PerfilApariencia claro = p.conTema(TemaBase.YARU_CLARO);
        assertFalse(claro.modoOscuro());
        assertEquals(TemaBase.YARU_CLARO, claro.claro());
        assertEquals(p.oscuro(), claro.oscuro());
        assertEquals(TemaBase.YARU_CLARO, claro.temaActivo());
    }

    @Test
    void losPerfilesDeSerieTienenNombresUnicos() {
        List<PerfilApariencia> serie = PerfilApariencia.predefinidos();
        Set<String> nombres = serie.stream().map(PerfilApariencia::nombre).collect(Collectors.toSet());
        assertEquals(serie.size(), nombres.size());
        assertTrue(serie.stream().allMatch(PerfilApariencia::predefinido));
    }

    @Test
    void cadaTemaTieneSuHojaYCadaAcentoSusDosVariantes() throws IOException {
        for (TemaBase t : TemaBase.values()) {
            assertNotNull(getClass().getResource(t.hoja()), t.hoja());
        }
        String acentos;
        try (InputStream in = getClass().getResourceAsStream("/css/acentos.css")) {
            assertNotNull(in);
            acentos = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (Acento a : Acento.values()) {
            assertTrue(acentos.contains(".dark." + a.claseCss() + " {"), a.name() + " oscuro");
            assertTrue(acentos.contains(".light." + a.claseCss() + " {"), a.name() + " claro");
        }
    }
}
