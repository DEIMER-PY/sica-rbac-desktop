package com.acme.sica.model;

/** Trabajador o invitado del complejo. Se construye con {@link Builder}. */
public record Persona(Integer id,
                      String nombre,
                      String documento,
                      Integer empresaId,
                      String empresaNombre,
                      TipoPersona tipo,
                      EstadoAcceso estadoAcceso,
                      String urlFoto) implements Identificable {

    public boolean bloqueada() {
        return estadoAcceso == EstadoAcceso.PROHIBIDO;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return new Builder().id(id).nombre(nombre).documento(documento).empresa(empresaId, empresaNombre)
                .tipo(tipo).estadoAcceso(estadoAcceso).urlFoto(urlFoto);
    }

    @Override
    public String toString() {
        return nombre + " (" + documento + ")";
    }

    public static final class Builder {
        private Integer id;
        private String nombre;
        private String documento;
        private Integer empresaId;
        private String empresaNombre;
        private TipoPersona tipo = TipoPersona.INVITADO;
        private EstadoAcceso estadoAcceso = EstadoAcceso.ACTIVO;
        private String urlFoto;

        public Builder id(Integer id) {
            this.id = id;
            return this;
        }

        public Builder nombre(String nombre) {
            this.nombre = nombre;
            return this;
        }

        public Builder documento(String documento) {
            this.documento = documento;
            return this;
        }

        public Builder empresa(Integer empresaId, String empresaNombre) {
            this.empresaId = empresaId;
            this.empresaNombre = empresaNombre;
            return this;
        }

        public Builder tipo(TipoPersona tipo) {
            this.tipo = tipo;
            return this;
        }

        public Builder estadoAcceso(EstadoAcceso estadoAcceso) {
            this.estadoAcceso = estadoAcceso;
            return this;
        }

        public Builder urlFoto(String urlFoto) {
            this.urlFoto = urlFoto;
            return this;
        }

        public Persona build() {
            return new Persona(id, nombre == null ? null : nombre.trim(), documento == null ? null : documento.trim(),
                    empresaId, empresaNombre, tipo, estadoAcceso, blankToNull(urlFoto));
        }

        private static String blankToNull(String s) {
            return s == null || s.isBlank() ? null : s.trim();
        }
    }
}
