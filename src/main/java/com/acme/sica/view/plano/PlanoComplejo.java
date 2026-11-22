package com.acme.sica.view.plano;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Visita;
import com.acme.sica.view.Ui;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PathTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Plano vivo de Zona Acme: un campus con bulevar central que nace en la portería y un edificio por empresa
 * a cada lado. Muestra quién está dentro de cada edificio, hace latir los que tienen solicitudes pendientes,
 * anima cada llegada y salida por la ruta real y, en modo evacuación, traza las rutas al punto de encuentro.
 * <p>
 * Se dibuja en un sistema de coordenadas lógico de {@value #ANCHO}×{@value #ALTO} que se escala al espacio
 * disponible. Todos los colores salen de clases CSS ({@code plano-*}), así respeta los temas y el alto contraste.
 */
public class PlanoComplejo extends Region {

    public static final double ANCHO = 1000;
    public static final double ALTO = 600;

    private static final double BULEVAR_X = 500;
    private static final double PORTERIA_Y = 468;
    private static final double ZONA_SUPERIOR = 44;
    private static final double ZONA_INFERIOR = 424;
    private static final double AVATAR = 26;
    private static final int MAX_AVATARES = 8;
    private static final Point2D ENCUENTRO = new Point2D(852, 486);

    private final Pane lienzo = new Pane();
    private final Pane capaFija = new Pane();
    private final Pane capaEdificios = new Pane();
    private final Pane capaRutas = new Pane();
    private final Pane capaMovil = new Pane();
    private final Scale escala = new Scale(1, 1, 0, 0);
    private final Label contadorPorteria = new Label();
    private final StackPane alertaPorteria;
    private final List<Animation> latidos = new ArrayList<>();
    private final Map<Integer, Node> avataresPorVisita = new HashMap<>();
    private final Map<Integer, Geometria> geometrias = new HashMap<>();
    private final java.util.Set<Integer> enTransito = new java.util.HashSet<>();

    private EstadoPlano estado = EstadoPlano.VACIO;
    private boolean primeraCarga = true;
    private boolean evacuacion;
    private boolean decorativo;
    private boolean anonimo;
    private Integer seleccionado;
    private Consumer<Empresa> alSeleccionar = e -> { };

    /** Posición de un edificio en el plano lógico. */
    private record Geometria(double x, double y, double w, double h, boolean izquierda) {
        Point2D puerta() {
            return new Point2D(izquierda ? x + w : x, y + h / 2);
        }

        Point2D interior() {
            return new Point2D(izquierda ? x + w - 34 : x + 34, y + h / 2);
        }
    }

    public PlanoComplejo() {
        getStyleClass().add("plano");
        lienzo.getStyleClass().add("plano-lienzo");
        lienzo.setPrefSize(ANCHO, ALTO);
        lienzo.setMinSize(ANCHO, ALTO);
        lienzo.setMaxSize(ANCHO, ALTO);
        lienzo.getTransforms().add(escala);
        capaMovil.setMouseTransparent(true);
        capaRutas.setMouseTransparent(true);
        lienzo.getChildren().addAll(capaFija, capaRutas, capaEdificios, capaMovil);
        getChildren().add(lienzo);

        contadorPorteria.getStyleClass().add("plano-alerta-texto");
        Circle anillo = new Circle(15);
        anillo.getStyleClass().add("plano-alerta");
        alertaPorteria = new StackPane(anillo, contadorPorteria);
        alertaPorteria.setVisible(false);
        dibujarSitio();
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        setAccessibleText("Plano del complejo");
    }

    /** Sin interacción ni animaciones continuas: para fondos ilustrativos (login). */
    public PlanoComplejo decorativo() {
        decorativo = true;
        setMouseTransparent(true);
        setFocusTraversable(false);
        return this;
    }

    /** Para pantallas públicas (proyección): solo iniciales, sin fotos ni nombres completos. */
    public PlanoComplejo anonimo() {
        anonimo = true;
        return this;
    }

    private StackPane avatar(Visita v, double size) {
        return Ui.avatar(anonimo ? null : v.personaFoto(), v.personaNombre(), size);
    }

    public void setOnSeleccionar(Consumer<Empresa> accion) {
        alSeleccionar = accion;
    }

    public EstadoPlano estado() {
        return estado;
    }

    /** Dibuja el nuevo estado y anima las diferencias con el anterior. */
    public void actualizar(EstadoPlano nuevo) {
        EstadoPlano anterior = estado;
        boolean cambiaronEmpresas = !anterior.empresas().equals(nuevo.empresas());
        estado = nuevo;
        dibujarEdificios(cambiaronEmpresas);
        setAccessibleText(resumen());
        if (!primeraCarga && !decorativo) {
            nuevo.llegadasDesde(anterior).forEach(v -> animarRecorrido(v, true));
            nuevo.salidasDesde(anterior).forEach(v -> animarRecorrido(v, false));
        }
        primeraCarga = false;
    }

    public void setEvacuacion(boolean activa) {
        evacuacion = activa;
        pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("evacuacion"), activa);
        dibujarEdificios(false);
    }

    public void seleccionar(Integer empresaId) {
        seleccionado = empresaId;
        capaEdificios.getChildren().forEach(n -> n.pseudoClassStateChanged(SELECCIONADO,
                empresaId != null && empresaId.equals(n.getUserData())));
    }

    private static final javafx.css.PseudoClass SELECCIONADO = javafx.css.PseudoClass.getPseudoClass("seleccionado");

    public String resumen() {
        int n = estado.totalDentro();
        long p = estado.totalPendientes();
        return "Plano del complejo. " + (n == 1 ? "1 persona dentro" : n + " personas dentro")
                + (p == 0 ? "." : p == 1 ? ", 1 solicitud pendiente." : ", " + p + " solicitudes pendientes.");
    }

    /** Detiene las animaciones continuas (al salir de la vista). */
    public void detener() {
        latidos.forEach(Animation::stop);
        latidos.clear();
    }

    // ------------------------------------------------------------------ escala

    @Override
    protected void layoutChildren() {
        double s = Math.min(getWidth() / ANCHO, getHeight() / ALTO);
        escala.setX(s);
        escala.setY(s);
        lienzo.relocate((getWidth() - ANCHO * s) / 2, 0);
    }

    @Override
    protected double computePrefWidth(double height) {
        return ANCHO * 0.8;
    }

    @Override
    protected double computePrefHeight(double width) {
        double w = width > 0 ? width : computePrefWidth(-1);
        return w * ALTO / ANCHO;
    }

    @Override
    protected double computeMinWidth(double height) {
        return 320;
    }

    @Override
    protected double computeMinHeight(double width) {
        return 192;
    }

    // ------------------------------------------------------------------ sitio (fijo)

    private void dibujarSitio() {
        List<Node> n = new ArrayList<>();

        Rectangle calle = rect(0, 548, ANCHO, 52, "plano-calle");
        Line eje = new Line(170, 574, ANCHO - 20, 574);
        eje.getStyleClass().add("plano-calle-eje");
        n.add(calle);
        n.add(eje);
        n.add(texto("Avenida Acme", 26, 564, "plano-calle-texto"));

        Rectangle terreno = rect(16, 16, ANCHO - 32, 524, "plano-terreno");
        terreno.setArcWidth(28);
        terreno.setArcHeight(28);
        n.add(terreno);
        for (double x = 56; x < ANCHO - 20; x += 40) {
            n.add(linea(x, 20, x, 536, "plano-reticula"));
        }
        for (double y = 56; y < 536; y += 40) {
            n.add(linea(20, y, ANCHO - 20, y, "plano-reticula"));
        }

        // Bulevar peatonal desde la portería
        Rectangle bulevar = rect(BULEVAR_X - 26, 30, 52, PORTERIA_Y - 30, "plano-bulevar");
        bulevar.setArcWidth(12);
        bulevar.setArcHeight(12);
        n.add(bulevar);
        n.add(linea(BULEVAR_X, 40, BULEVAR_X, PORTERIA_Y - 6, "plano-bulevar-eje"));

        // Parqueadero
        Rectangle parqueo = rect(48, 446, 330, 80, "plano-parqueo");
        parqueo.setArcWidth(10);
        parqueo.setArcHeight(10);
        n.add(parqueo);
        for (double x = 78; x < 378; x += 30) {
            n.add(linea(x, 446, x, 472, "plano-parqueo-linea"));
        }
        n.add(texto("P", 58, 488, "plano-parqueo-letra"));
        n.add(texto("Parqueadero", 88, 488, "plano-rotulo"));

        // Portería y acceso
        Rectangle porteria = rect(BULEVAR_X - 62, PORTERIA_Y, 124, 52, "plano-porteria");
        porteria.setArcWidth(10);
        porteria.setArcHeight(10);
        n.add(porteria);
        n.add(texto("Portería", BULEVAR_X - 42, PORTERIA_Y + 13, "plano-porteria-texto"));
        Rectangle acceso = rect(BULEVAR_X - 24, 532, 48, 16, "plano-acceso");
        n.add(acceso);
        alertaPorteria.relocate(BULEVAR_X + 40, PORTERIA_Y - 22);

        // Punto de encuentro (símbolo estándar: personas reunidas dentro de un círculo)
        Circle encuentro = new Circle(ENCUENTRO.getX(), ENCUENTRO.getY(), 34);
        encuentro.getStyleClass().add("plano-encuentro");
        SVGPath personas = new SVGPath();
        personas.setContent("M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 "
                + "2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 "
                + "0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z");
        personas.getStyleClass().add("plano-encuentro-icono");
        personas.setScaleX(1.7);
        personas.setScaleY(1.7);
        personas.setLayoutX(ENCUENTRO.getX() - 12);
        personas.setLayoutY(ENCUENTRO.getY() - 12);
        n.add(encuentro);
        n.add(personas);
        n.add(texto("Punto de encuentro", ENCUENTRO.getX() - 230, ENCUENTRO.getY() - 11, "plano-rotulo"));

        // Rosa de orientación
        n.add(texto("N ↑", ANCHO - 64, 26, "plano-norte"));

        capaFija.getChildren().setAll(n);
        capaFija.getChildren().add(alertaPorteria);
    }

    // ------------------------------------------------------------------ edificios

    private void dibujarEdificios(boolean recalcular) {
        latidos.forEach(Animation::stop);
        latidos.clear();
        avataresPorVisita.clear();
        if (recalcular || geometrias.size() != estado.empresas().size()) {
            calcularGeometrias();
        }
        List<Node> nodos = new ArrayList<>();
        List<Node> rutas = new ArrayList<>();
        List<Empresa> empresas = estado.empresas();
        for (int i = 0; i < empresas.size(); i++) {
            Empresa e = empresas.get(i);
            Geometria g = geometrias.get(e.id());
            rutas.add(camino(g));
            nodos.add(edificio(e, i, g));
            if (evacuacion) {
                rutas.add(rutaEvacuacion(g));
            }
        }
        capaRutas.getChildren().setAll(rutas);
        capaEdificios.getChildren().setAll(nodos);

        long pendientes = estado.totalPendientes();
        alertaPorteria.setVisible(pendientes > 0 && !evacuacion);
        contadorPorteria.setText(String.valueOf(pendientes));
        if (pendientes > 0 && !decorativo) {
            latir(alertaPorteria.getChildren().get(0), 1.35);
        }
        seleccionar(seleccionado);
    }

    private void calcularGeometrias() {
        geometrias.clear();
        List<Empresa> empresas = estado.empresas();
        int filas = Math.max(1, (int) Math.ceil(empresas.size() / 2.0));
        double hueco = 22;
        double alto = (ZONA_INFERIOR - ZONA_SUPERIOR - (filas - 1) * hueco) / filas;
        alto = Math.min(alto, 190);
        double inicioY = ZONA_SUPERIOR + (ZONA_INFERIOR - ZONA_SUPERIOR - (filas * alto + (filas - 1) * hueco)) / 2;
        for (int i = 0; i < empresas.size(); i++) {
            boolean izquierda = i % 2 == 0;
            int fila = i / 2;
            double x = izquierda ? 48 : BULEVAR_X + 58;
            double w = BULEVAR_X - 58 - 48;
            geometrias.put(empresas.get(i).id(), new Geometria(x, inicioY + fila * (alto + hueco), w, alto, izquierda));
        }
    }

    private Node edificio(Empresa e, int indice, Geometria g) {
        Pane p = new Pane();
        p.getStyleClass().add("plano-edificio-nodo");
        p.setUserData(e.id());
        p.relocate(g.x(), g.y());
        p.setPrefSize(g.w(), g.h());

        Rectangle cuerpo = rect(0, 0, g.w(), g.h(), "plano-edificio");
        cuerpo.setArcWidth(14);
        cuerpo.setArcHeight(14);
        Rectangle techo = rect(8, 8, g.w() - 16, g.h() - 16, "plano-edificio-techo");
        techo.setArcWidth(8);
        techo.setArcHeight(8);
        // Puerta hacia el bulevar
        Rectangle puerta = rect(g.izquierda() ? g.w() - 5 : -1, g.h() / 2 - 14, 6, 28, "plano-puerta");

        Rectangle placaFondo = new Rectangle(36, 36);
        placaFondo.setArcWidth(8);
        placaFondo.setArcHeight(8);
        placaFondo.getStyleClass().add("plano-placa");
        Label codigo = new Label(EstadoPlano.codigo(indice));
        codigo.getStyleClass().add("plano-placa-texto");
        StackPane placa = new StackPane(placaFondo, codigo);
        placa.relocate(18, 18);

        Label nombre = new Label(e.nombre());
        nombre.getStyleClass().add("plano-edificio-nombre");
        nombre.setMaxWidth(g.w() - 150);
        nombre.relocate(66, 17);

        List<Visita> dentro = estado.dentro(e.id());
        Label cifra = new Label(String.valueOf(dentro.size()));
        cifra.getStyleClass().add("plano-edificio-cifra");
        Label dentroTxt = new Label(dentro.size() == 1 ? "persona dentro" : "personas dentro");
        dentroTxt.getStyleClass().add("plano-edificio-sub");
        javafx.scene.layout.VBox cifras = new javafx.scene.layout.VBox(-4, cifra, dentroTxt);
        cifras.setAlignment(javafx.geometry.Pos.TOP_RIGHT);
        cifras.setPrefWidth(120);
        cifras.relocate(g.w() - 138, 10);

        p.getChildren().addAll(cuerpo, techo, puerta, placa, nombre, cifras);

        long pend = estado.pendientes(e.id());
        if (pend > 0 && !evacuacion) {
            Label aviso = new Label(pend == 1 ? "1 solicitud pendiente" : pend + " solicitudes pendientes");
            aviso.getStyleClass().add("plano-edificio-aviso");
            aviso.relocate(66, 46);
            Rectangle halo = rect(-6, -6, g.w() + 12, g.h() + 12, "plano-halo");
            halo.setArcWidth(22);
            halo.setArcHeight(22);
            p.getChildren().add(0, halo);
            p.getChildren().add(aviso);
            if (!decorativo) {
                latirOpacidad(halo);
            }
        }

        // Ocupantes
        double y = g.h() - AVATAR - 18;
        double x = 20;
        int visibles = (int) Math.min(MAX_AVATARES, Math.max(1, (g.w() - 90) / (AVATAR + 6)));
        for (int i = 0; i < Math.min(visibles, dentro.size()); i++) {
            Visita v = dentro.get(i);
            Node a = avatar(v, AVATAR);
            a.getStyleClass().add("plano-avatar");
            a.relocate(x, y);
            if (enTransito.contains(v.id())) {
                a.setOpacity(0); // aparece cuando el viajero llega a la puerta
            }
            if (!anonimo) javafx.scene.control.Tooltip.install(a, new javafx.scene.control.Tooltip(v.personaNombre() + (v.fechaEntrada() == null ? "" : " · entró " + v.fechaEntrada().format(com.acme.sica.view.Fx.HORA))));
            avataresPorVisita.put(v.id(), a);
            p.getChildren().add(a);
            x += AVATAR + 6;
        }
        if (dentro.size() > visibles) {
            Label mas = new Label("+" + (dentro.size() - visibles));
            mas.getStyleClass().add("plano-mas");
            mas.relocate(x + 2, y + 4);
            p.getChildren().add(mas);
        }
        if (dentro.isEmpty() && g.h() > 110) {
            Label vacio = new Label("Sin ocupantes");
            vacio.getStyleClass().add("plano-edificio-sub");
            vacio.relocate(20, y + 4);
            p.getChildren().add(vacio);
        }

        if (evacuacion && !dentro.isEmpty()) {
            p.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("riesgo"), true);
            Rectangle alarma = rect(-7, -7, g.w() + 14, g.h() + 14, "plano-halo-evacuacion");
            alarma.setArcWidth(22);
            alarma.setArcHeight(22);
            p.getChildren().add(0, alarma);
            if (!decorativo) {
                latirOpacidad(alarma);
            }
        }

        if (!decorativo) {
            String descripcion = estado.describir(e) + ". Pulse para ver el detalle.";
            Ui.activable(p, descripcion, () -> {
                seleccionar(e.id());
                alSeleccionar.accept(e);
            });
            p.setAccessibleText(descripcion);
        }
        return p;
    }

    private Node camino(Geometria g) {
        Polyline l = new Polyline(BULEVAR_X, g.puerta().getY(), g.puerta().getX(), g.puerta().getY());
        l.getStyleClass().add("plano-sendero");
        return l;
    }

    private Node rutaEvacuacion(Geometria g) {
        Polyline ruta = new Polyline(
                g.puerta().getX(), g.puerta().getY(),
                BULEVAR_X + 14, g.puerta().getY(),
                BULEVAR_X + 14, 440,
                ENCUENTRO.getX(), 440,
                ENCUENTRO.getX(), ENCUENTRO.getY() - 36);
        ruta.getStyleClass().add("plano-ruta-evacuacion");
        if (!decorativo) {
            Timeline flujo = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(ruta.strokeDashOffsetProperty(), 0)),
                    new KeyFrame(Duration.seconds(1.2), new KeyValue(ruta.strokeDashOffsetProperty(), -28, Interpolator.LINEAR)));
            flujo.setCycleCount(Animation.INDEFINITE);
            flujo.play();
            latidos.add(flujo);
        }
        return ruta;
    }

    // ------------------------------------------------------------------ animaciones

    /** El avatar recorre el sendero real: portería → bulevar → puerta del edificio (o al revés). */
    private void animarRecorrido(Visita v, boolean entrando) {
        Geometria g = Optional.ofNullable(v.empresaDestinoId()).map(geometrias::get).orElse(null);
        if (g == null) {
            return;
        }
        Path ruta = new Path();
        Point2D porteria = new Point2D(BULEVAR_X, PORTERIA_Y + 26);
        List<Point2D> puntos = List.of(porteria, new Point2D(BULEVAR_X, g.puerta().getY()), g.puerta(), g.interior());
        List<Point2D> orden = entrando ? puntos : puntos.reversed();
        ruta.getElements().add(new MoveTo(orden.get(0).getX(), orden.get(0).getY()));
        orden.stream().skip(1).forEach(pt -> ruta.getElements().add(new LineTo(pt.getX(), pt.getY())));

        StackPane viajero = avatar(v, AVATAR + 8);
        viajero.getStyleClass().add("plano-viajero");
        capaMovil.getChildren().add(viajero);

        if (entrando) {
            enTransito.add(v.id());
            Optional.ofNullable(avataresPorVisita.get(v.id())).ifPresent(a -> a.setOpacity(0));
        }

        PathTransition recorrido = new PathTransition(Duration.millis(2600), ruta, viajero);
        recorrido.setInterpolator(Interpolator.EASE_BOTH);
        FadeTransition desaparecer = new FadeTransition(Duration.millis(350), viajero);
        desaparecer.setToValue(0);
        SequentialTransition todo = new SequentialTransition(recorrido, desaparecer);
        todo.setOnFinished(ev -> {
            capaMovil.getChildren().remove(viajero);
            enTransito.remove(v.id());
            // el edificio pudo redibujarse durante el recorrido: se busca su avatar actual
            Node enEdificio = avataresPorVisita.get(v.id());
            if (entrando && enEdificio != null) {
                FadeTransition aparecer = new FadeTransition(Duration.millis(400), enEdificio);
                aparecer.setToValue(1);
                aparecer.play();
            }
        });
        todo.play();
    }

    private void latir(Node n, double escalaMax) {
        ScaleTransition s = new ScaleTransition(Duration.millis(900), n);
        s.setFromX(1);
        s.setFromY(1);
        s.setToX(escalaMax);
        s.setToY(escalaMax);
        s.setAutoReverse(true);
        s.setCycleCount(Animation.INDEFINITE);
        s.play();
        latidos.add(s);
    }

    private void latirOpacidad(Node n) {
        FadeTransition f = new FadeTransition(Duration.millis(950), n);
        f.setFromValue(1);
        f.setToValue(0.35);
        f.setAutoReverse(true);
        f.setCycleCount(Animation.INDEFINITE);
        f.play();
        latidos.add(f);
    }

    // ------------------------------------------------------------------ utilidades

    private static Rectangle rect(double x, double y, double w, double h, String clase) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.getStyleClass().add(clase);
        return r;
    }

    private static Line linea(double x1, double y1, double x2, double y2, String clase) {
        Line l = new Line(x1, y1, x2, y2);
        l.getStyleClass().add(clase);
        return l;
    }

    private static Label texto(String t, double x, double y, String clase) {
        Label l = new Label(t);
        l.getStyleClass().add(clase);
        l.relocate(x, y);
        return l;
    }
}
