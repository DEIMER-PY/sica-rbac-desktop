package com.acme.sica.service.impl;

import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.repository.AuditoriaRepository;
import com.acme.sica.service.BitacoraService;

import java.time.LocalDateTime;
import java.util.List;

public class BitacoraServiceImpl implements BitacoraService {

    private final AuditoriaRepository repository;

    public BitacoraServiceImpl(AuditoriaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<RegistroAuditoria> consultar(LocalDateTime desde, LocalDateTime hasta) {
        return repository.findBetween(desde, hasta, 2000);
    }
}
