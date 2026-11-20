package com.acme.sica.repository.jdbc;

import com.acme.sica.model.Empresa;
import com.acme.sica.repository.EmpresaRepository;

import java.util.List;
import java.util.Optional;

public class JdbcEmpresaRepository extends AbstractJdbcRepository implements EmpresaRepository {

    private static final RowMapper<Empresa> MAPPER =
            rs -> new Empresa(rs.getInt("id"), rs.getString("nombre"), rs.getString("contacto_principal"));

    public JdbcEmpresaRepository(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Empresa> findAll() {
        return query("SELECT id, nombre, contacto_principal FROM empresas ORDER BY nombre", MAPPER);
    }

    @Override
    public Optional<Empresa> findById(int id) {
        return queryOne("SELECT id, nombre, contacto_principal FROM empresas WHERE id = ?", MAPPER, id);
    }

    @Override
    public Empresa insert(Empresa e) {
        long id = insert("INSERT INTO empresas (nombre, contacto_principal) VALUES (?, ?)", e.nombre(), e.contactoPrincipal());
        return e.conId((int) id);
    }

    @Override
    public void update(Empresa e) {
        update("UPDATE empresas SET nombre = ?, contacto_principal = ? WHERE id = ?", e.nombre(), e.contactoPrincipal(), e.id());
    }

    @Override
    public void delete(int id) {
        update("DELETE FROM empresas WHERE id = ?", id);
    }
}
