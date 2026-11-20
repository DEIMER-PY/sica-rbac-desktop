package com.acme.sica.gateway;

import com.acme.sica.events.AuditActions;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import com.acme.sica.util.Json;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pruebas del adaptador HTTP con un servidor real en un puerto libre y el núcleo simulado. */
class GatewayServerTest {

    private PortalMovil portal;
    private GatewayServer server;
    private HttpClient http;
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        portal = mock(PortalMovil.class);
        server = new GatewayServer(portal, EventBus.get(), 0, "http://test.local", Clock.systemUTC());
        server.start();
        base = "http://localhost:" + server.puerto();
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String form) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + "/api/solicitudes"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static Visita visita(EstadoVisita e) {
        return Visita.builder().id(99).personaId(1).personaNombre("Ana Ruiz").empresaDestino(1, "NovaTech").estado(e).build();
    }

    @Test
    void sirve_paginas_con_cabeceras_de_seguridad() throws Exception {
        HttpResponse<String> r = get("/");
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("Solicitud de ingreso"));
        assertTrue(r.headers().firstValue("Content-Security-Policy").isPresent());
        assertEquals("nosniff", r.headers().firstValue("X-Content-Type-Options").orElse(""));
        assertEquals(204, get("/favicon.ico").statusCode());
        assertEquals(404, get("/no-existe").statusCode());
    }

    @Test
    void lista_empresas_en_json() throws Exception {
        when(portal.empresas()).thenReturn(List.of(new Empresa(1, "NovaTech \"Labs\"", "Laura")));
        HttpResponse<String> r = get("/api/empresas");
        assertEquals("[{\"id\":1,\"nombre\":\"NovaTech \\\"Labs\\\"\"}]", r.body());
    }

    @Test
    void solicitud_valida_devuelve_ticket_y_error_de_negocio_es_422() throws Exception {
        when(portal.solicitar(eq("Ana Ruiz"), eq("123456"), eq(1), anyString()))
                .thenReturn(new PortalMovil.Seguimiento(99, "Ana Ruiz", "NovaTech", EstadoVisita.PENDIENTE, true));
        HttpResponse<String> ok = post("nombre=Ana+Ruiz&documento=123456&empresa=1&motivo=Entrevista");
        assertEquals(201, ok.statusCode());
        assertTrue(Json.extract(ok.body(), "ticket").orElse("").length() >= 20);

        when(portal.solicitar(any(), eq("999"), anyInt(), anyString())).thenThrow(new BusinessException("Documento inválido"));
        HttpResponse<String> mal = post("nombre=X&documento=999&empresa=1&motivo=x");
        assertEquals(422, mal.statusCode());
        assertEquals("Documento inválido", Json.extract(mal.body(), "error").orElse(""));
    }

    @Test
    void campo_trampa_y_limite_por_ip() throws Exception {
        assertEquals(400, post("nombre=Bot&documento=12345&empresa=1&motivo=x&sitio_web=spam").statusCode());
        when(portal.solicitar(any(), any(), any(), any()))
                .thenReturn(new PortalMovil.Seguimiento(1, "A", "B", EstadoVisita.PENDIENTE, true));
        int ultimo = 0;
        for (int i = 0; i < 5; i++) {
            ultimo = post("nombre=A&documento=12345&empresa=1&motivo=x").statusCode();
        }
        assertEquals(429, ultimo);   // 4 permitidas por minuto (la trampa también contó)
    }

    @Test
    void seguimiento_en_vivo_recibe_la_aprobacion_por_sse() throws Exception {
        when(portal.solicitar(any(), any(), any(), any()))
                .thenReturn(new PortalMovil.Seguimiento(99, "Ana Ruiz", "NovaTech", EstadoVisita.PENDIENTE, true));
        when(portal.visita(99)).thenReturn(Optional.of(visita(EstadoVisita.PENDIENTE)));
        String ticket = Json.extract(post("nombre=Ana&documento=123456&empresa=1&motivo=x").body(), "ticket").orElseThrow();

        CompletableFuture<HttpResponse<Stream<String>>> sse = http.sendAsync(
                HttpRequest.newBuilder(URI.create(base + "/api/seguimiento?ticket=" + ticket)).build(),
                HttpResponse.BodyHandlers.ofLines());
        Iterator<String> lineas = sse.get(5, TimeUnit.SECONDS).body().iterator();
        assertTrue(siguienteEstado(lineas).contains("\"PENDIENTE\""));

        // La funcionaria aprueba desde la app de escritorio: el evento llega por el bus (poller de la bitácora)
        when(portal.visita(99)).thenReturn(Optional.of(visita(EstadoVisita.APROBADO)));
        EventBus.get().publish(new DomainEvent(1, AuditActions.APROBACION_VISITA, 4, "visitas", 99,
                "{\"persona\":\"Ana Ruiz\"}", LocalDateTime.now()));
        assertTrue(siguienteEstado(lineas).contains("\"APROBADO\""));
    }

    @Test
    void ticket_desconocido_es_404() throws Exception {
        assertEquals(404, get("/api/seguimiento?ticket=inventado").statusCode());
    }

    private static String siguienteEstado(Iterator<String> lineas) {
        boolean esEstado = false;
        while (lineas.hasNext()) {
            String l = lineas.next();
            if (l.equals("event: estado")) {
                esEstado = true;
            } else if (esEstado && l.startsWith("data: ")) {
                return l;
            }
        }
        throw new AssertionError("No llegó el evento de estado");
    }
}
