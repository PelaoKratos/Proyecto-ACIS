package cl.acis.operaciones.equipo.controlador;
import cl.acis.operaciones.equipo.modelo.Equipo;
import cl.acis.operaciones.equipo.dto.*;
import cl.acis.operaciones.equipo.servicio.EquipoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.UUID;
import java.net.URI;
@RestController
@RequestMapping("/api/v1/equipos")
public class EquipoController {
    private final EquipoService servicio;
    public EquipoController(EquipoService servicio) {this.servicio=servicio;}
    @GetMapping public PaginaEquipo listar(@RequestParam(required=false) UUID localId,@RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="20") int tamano) {return servicio.listar(localId,pagina,tamano);}
    @GetMapping("/{id}") public Equipo buscar(@PathVariable UUID id) {return servicio.buscar(id);}
    @PostMapping public ResponseEntity<Equipo> crear(@Valid @RequestBody EquipoSolicitud datos) {var nuevo=servicio.guardar(null,datos);return ResponseEntity.created(URI.create("/api/v1/equipos/"+nuevo.id())).body(nuevo);}
    @PutMapping("/{id}") public Equipo editar(@PathVariable UUID id,@Valid @RequestBody EquipoSolicitud datos) {return servicio.guardar(id,datos);}
    @DeleteMapping("/{id}") public ResponseEntity<Void> eliminar(@PathVariable UUID id,@RequestParam long version) {servicio.eliminar(id,version);return ResponseEntity.noContent().build();}
}
