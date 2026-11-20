package com.acme.sica.acceso;

import com.acme.sica.model.Persona;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Estado compartido que recorre la cadena de validación de un ingreso. */
public final class ContextoIngreso {

    private final Persona persona;
    private final SolicitudIngreso solicitud;
    private final Usuario operador;
    private final LocalDateTime ahora;
    private final List<String> avisos = new ArrayList<>();
    private final List<Runnable> accionesAlRechazar = new ArrayList<>();
    private ResultadoIngreso resultado;

    /**
     * Acción a ejecutar si el ingreso es rechazado. Se ejecuta DESPUÉS del rollback de la transacción,
     * para que el registro de auditoría del rechazo no se pierda.
     */
    public void alRechazar(Runnable accion) {
        accionesAlRechazar.add(accion);
    }

    public List<Runnable> accionesAlRechazar() {
        return List.copyOf(accionesAlRechazar);
    }

    public ContextoIngreso(Persona persona, SolicitudIngreso solicitud, Usuario operador, LocalDateTime ahora) {
        this.persona = persona;
        this.solicitud = solicitud;
        this.operador = operador;
        this.ahora = ahora;
    }

    public Persona persona() {
        return persona;
    }

    public SolicitudIngreso solicitud() {
        return solicitud;
    }

    public Usuario operador() {
        return operador;
    }

    public LocalDateTime ahora() {
        return ahora;
    }

    public void aviso(String mensaje) {
        avisos.add(mensaje);
    }

    public List<String> avisos() {
        return List.copyOf(avisos);
    }

    public void resultado(Visita visita, EscenarioIngreso escenario, boolean requiereAprobacion) {
        this.resultado = new ResultadoIngreso(visita, escenario, requiereAprobacion, List.copyOf(avisos));
    }

    public ResultadoIngreso resultado() {
        return resultado;
    }
}
