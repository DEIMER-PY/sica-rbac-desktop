package com.acme.sica.model;

import java.time.LocalDateTime;

/** Registro atómico de un evento de entrada/salida. Se construye con {@link Builder}. */
public record Visita(Integer id,
                     Integer personaId,
                     String personaNombre,
                     String personaDocumento,
                     String personaFoto,
                     TipoPersona tipoPersona,
                     LocalDateTime fechaEntrada,
                     LocalDateTime fechaSalida,
                     EstadoVisita estado,
                     String vehiculoPlaca,
                     Integer aprobadaPorId,
                     String aprobadaPorNombre,
                     Integer empresaDestinoId,
                     String empresaDestinoNombre,
                     LocalDateTime fechaProgramada,
                     String motivo,
                     String codigoPase,
                     Integer creadoPor,
                     LocalDateTime creadoEn) implements Identificable {

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.id = id;
        b.personaId = personaId;
        b.personaNombre = personaNombre;
        b.personaDocumento = personaDocumento;
        b.personaFoto = personaFoto;
        b.tipoPersona = tipoPersona;
        b.fechaEntrada = fechaEntrada;
        b.fechaSalida = fechaSalida;
        b.estado = estado;
        b.vehiculoPlaca = vehiculoPlaca;
        b.aprobadaPorId = aprobadaPorId;
        b.aprobadaPorNombre = aprobadaPorNombre;
        b.empresaDestinoId = empresaDestinoId;
        b.empresaDestinoNombre = empresaDestinoNombre;
        b.fechaProgramada = fechaProgramada;
        b.motivo = motivo;
        b.codigoPase = codigoPase;
        b.creadoPor = creadoPor;
        b.creadoEn = creadoEn;
        return b;
    }

    public static final class Builder {
        private Integer id;
        private Integer personaId;
        private String personaNombre;
        private String personaDocumento;
        private String personaFoto;
        private TipoPersona tipoPersona;
        private LocalDateTime fechaEntrada;
        private LocalDateTime fechaSalida;
        private EstadoVisita estado;
        private String vehiculoPlaca;
        private Integer aprobadaPorId;
        private String aprobadaPorNombre;
        private Integer empresaDestinoId;
        private String empresaDestinoNombre;
        private LocalDateTime fechaProgramada;
        private String motivo;
        private String codigoPase;
        private Integer creadoPor;
        private LocalDateTime creadoEn;

        public Builder id(Integer v) { id = v; return this; }

        public Builder persona(Persona p) {
            personaId = p.id();
            personaNombre = p.nombre();
            personaDocumento = p.documento();
            personaFoto = p.urlFoto();
            tipoPersona = p.tipo();
            return this;
        }

        public Builder personaId(Integer v) { personaId = v; return this; }
        public Builder personaNombre(String v) { personaNombre = v; return this; }
        public Builder personaDocumento(String v) { personaDocumento = v; return this; }
        public Builder personaFoto(String v) { personaFoto = v; return this; }
        public Builder tipoPersona(TipoPersona v) { tipoPersona = v; return this; }
        public Builder fechaEntrada(LocalDateTime v) { fechaEntrada = v; return this; }
        public Builder fechaSalida(LocalDateTime v) { fechaSalida = v; return this; }
        public Builder estado(EstadoVisita v) { estado = v; return this; }
        public Builder vehiculoPlaca(String v) { vehiculoPlaca = v; return this; }
        public Builder aprobadaPor(Integer idUsuario, String nombre) { aprobadaPorId = idUsuario; aprobadaPorNombre = nombre; return this; }
        public Builder empresaDestino(Integer idEmpresa, String nombre) { empresaDestinoId = idEmpresa; empresaDestinoNombre = nombre; return this; }
        public Builder fechaProgramada(LocalDateTime v) { fechaProgramada = v; return this; }
        public Builder motivo(String v) { motivo = v; return this; }
        public Builder codigoPase(String v) { codigoPase = v; return this; }
        public Builder creadoPor(Integer v) { creadoPor = v; return this; }
        public Builder creadoEn(LocalDateTime v) { creadoEn = v; return this; }

        public Visita build() {
            if (personaId == null) {
                throw new IllegalStateException("La visita requiere una persona");
            }
            if (estado == null) {
                throw new IllegalStateException("La visita requiere un estado");
            }
            return new Visita(id, personaId, personaNombre, personaDocumento, personaFoto, tipoPersona, fechaEntrada,
                    fechaSalida, estado, vehiculoPlaca, aprobadaPorId, aprobadaPorNombre, empresaDestinoId,
                    empresaDestinoNombre, fechaProgramada, motivo, codigoPase, creadoPor, creadoEn);
        }
    }
}
