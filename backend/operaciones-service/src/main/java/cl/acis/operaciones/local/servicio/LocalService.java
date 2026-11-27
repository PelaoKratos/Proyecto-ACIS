package cl.acis.operaciones.local.servicio;
import cl.acis.operaciones.local.modelo.Local;
import cl.acis.operaciones.local.dto.*;
import cl.acis.operaciones.local.repositorio.LocalRepository;
import cl.acis.operaciones.catalogo.ReglasCatalogo;
import cl.acis.comun.web.FalloApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.*;
import java.util.*;
@Service
public class LocalService {
    private final LocalRepository registros;
    public LocalService(LocalRepository registros) {this.registros=registros;}
    @Transactional(readOnly=true) public Local buscar(UUID id) {return registros.buscar(id).orElseThrow(()->new FalloApi(404,"NO_ENCONTRADO","El registro ya no está disponible."));}
    @Transactional(readOnly=true) public PaginaLocal listar(UUID padre,int pagina,int tamano) {
        ReglasCatalogo.pagina(pagina,tamano);return new PaginaLocal(registros.listar(padre,pagina,tamano),pagina,tamano,registros.total(padre));
    }
    @Transactional public Local guardar(UUID id,LocalSolicitud datos) {
        if((datos.latitud()==null)!=(datos.longitud()==null) || (datos.latitud()!=null && (!Double.isFinite(datos.latitud()) || !Double.isFinite(datos.longitud()))))
            throw new FalloApi(400,"UBICACION_INVALIDA","Completa ambas coordenadas o deja ambas vacías.");
        String nombre=ReglasCatalogo.nombre(datos.nombre());
        if(id!=null) {
            var anterior=buscar(id);ReglasCatalogo.version(datos.version());
            if(!anterior.clienteId().equals(datos.clienteId())) throw new FalloApi(400,"PADRE_INMUTABLE","No se puede mover un registro a otro cliente.");
            if(anterior.version()!=datos.version()) throw ReglasCatalogo.conflicto();
        } else if(datos.version()!=null) throw new FalloApi(400,"VERSION_INVALIDA","Un registro nuevo no lleva versión.");
        if(!registros.existePadre(datos.clienteId())) throw new FalloApi(400,"REFERENCIA_INVALIDA","El cliente elegido ya no está disponible.",Map.of("clienteId","Selecciona otro cliente."));
        UUID destino=id==null?UUID.randomUUID():id;
        try {
            if(id==null) registros.crear(destino,nombre,ReglasCatalogo.normalizado(nombre),datos);
            else if(!registros.editar(id,nombre,ReglasCatalogo.normalizado(nombre),datos)) throw ReglasCatalogo.conflicto();
        } catch(DuplicateKeyException error) {throw new FalloApi(409,"NOMBRE_DUPLICADO","Ya existe ese nombre en el cliente.",Map.of("nombre","Usa otro nombre."));}
        catch(DataIntegrityViolationException error) {throw new FalloApi(409,"REFERENCIA_CAMBIO","La referencia cambió. Actualiza el catálogo.");}
        return buscar(destino);
    }
    @Transactional public void eliminar(UUID id,long version) {
        ReglasCatalogo.version(version);buscar(id);
        try {if(!registros.eliminar(id,version)) throw ReglasCatalogo.conflicto();}
        catch(DataIntegrityViolationException error) {throw ReglasCatalogo.relacionado();}
    }
}
