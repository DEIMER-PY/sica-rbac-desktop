package com.acme.sica.model;

import java.time.LocalDateTime;

/** Registro inmutable de la bitácora. Se construye con {@link Builder} (patrón Builder). */
public record RegistroAuditoria(Long id,
                                Integer usuarioId,
                                String usuarioNombre,
                                LocalDateTime fechaHora,
                                String accion,
                                String tabla,
                                Integer registroId,
                                String detalles) {

    public static Builder builder(String accion) {
        return new Builder(accion);
    }

    public static final class Builder {
        private final String accion;
        private Integer usuarioId;
        private String tabla;
        private Integer registroId;
        private String detalles;

        private Builder(String accion) {
            this.accion = accion;
        }

        public Builder usuario(Integer usuarioId) {
            this.usuarioId = usuarioId;
            return this;
        }

        public Builder tabla(String tabla) {
            this.tabla = tabla;
            return this;
        }

        public Builder registro(Integer registroId) {
            this.registroId = registroId;
            return this;
        }

        public Builder detalles(Object detalles) {
            this.detalles = detalles == null ? null : detalles.toString();
            return this;
        }

        public RegistroAuditoria build() {
            if (accion == null || accion.isBlank()) {
                throw new IllegalStateException("La acción de auditoría es obligatoria");
            }
            return new RegistroAuditoria(null, usuarioId, null, null, accion, tabla, registroId, detalles);
        }
    }
}
