package com.acme.sica.service.impl;

import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.repository.AuditoriaRepository;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.AuditLogger;

public class DbAuditLogger implements AuditLogger {

    private final AuditoriaRepository repository;
    private final SessionContext session;

    public DbAuditLogger(AuditoriaRepository repository, SessionContext session) {
        this.repository = repository;
        this.session = session;
    }

    @Override
    public void registrar(String accion, String tabla, Integer registroId, Object detalles) {
        registrarComo(session.usuarioIdOrNull(), accion, tabla, registroId, detalles);
    }

    @Override
    public void registrarComo(Integer usuarioId, String accion, String tabla, Integer registroId, Object detalles) {
        repository.insert(RegistroAuditoria.builder(accion)
                .usuario(usuarioId)
                .tabla(tabla)
                .registro(registroId)
                .detalles(detalles)
                .build());
    }
}
