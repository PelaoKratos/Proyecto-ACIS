package cl.acis.operaciones.cliente.repositorio;

import cl.acis.operaciones.cliente.modelo.Cliente;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class ClienteRepository {
    private final JdbcTemplate jdbc;
    private final RowMapper<Cliente> fila = (rs, n) -> new Cliente(rs.getObject("id", UUID.class), rs.getString("nombre"),
        rs.getObject("horas_llegada", Integer.class), rs.getObject("horas_resolucion", Integer.class), rs.getLong("version"), rs.getObject("usuario_id", UUID.class));
    public ClienteRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Optional<Cliente> buscar(UUID id) { return jdbc.query("SELECT * FROM clientes WHERE id = ?", fila, id).stream().findFirst(); }
    public Optional<Cliente> bloquear(UUID id) { return jdbc.query("SELECT * FROM clientes WHERE id=? FOR UPDATE",fila,id).stream().findFirst(); }
    public boolean tieneOrdenes(UUID id) { return jdbc.queryForObject("SELECT count(*) FROM ordenes WHERE cliente_id=?",Long.class,id)>0; }
    public boolean asociar(UUID id,UUID usuario,long version) {
        return jdbc.update("UPDATE clientes SET usuario_id=?,version=version+1,actualizado_en=CURRENT_TIMESTAMP WHERE id=? AND version=?",usuario,id,version)==1;
    }
    public long total() { return jdbc.queryForObject("SELECT count(*) FROM clientes", Long.class); }
    public List<Cliente> listar(int pagina, int tamano) {
        return jdbc.query("SELECT * FROM clientes ORDER BY creado_en DESC, id DESC LIMIT ? OFFSET ?", fila, tamano, (long) pagina * tamano);
    }
    public void crear(UUID id, String nombre, String normalizado, Integer llegada, Integer resolucion) {
        jdbc.update("INSERT INTO clientes (id,nombre,nombre_normalizado,horas_llegada,horas_resolucion) VALUES (?,?,?,?,?)",
            id, nombre, normalizado, llegada, resolucion);
    }
    public boolean editar(UUID id, String nombre, String normalizado, Integer llegada, Integer resolucion, long version) {
        return jdbc.update("UPDATE clientes SET nombre=?,nombre_normalizado=?,horas_llegada=?,horas_resolucion=?,version=version+1,actualizado_en=CURRENT_TIMESTAMP WHERE id=? AND version=?",
            nombre, normalizado, llegada, resolucion, id, version) == 1;
    }
    public boolean eliminar(UUID id, long version) { return jdbc.update("DELETE FROM clientes WHERE id=? AND version=?", id, version) == 1; }
}
