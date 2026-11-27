package cl.acis.operaciones.local.repositorio;
import cl.acis.operaciones.local.modelo.Local;
import cl.acis.operaciones.local.dto.LocalSolicitud;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.time.OffsetDateTime;
@Repository
public class LocalRepository {
    private final JdbcTemplate jdbc;
    private final RowMapper<Local> fila=(rs,n)->new Local(rs.getObject("id",UUID.class),rs.getObject("cliente_id",UUID.class),rs.getString("nombre"),rs.getString("direccion"),rs.getObject("latitud",Double.class),rs.getObject("longitud",Double.class),rs.getLong("version"));
    public LocalRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public Optional<Local> buscar(UUID id) {return jdbc.query("SELECT * FROM locales WHERE id=?",fila,id).stream().findFirst();}
    public boolean existePadre(UUID id) {return jdbc.queryForObject("SELECT count(*) FROM clientes WHERE id=?",Long.class,id)>0;}
    public long total(UUID padre) {return padre==null?jdbc.queryForObject("SELECT count(*) FROM locales",Long.class):jdbc.queryForObject("SELECT count(*) FROM locales WHERE cliente_id=?",Long.class,padre);}
    public List<Local> listar(UUID padre,int pagina,int tamano) {
        String orden=" ORDER BY creado_en DESC,id DESC LIMIT ? OFFSET ?";
        return padre==null?jdbc.query("SELECT * FROM locales"+orden,fila,tamano,(long)pagina*tamano):jdbc.query("SELECT * FROM locales WHERE cliente_id=?"+orden,fila,padre,tamano,(long)pagina*tamano);
    }
    public void crear(UUID id,String nombre,String normalizado,LocalSolicitud datos) {
        jdbc.update("INSERT INTO locales (id,cliente_id,nombre,nombre_normalizado,direccion,latitud,longitud) VALUES (?,?,?,?,?,?,?)",id,datos.clienteId(),nombre,normalizado,datos.direccion()==null?"":datos.direccion().strip(),datos.latitud(),datos.longitud());
    }
    public boolean editar(UUID id,String nombre,String normalizado,LocalSolicitud datos) {
        return jdbc.update("UPDATE locales SET nombre=?,nombre_normalizado=?,direccion=?,latitud=?,longitud=?,version=version+1 WHERE id=? AND version=?",nombre,normalizado,datos.direccion()==null?"":datos.direccion().strip(),datos.latitud(),datos.longitud(),id,datos.version())==1;
    }
    public boolean eliminar(UUID id,long version) {return jdbc.update("DELETE FROM locales WHERE id=? AND version=?",id,version)==1;}
}
