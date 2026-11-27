package cl.acis.operaciones.equipo.repositorio;
import cl.acis.operaciones.equipo.modelo.Equipo;
import cl.acis.operaciones.equipo.dto.EquipoSolicitud;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.time.OffsetDateTime;
@Repository
public class EquipoRepository {
    private final JdbcTemplate jdbc;
    private final RowMapper<Equipo> fila=(rs,n)->new Equipo(rs.getObject("id",UUID.class),rs.getObject("local_id",UUID.class),rs.getString("nombre"),rs.getString("tipo"),rs.getString("ubicacion"),rs.getBoolean("es_exterior"),rs.getObject("ultima_mantencion",OffsetDateTime.class),rs.getLong("version"));
    public EquipoRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public Optional<Equipo> buscar(UUID id) {return jdbc.query("SELECT * FROM equipos WHERE id=?",fila,id).stream().findFirst();}
    public boolean existePadre(UUID id) {return jdbc.queryForObject("SELECT count(*) FROM locales WHERE id=?",Long.class,id)>0;}
    public long total(UUID padre) {return padre==null?jdbc.queryForObject("SELECT count(*) FROM equipos",Long.class):jdbc.queryForObject("SELECT count(*) FROM equipos WHERE local_id=?",Long.class,padre);}
    public List<Equipo> listar(UUID padre,int pagina,int tamano) {
        String orden=" ORDER BY creado_en DESC,id DESC LIMIT ? OFFSET ?";
        return padre==null?jdbc.query("SELECT * FROM equipos"+orden,fila,tamano,(long)pagina*tamano):jdbc.query("SELECT * FROM equipos WHERE local_id=?"+orden,fila,padre,tamano,(long)pagina*tamano);
    }
    public void crear(UUID id,String nombre,String normalizado,EquipoSolicitud datos) {
        jdbc.update("INSERT INTO equipos (id,local_id,nombre,nombre_normalizado,tipo,ubicacion,es_exterior,ultima_mantencion) VALUES (?,?,?,?,?,?,?,?)",id,datos.localId(),nombre,normalizado,datos.tipo().strip(),datos.ubicacion()==null?"":datos.ubicacion().strip(),datos.esExterior(),datos.ultimaMantencion());
    }
    public boolean editar(UUID id,String nombre,String normalizado,EquipoSolicitud datos) {
        return jdbc.update("UPDATE equipos SET nombre=?,nombre_normalizado=?,tipo=?,ubicacion=?,es_exterior=?,ultima_mantencion=?,version=version+1 WHERE id=? AND version=?",nombre,normalizado,datos.tipo().strip(),datos.ubicacion()==null?"":datos.ubicacion().strip(),datos.esExterior(),datos.ultimaMantencion(),id,datos.version())==1;
    }
    public boolean eliminar(UUID id,long version) {return jdbc.update("DELETE FROM equipos WHERE id=? AND version=?",id,version)==1;}
}
