package com.acme.sica.model;

/** Usuario del sistema. {@code passwordHash} nunca sale de la capa de servicio hacia la vista. */
public record Usuario(Integer id,
                      String nombre,
                      String email,
                      String passwordHash,
                      Integer rolId,
                      String rolNombre,
                      boolean activo,
                      Integer empresaId,
                      String empresaNombre) implements Identificable {

    public Usuario sinPassword() {
        return new Usuario(id, nombre, email, null, rolId, rolNombre, activo, empresaId, empresaNombre);
    }

    public Usuario conPasswordHash(String hash) {
        return new Usuario(id, nombre, email, hash, rolId, rolNombre, activo, empresaId, empresaNombre);
    }

    public Usuario conId(Integer nuevoId) {
        return new Usuario(nuevoId, nombre, email, passwordHash, rolId, rolNombre, activo, empresaId, empresaNombre);
    }

    @Override
    public String toString() {   // evita filtrar el hash en logs o en la bitácora
        return "Usuario[id=" + id + ", nombre=" + nombre + ", email=" + email + ", rolId=" + rolId
                + ", activo=" + activo + ", empresaId=" + empresaId + "]";
    }
}
