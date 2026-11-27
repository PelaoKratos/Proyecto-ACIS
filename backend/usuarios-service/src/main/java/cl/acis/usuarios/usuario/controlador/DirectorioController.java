package cl.acis.usuarios.usuario.controlador;

import cl.acis.comun.modelo.*;
import cl.acis.usuarios.usuario.servicio.DirectorioService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/directorio")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','PLANIFICADOR')")
public class DirectorioController {
    private final DirectorioService directorio;
    public DirectorioController(DirectorioService directorio) { this.directorio=directorio; }
    @GetMapping public PaginaDirectorio listar(@RequestParam Rol rol,@RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="100") int tamano) {
        return directorio.listar(rol,pagina,tamano);
    }
    @GetMapping("/{id}") public CuentaReferencia buscar(@PathVariable UUID id) { return directorio.buscar(id); }
}
