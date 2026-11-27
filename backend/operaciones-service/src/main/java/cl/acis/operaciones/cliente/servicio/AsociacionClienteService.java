package cl.acis.operaciones.cliente.servicio;

import cl.acis.comun.modelo.Rol;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.cliente.dto.CuentaClienteSolicitud;
import cl.acis.operaciones.cliente.modelo.Cliente;
import cl.acis.operaciones.cliente.repositorio.ClienteRepository;
import cl.acis.operaciones.seguridad.cliente.DirectorioRemoto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import java.util.*;

@Service
public class AsociacionClienteService {
    private final ClienteRepository clientes;
    private final DirectorioRemoto directorio;
    public AsociacionClienteService(ClienteRepository clientes,DirectorioRemoto directorio) { this.clientes=clientes;this.directorio=directorio; }
    @Transactional
    public Cliente asociar(UUID id,CuentaClienteSolicitud datos,String token) {
        var cliente=clientes.bloquear(id).orElseThrow(()->new FalloApi(404,"CLIENTE_NO_EXISTE","El cliente ya no está disponible."));
        if(cliente.version()!=datos.version()) throw new FalloApi(409,"VERSION_ANTIGUA","Actualiza el cliente antes de asociarlo.");
        if(Objects.equals(cliente.usuarioId(),datos.usuarioId())) return cliente;
        if(cliente.usuarioId()!=null && clientes.tieneOrdenes(id)) throw new FalloApi(409,"CLIENTE_CON_ORDENES","No se puede cambiar la cuenta de un cliente con órdenes. Se conserva su historial.");
        if(datos.usuarioId()!=null) {
            var cuenta=directorio.buscar(token,datos.usuarioId());
            if(cuenta.rol()!=Rol.CLIENTE) throw new FalloApi(400,"ROL_INVALIDO","Selecciona una cuenta de cliente.",Map.of("usuarioId","La cuenta debe tener rol Cliente."));
        }
        try { clientes.asociar(id,datos.usuarioId(),datos.version()); }
        catch(DuplicateKeyException error) { throw new FalloApi(409,"CUENTA_ASOCIADA","Esa cuenta ya está asociada a otro cliente."); }
        return clientes.buscar(id).orElseThrow();
    }
}
