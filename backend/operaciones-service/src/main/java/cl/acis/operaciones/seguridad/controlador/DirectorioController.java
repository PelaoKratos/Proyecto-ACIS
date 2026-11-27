package cl.acis.operaciones.seguridad.controlador;

import cl.acis.comun.modelo.*;
import cl.acis.operaciones.seguridad.cliente.DirectorioRemoto;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/directorio")
public class DirectorioController {
    private final DirectorioRemoto directorio;
    public DirectorioController(DirectorioRemoto directorio) { this.directorio=directorio; }
    @GetMapping public PaginaDirectorio listar(@RequestHeader("Authorization") String autorizacion,@RequestParam Rol rol,@RequestParam(defaultValue="0") int pagina) {
        return directorio.listar(autorizacion.substring(7),rol,pagina);
    }
}
