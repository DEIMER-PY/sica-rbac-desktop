package com.acme.sica.repository.jdbc;

import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

public class JdbcUsuarioRepository extends AbstractJdbcRepository implements UsuarioRepository {

    private static final String SELECT = """
            SELECT u.id, u.nombre, u.email, u.password, u.rol_id, r.nombre_rol, u.esta_activo,
                   fe.empresa_id, e.nombre AS empresa_nombre
            FROM usuarios u
            JOIN roles r ON r.id = u.rol_id
            LEFT JOIN funcionarios_empresa fe ON fe.usuario_id = u.id
            LEFT JOIN empresas e ON e.id = fe.empresa_id
            """;

    private static final RowMapper<Usuario> MAPPER = rs -> new Usuario(
            rs.getInt("id"),
            rs.getString("nombre"),
            rs.getString("email"),
            rs.getString("password"),
            intOrNull(rs, "rol_id"),
            rs.getString("nombre_rol"),
            rs.getBoolean("esta_activo"),
            intOrNull(rs, "empresa_id"),
            rs.getString("empresa_nombre"));

    public JdbcUsuarioRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public Optional<Usuario> findByEmail(String email) {
        return queryOne(SELECT + " WHERE u.email = ?", MAPPER, email);
    }

    @Override
    public Optional<Usuario> findById(int id) {
        return queryOne(SELECT + " WHERE u.id = ?", MAPPER, id);
    }

    @Override
    public List<Usuario> findAll() {
        return query(SELECT + " ORDER BY u.nombre", MAPPER);
    }

    @Override
    public List<Usuario> findFuncionariosByEmpresa(int empresaId) {
        return query(SELECT + " WHERE fe.empresa_id = ? AND u.esta_activo = TRUE AND r.nombre_rol = ?",
                MAPPER, empresaId, Rol.FUNCIONARIO);
    }

    @Override
    public Usuario insert(Usuario u) {
        // usuario + su especialización en una sola transacción (se une a la del servicio si ya existe)
        return tx.inTransaction(() -> {
            long id = insert("INSERT INTO usuarios (nombre, email, password, rol_id, esta_activo) VALUES (?,?,?,?,?)",
                    u.nombre(), u.email(), u.passwordHash(), u.rolId(), u.activo());
            guardarEmpresa((int) id, u.empresaId());
            return u.conId((int) id);
        });
    }

    @Override
    public void update(Usuario u) {
        tx.inTransaction(() -> {
            update("UPDATE usuarios SET nombre = ?, email = ?, rol_id = ?, esta_activo = ? WHERE id = ?",
                    u.nombre(), u.email(), u.rolId(), u.activo(), u.id());
            guardarEmpresa(u.id(), u.empresaId());
            return null;
        });
    }

    /** Reemplaza la fila de la especialización: sin empresa, el usuario deja de ser funcionario de alguna. */
    private void guardarEmpresa(int usuarioId, Integer empresaId) {
        update("DELETE FROM funcionarios_empresa WHERE usuario_id = ?", usuarioId);
        if (empresaId != null) {
            // la llave es la del usuario (no autogenerada): se usa update en lugar de insert
            update("INSERT INTO funcionarios_empresa (usuario_id, empresa_id) VALUES (?, ?)", usuarioId, empresaId);
        }
    }

    @Override
    public void updatePassword(int id, String passwordHash) {
        update("UPDATE usuarios SET password = ? WHERE id = ?", passwordHash, id);
    }

    @Override
    public void delete(int id) {
        update("DELETE FROM usuarios WHERE id = ?", id);
    }
}
