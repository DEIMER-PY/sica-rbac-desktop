package com.acme.sica.repository.jdbc;

import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.repository.RolRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class JdbcRolRepository extends AbstractJdbcRepository implements RolRepository {

    public JdbcRolRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Rol> findAll() {
        return query("SELECT id, nombre_rol FROM roles ORDER BY id",
                rs -> new Rol(rs.getInt("id"), rs.getString("nombre_rol")));
    }

    @Override
    public List<Permiso> findAllPermisos() {
        return query("SELECT id, nombre_permiso, descripcion FROM permisos ORDER BY id",
                rs -> new Permiso(rs.getInt("id"), rs.getString("nombre_permiso"), rs.getString("descripcion")));
    }

    @Override
    public Set<String> findNombresPermisosDeRol(int rolId) {
        return new HashSet<>(query("""
                SELECT p.nombre_permiso FROM rol_permisos rp
                JOIN permisos p ON p.id = rp.permiso_id
                WHERE rp.rol_id = ?""", rs -> rs.getString(1), rolId));
    }

    @Override
    public boolean rolTienePermiso(int rolId, String permiso) {
        return queryOne("""
                SELECT 1 FROM rol_permisos rp
                JOIN permisos p ON p.id = rp.permiso_id
                WHERE rp.rol_id = ? AND p.nombre_permiso = ?""", rs -> true, rolId, permiso)
                .orElse(false);
    }

    @Override
    public void reemplazarPermisos(int rolId, Set<Integer> permisoIds) {
        tx.inTransaction(() -> {
            update("DELETE FROM rol_permisos WHERE rol_id = ?", rolId);
            permisoIds.forEach(pid -> update("INSERT INTO rol_permisos (rol_id, permiso_id) VALUES (?, ?)", rolId, pid));
        });
    }
}
