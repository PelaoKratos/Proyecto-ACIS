package cl.acis.usuarios.usuario.servicio;

import cl.acis.comun.modelo.*;
import cl.acis.comun.web.FalloApi;
import cl.acis.usuarios.usuario.modelo.Usuario;
import cl.acis.usuarios.usuario.repositorio.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DirectorioService {
    private final UsuarioRepository usuarios;
    public DirectorioService(UsuarioRepository usuarios) { this.usuarios = usuarios; }
    public PaginaDirectorio listar(Rol rol, int pagina, int tamano) {
        if (rol != Rol.CLIENTE && rol != Rol.TECNICO) throw new FalloApi(400,"ROL_INVALIDO","Selecciona cliente o técnico.");
        if (pagina < 0 || tamano < 1 || tamano > 100) throw new FalloApi(400,"PAGINA_INVALIDA","Revisa la página y su tamaño.");
        return new PaginaDirectorio(usuarios.directorio(rol,pagina,tamano).stream().map(this::referencia).toList(),pagina,tamano,usuarios.totalDirectorio(rol));
    }
    public CuentaReferencia buscar(UUID id) {
        Usuario usuario = usuarios.porId(id).filter(u -> u.activo() && (u.rol()==Rol.CLIENTE || u.rol()==Rol.TECNICO))
            .orElseThrow(() -> new FalloApi(404,"CUENTA_NO_DISPONIBLE","La cuenta no está disponible en el directorio."));
        return referencia(usuario);
    }
    private CuentaReferencia referencia(Usuario u) { return new CuentaReferencia(u.id(),u.nombre(),u.correo(),u.rol(),u.activo()); }
}
