package com.acme.sica.repository;

import com.acme.sica.model.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository {
    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findById(int id);

    List<Usuario> findAll();

    /** Funcionarios activos de una empresa (destinatarios de solicitudes de ingreso). */
    List<Usuario> findFuncionariosByEmpresa(int empresaId);

    Usuario insert(Usuario usuario);

    void update(Usuario usuario);

    void updatePassword(int id, String passwordHash);

    void delete(int id);
}
