package com.acme.sica.gateway;

import com.acme.sica.config.AppConfig;
import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.events.EventBus;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.time.Clock;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

/**
 * Proceso independiente del portal móvil. Reutiliza el mismo núcleo (servicios, RBAC, bitácora) que la app de
 * escritorio, cambiando solo el adaptador de entrada. Inicia sesión con una identidad técnica de mínimo privilegio.
 *
 * <pre>java -cp sica-rbac-desktop.jar com.acme.sica.gateway.GatewayApp</pre>
 */
public final class GatewayApp {

    private GatewayApp() {
    }

    public static void main(String[] args) throws Exception {
        AppConfig cfg = AppConfig.get();
        int puerto = cfg.intValue("sica.gateway.port", 8088);
        String url = urlPublica(cfg);

        AppContext ctx = new AppContext(DataSourceProvider.get());
        ctx.authService().login(cfg.value("sica.gateway.user", "kiosco@acme.com"),
                cfg.value("sica.gateway.password", "Kiosco2026*"));
        ctx.eventPoller().start();

        PortalMovil portal = new PortalMovil(ctx.accesoService(), ctx.personaService(), ctx.empresaService());
        GatewayServer server = new GatewayServer(portal, EventBus.get(), puerto, url, Clock.systemDefaultZone());
        server.start();

        CountDownLatch fin = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.close();
            ctx.eventPoller().close();
            ctx.authService().logout();
            DataSourceProvider.shutdown();
            fin.countDown();
        }, "gateway-shutdown"));

        System.out.println("""

                ==========================================================
                  SICA - Portal movil de autoservicio en ejecucion
                  Celulares (registro):  %s
                  Proyector: abra SICA (JavaFX) > Proyeccion en vivo
                  Ctrl+C para detener
                ==========================================================
                """.formatted(url));
        fin.await();
    }

    /**
     * URL que se codifica en el QR: la configurada ({@code sica.gateway.public-url}, p. ej. un túnel de Cloudflare)
     * o la IP de la red local. La usa también la pantalla de proyección JavaFX.
     */
    public static String urlPublica(AppConfig cfg) {
        String url = cfg.value("sica.gateway.public-url", "");
        return url.isBlank() ? "http://" + ipLocal() + ":" + cfg.intValue("sica.gateway.port", 8088) : url;
    }

    /** Primera IPv4 privada de una interfaz física activa (la que ven los celulares en la misma WiFi). */
    static String ipLocal() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String nombre = (ni.getDisplayName() + " " + ni.getName()).toLowerCase(Locale.ROOT);
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()
                        || nombre.matches(".*(vethernet|virtualbox|vmware|docker|wsl|hyper-v|loopback|tailscale).*")) {
                    continue;
                }
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {
            // se usa localhost
        }
        return "localhost";
    }
}
