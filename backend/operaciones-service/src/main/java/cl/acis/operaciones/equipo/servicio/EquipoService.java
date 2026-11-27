package cl.acis.operaciones.equipo.servicio;
import cl.acis.operaciones.equipo.modelo.Equipo;
import cl.acis.operaciones.equipo.dto.*;
import cl.acis.operaciones.equipo.repositorio.EquipoRepository;
import cl.acis.operaciones.catalogo.ReglasCatalogo;
import cl.acis.comun.web.FalloApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.*;
import java.util.*;
@Service
public class EquipoService {
    private final EquipoRepository registros;
    public EquipoService(EquipoRepository registros) {this.registros=registros;}
    @Transactional(readOnly=true) public Equipo buscar(UUID id) {return registros.buscar(id).orElseThrow(()->new FalloApi(404,"NO_ENCONTRADO","El registro ya no está disponible."));}
    @Transactional(readOnly=true) public PaginaEquipo listar(UUID padre,int pagina,int tamano) {
        ReglasCatalogo.pagina(pagina,tamano);return new PaginaEquipo(registros.listar(padre,pagina,tamano),pagina,tamano,registros.total(padre));
    }
    @Transactional public Equipo guardar(UUID id,EquipoSolicitud datos) {
        
        String nombre=ReglasCatalogo.nombre(datos.nombre());
        if(id!=null) {
            var anterior=buscar(id);ReglasCatalogo.version(datos.version());
            if(!anterior.localId().equals(datos.localId())) throw new FalloApi(400,"PADRE_INMUTABLE","No se puede mover un registro a otro local.");
            if(anterior.version()!=datos.version()) throw ReglasCatalogo.conflicto();
        } else if(datos.version()!=null) throw new FalloApi(400,"VERSION_INVALIDA","Un registro nuevo no lleva versión.");
        if(!registros.existePadre(datos.localId())) throw new FalloApi(400,"REFERENCIA_INVALIDA","El local elegido ya no está disponible.",Map.of("localId","Selecciona otro local."));
        UUID destino=id==null?UUID.randomUUID():id;
        try {
            if(id==null) registros.crear(destino,nombre,ReglasCatalogo.normalizado(nombre),datos);
            else if(!registros.editar(id,nombre,ReglasCatalogo.normalizado(nombre),datos)) throw ReglasCatalogo.conflicto();
        } catch(DuplicateKeyException error) {throw new FalloApi(409,"NOMBRE_DUPLICADO","Ya existe ese nombre en el local.",Map.of("nombre","Usa otro nombre."));}
        catch(DataIntegrityViolationException error) {throw new FalloApi(409,"REFERENCIA_CAMBIO","La referencia cambió. Actualiza el catálogo.");}
        return buscar(destino);
    }
    @Transactional public void eliminar(UUID id,long version) {
        ReglasCatalogo.version(version);buscar(id);
        try {if(!registros.eliminar(id,version)) throw ReglasCatalogo.conflicto();}
        catch(DataIntegrityViolationException error) {throw ReglasCatalogo.relacionado();}
    }
}
