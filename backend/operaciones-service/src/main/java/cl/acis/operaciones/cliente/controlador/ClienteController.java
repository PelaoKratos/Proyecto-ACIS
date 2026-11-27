package cl.acis.operaciones.cliente.controlador;

import cl.acis.operaciones.cliente.dto.*;
import cl.acis.operaciones.cliente.modelo.Cliente;
import cl.acis.operaciones.cliente.servicio.ClienteService;
import cl.acis.operaciones.cliente.servicio.AsociacionClienteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {
    private final ClienteService clientes;
    private final AsociacionClienteService asociaciones;
    public ClienteController(ClienteService clientes,AsociacionClienteService asociaciones) { this.clientes = clientes;this.asociaciones=asociaciones; }
    @PutMapping("/{id}/cuenta")
    public Cliente asociar(@PathVariable UUID id,@Valid @RequestBody CuentaClienteSolicitud datos,@RequestHeader("Authorization") String autorizacion) {
        return asociaciones.asociar(id,datos,autorizacion.substring(7));
    }
    @GetMapping
    public PaginaClientes listar(@RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) { return clientes.listar(pagina, tamano); }
    @GetMapping("/{id}") public Cliente buscar(@PathVariable UUID id) { return clientes.buscar(id); }
    @PostMapping
    public ResponseEntity<Cliente> crear(@Valid @RequestBody ClienteSolicitud datos) {
        Cliente cliente = clientes.crear(datos);
        return ResponseEntity.created(URI.create("/api/v1/clientes/" + cliente.id())).body(cliente);
    }
    @PutMapping("/{id}")
    public Cliente editar(@PathVariable UUID id, @Valid @RequestBody EditarClienteSolicitud datos) { return clientes.editar(id, datos); }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id, @RequestParam long version) {
        clientes.eliminar(id, version);
        return ResponseEntity.noContent().build();
    }
}
