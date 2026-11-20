package com.acme.sica.repository.jdbc;

import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

public class JdbcUsuarioRepository extends AbstractJdbcRepository implements UsuarioRepository {

    private static final String SELECT = """
            SELECT u.id, u.nombre, u.email, u.password, u.rol_id, r.nombre_rol, u.esta_activo,
                   u.empresa_id, e.nombre AS empresa_nombre
            FROM usuarios u
            LEFT JOIN roles r ON r.id = u.rol_id
            LEFT JOIN empresas e ON e.id = u.empresa_id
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
        return query(SELECT + " WHERE u.empresa_id = ? AND u.esta_activo = TRUE AND r.nombre_rol = ?",
                MAPPER, empresaId, Rol.FUNCIONARIO);
    }

    @Override
    public Usuario insert(Usuario u) {
        long id = insert("INSERT INTO usuarios (nombre, email, password, rol_id, esta_activo, empresa_id) VALUES (?,?,?,?,?,?)",
                u.nombre(), u.email(), u.passwordHash(), u.rolId(), u.activo(), u.empresaId());
        return u.conId((int) id);
    }

    @Override
    public void update(Usuario u) {
        update("UPDATE usuarios SET nombre = ?, email = ?, rol_id = ?, esta_activo = ?, empresa_id = ? WHERE id = ?",
                u.nombre(), u.email(), u.rolId(), u.activo(), u.empresaId(), u.id());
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
