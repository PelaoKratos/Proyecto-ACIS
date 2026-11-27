package cl.acis.operaciones.local.controlador;
import cl.acis.operaciones.local.modelo.Local;
import cl.acis.operaciones.local.dto.*;
import cl.acis.operaciones.local.servicio.LocalService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.UUID;
import java.net.URI;
@RestController
@RequestMapping("/api/v1/locales")
public class LocalController {
    private final LocalService servicio;
    public LocalController(LocalService servicio) {this.servicio=servicio;}
    @GetMapping public PaginaLocal listar(@RequestParam(required=false) UUID clienteId,@RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="20") int tamano) {return servicio.listar(clienteId,pagina,tamano);}
    @GetMapping("/{id}") public Local buscar(@PathVariable UUID id) {return servicio.buscar(id);}
    @PostMapping public ResponseEntity<Local> crear(@Valid @RequestBody LocalSolicitud datos) {var nuevo=servicio.guardar(null,datos);return ResponseEntity.created(URI.create("/api/v1/locales/"+nuevo.id())).body(nuevo);}
    @PutMapping("/{id}") public Local editar(@PathVariable UUID id,@Valid @RequestBody LocalSolicitud datos) {return servicio.guardar(id,datos);}
    @DeleteMapping("/{id}") public ResponseEntity<Void> eliminar(@PathVariable UUID id,@RequestParam long version) {servicio.eliminar(id,version);return ResponseEntity.noContent().build();}
}
