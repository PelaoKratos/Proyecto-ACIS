package cl.acis.operaciones.seguridad.cliente;

import cl.acis.comun.modelo.*;
import java.util.UUID;

public interface DirectorioRemoto {
    CuentaReferencia buscar(String token, UUID id);
    PaginaDirectorio listar(String token, Rol rol, int pagina);
}
