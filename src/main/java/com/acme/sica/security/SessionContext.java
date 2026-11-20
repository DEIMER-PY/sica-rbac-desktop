package com.acme.sica.security;

import com.acme.sica.model.Usuario;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Patrón Singleton: sesión del usuario autenticado en esta instancia de la aplicación.
 * Los permisos guardados aquí solo se usan para adaptar la interfaz (mostrar/ocultar menús);
 * la autorización real se verifica contra la base de datos en cada operación.
 */
public final class SessionContext {

    private static final SessionContext INSTANCE = new SessionContext();

    public record Session(Usuario usuario, Set<String> permisos) {
    }

    private final AtomicReference<Session> current = new AtomicReference<>();

    private SessionContext() {
    }

    public static SessionContext get() {
        return INSTANCE;
    }

    public void open(Usuario usuario, Set<String> permisos) {
        current.set(new Session(usuario.sinPassword(), Set.copyOf(permisos)));
    }

    public void close() {
        current.set(null);
    }

    public Optional<Session> session() {
        return Optional.ofNullable(current.get());
    }

    public Optional<Usuario> usuario() {
        return session().map(Session::usuario);
    }

    public Integer usuarioIdOrNull() {
        return usuario().map(Usuario::id).orElse(null);
    }

    public boolean puede(String permiso) {
        return session().map(s -> s.permisos().contains(permiso)).orElse(false);
    }
}
