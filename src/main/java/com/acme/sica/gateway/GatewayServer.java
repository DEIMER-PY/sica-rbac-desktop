package com.acme.sica.gateway;

import com.acme.sica.events.ActividadPublica;
import com.acme.sica.events.DomainEvent;
import com.acme.sica.events.EventBus;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import com.acme.sica.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Adaptador de entrada HTTP (arquitectura hexagonal), <b>opcional</b>: expone el formulario móvil de autoservicio
 * usando solo el JDK ({@code com.sun.net.httpserver}) y virtual threads de Java 21. La pantalla de proyección
 * (QR + actividad en vivo) es JavaFX: {@code controller.ProyeccionController}.
 * <ul>
 *   <li>{@code GET  /}                         página móvil de solicitud de ingreso</li>
 *   <li>{@code GET  /api/empresas}             empresas del complejo</li>
 *   <li>{@code POST /api/solicitudes}          crea la solicitud y devuelve un ticket de seguimiento</li>
 *   <li>{@code GET  /api/seguimiento?ticket=}  Server-Sent Events con el estado de la solicitud</li>
 * </ul>
 */
public class GatewayServer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(GatewayServer.class);
    private static final Set<EstadoVisita> FINALES = EnumSet.of(EstadoVisita.DENTRO, EstadoVisita.RECHAZADO,
            EstadoVisita.EXPIRADO, EstadoVisita.FUERA, EstadoVisita.CERRADA_SISTEMA);

    private final PortalMovil portal;
    private final EventBus bus;
    private final int puerto;
    private final String urlPublica;
    private final RateLimiter limitador;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Integer> tickets = new ConcurrentHashMap<>();
    private final Map<Integer, List<SseCanal>> seguidores = new ConcurrentHashMap<>();
    private final ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService latidos = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-latidos");
        t.setDaemon(true);
        return t;
    });
    private HttpServer server;
    private EventBus.Subscription suscripcion;

    public GatewayServer(PortalMovil portal, EventBus bus, int puerto, String urlPublica, Clock reloj) {
        this.portal = portal;
        this.bus = bus;
        this.puerto = puerto;
        this.urlPublica = urlPublica;
        this.limitador = new RateLimiter(4, 60_000, reloj);   // 4 solicitudes por minuto por IP
    }

    public synchronized void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(puerto), 64);
        server.setExecutor(hilos);
        server.createContext("/", ex -> seguro(ex, this::paginas));
        server.createContext("/api/empresas", ex -> seguro(ex, this::empresas));
        server.createContext("/api/solicitudes", ex -> seguro(ex, this::solicitar));
        server.createContext("/api/seguimiento", ex -> seguro(ex, this::seguimiento));
        server.createContext("/api/salud", ex -> seguro(ex, e -> Http.json(e, 200, Json.obj().put("ok", true).toString())));
        suscripcion = bus.subscribe(e -> ActividadPublica.PUBLICABLES.contains(e.accion()) && e.registroId() != null
                && seguidores.containsKey(e.registroId()), e -> hilos.submit(() -> alEvento(e)));
        latidos.scheduleAtFixedRate(this::latir, 15, 15, TimeUnit.SECONDS);
        server.start();
        LOG.info("Portal móvil escuchando en el puerto {} · URL pública {}", puerto(), urlPublica);
    }

    public int puerto() {
        return server == null ? puerto : server.getAddress().getPort();
    }

    @FunctionalInterface
    private interface Manejador {
        void manejar(HttpExchange ex) throws IOException;
    }

    /** Ningún error interno llega al navegador con detalles técnicos. */
    private void seguro(HttpExchange ex, Manejador m) {
        try {
            m.manejar(ex);
        } catch (Exception e) {
            LOG.warn("Error atendiendo {} {}: {}", ex.getRequestMethod(), ex.getRequestURI().getPath(), e.toString());
            try {
                Http.json(ex, 500, error("Ocurrió un error inesperado. Intente de nuevo."));
            } catch (IOException ignored) {
                ex.close();
            }
        }
    }

    // ---------------------------------------------------------------- páginas

    private void paginas(HttpExchange ex) throws IOException {
        String ruta = ex.getRequestURI().getPath();
        switch (ruta) {
            case "/", "/index.html" -> recurso(ex, "/web/registro.html");
            case "/favicon.ico" -> Http.enviar(ex, 204, "text/plain", new byte[0]);
            default -> Http.enviar(ex, 404, "text/plain; charset=utf-8", "No encontrado".getBytes());
        }
    }

    private void recurso(HttpExchange ex, String path) throws IOException {
        try (InputStream in = GatewayServer.class.getResourceAsStream(path)) {
            if (in == null) {
                Http.enviar(ex, 404, "text/plain; charset=utf-8", "No encontrado".getBytes());
                return;
            }
            Http.enviar(ex, 200, Http.HTML, in.readAllBytes());
        }
    }

    // ---------------------------------------------------------------- API

    private void empresas(HttpExchange ex) throws IOException {
        String json = Json.array(portal.empresas().stream()
                .map(e -> Json.obj().put("id", e.id()).put("nombre", e.nombre())).toList());
        Http.json(ex, 200, json);
    }

    private void solicitar(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            Http.json(ex, 405, error("Método no permitido."));
            return;
        }
        if (!limitador.permitir(Http.ip(ex))) {
            Http.json(ex, 429, error("Demasiadas solicitudes desde este dispositivo. Espere un minuto."));
            return;
        }
        Map<String, String> f;
        try {
            f = Http.formulario(ex);
        } catch (IllegalArgumentException e) {
            Http.json(ex, 413, error("La solicitud es demasiado grande."));
            return;
        }
        if (!f.getOrDefault("sitio_web", "").isEmpty()) {   // campo trampa: solo lo llenan los bots
            Http.json(ex, 400, error("Solicitud inválida."));
            return;
        }
        try {
            Integer empresaId = f.get("empresa") == null || f.get("empresa").isBlank() ? null : Integer.valueOf(f.get("empresa"));
            PortalMovil.Seguimiento s = portal.solicitar(f.get("nombre"), f.get("documento"), empresaId, f.get("motivo"));
            String ticket = nuevoTicket();
            tickets.put(ticket, s.visitaId());
            Http.json(ex, s.nueva() ? 201 : 200, Json.obj()
                    .put("ticket", ticket)
                    .put("visita", s.visitaId())
                    .put("persona", s.persona())
                    .put("empresa", s.empresa())
                    .put("estado", s.estado().name())
                    .put("etiqueta", s.estado().toString())
                    .put("nueva", s.nueva()).toString());
        } catch (NumberFormatException e) {
            Http.json(ex, 400, error("Empresa inválida."));
        } catch (BusinessException e) {   // reglas de negocio: el mensaje es apto para el usuario
            Http.json(ex, 422, error(e.getMessage()));
        }
    }

    private String nuevoTicket() {
        byte[] b = new byte[18];
        random.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private void seguimiento(HttpExchange ex) throws IOException {
        Integer visitaId = tickets.get(Http.query(ex).getOrDefault("ticket", ""));
        if (visitaId == null) {
            Http.json(ex, 404, error("Seguimiento no encontrado."));
            return;
        }
        SseCanal canal = SseCanal.abrir(ex);
        seguidores.computeIfAbsent(visitaId, k -> new CopyOnWriteArrayList<>()).add(canal);
        enviarEstado(visitaId, List.of(canal), null);   // estado actual por si ya se resolvió
    }

    // ---------------------------------------------------------------- eventos de dominio

    private void alEvento(DomainEvent e) {
        List<SseCanal> canales = seguidores.get(e.registroId());
        if (canales != null) {
            enviarEstado(e.registroId(), canales, e.detalle("observacion").orElse(null));
        }
    }

    private void enviarEstado(Integer visitaId, List<SseCanal> canales, String observacion) {
        Visita v = portal.visita(visitaId).orElse(null);
        if (v == null) {
            return;
        }
        String json = Json.obj()
                .put("visita", v.id())
                .put("estado", v.estado().name())
                .put("etiqueta", v.estado().toString())
                .put("empresa", v.empresaDestinoNombre())
                .put("aprobadaPor", v.aprobadaPorNombre())
                .put("observacion", observacion)
                .toString();
        for (SseCanal c : canales) {
            c.enviar("estado", json);
            if (FINALES.contains(v.estado())) {
                c.cerrar();
            }
        }
        List<SseCanal> lista = seguidores.get(visitaId);
        if (lista != null) {
            lista.removeIf(c -> !c.abierto());
        }
    }

    private void latir() {
        seguidores.values().forEach(l -> l.removeIf(c -> !c.latido()));
        seguidores.values().removeIf(List::isEmpty);
    }

    private static String error(String mensaje) {
        return Json.obj().put("error", mensaje).toString();
    }

    @Override
    public synchronized void close() {
        if (suscripcion != null) {
            suscripcion.close();
        }
        latidos.shutdownNow();
        seguidores.values().forEach(l -> l.forEach(SseCanal::cerrar));
        if (server != null) {
            server.stop(0);
        }
        hilos.shutdownNow();
    }
}
