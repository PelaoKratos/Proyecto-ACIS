package cl.acis.operaciones.orden.controlador;

import cl.acis.operaciones.orden.dto.*;
import cl.acis.operaciones.orden.modelo.Orden;
import cl.acis.operaciones.orden.servicio.OrdenService;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import java.util.UUID;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/ordenes")
public class OrdenController {
    private final OrdenService servicio;

    public OrdenController(OrdenService servicio) { this.servicio = servicio; }

    @GetMapping
    public PaginaOrdenes listar(@AuthenticationPrincipal CuentaRemota actor, @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
        return servicio.listar(actor, pagina, tamano);
    }

    @GetMapping("/{id}")
    public Orden buscar(@PathVariable UUID id, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.buscar(id, actor);
    }

    @PostMapping
    public ResponseEntity<Orden> crear(@Valid @RequestBody CrearOrdenSolicitud datos, @AuthenticationPrincipal CuentaRemota actor, @RequestHeader("Authorization") String token) {
        var orden = servicio.crear(datos, actor, token.substring(7));
        return ResponseEntity.created(URI.create("/api/v1/ordenes/" + orden.id())).body(orden);
    }

    @PutMapping("/{id}")
    public Orden editar(@PathVariable UUID id, @Valid @RequestBody EditarOrdenSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.editar(id, datos, actor);
    }

    @PutMapping("/{id}/asignacion")
    public Orden asignar(@PathVariable UUID id, @Valid @RequestBody AsignacionSolicitud datos, @AuthenticationPrincipal CuentaRemota actor, @RequestHeader("Authorization") String token) {
        return servicio.asignar(id, datos, actor, token.substring(7));
    }

    @PutMapping("/{id}/respuesta")
    public Orden responderTecnico(@PathVariable UUID id, @Valid @RequestBody RespuestaTecnicoSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.responderTecnico(id, datos, actor);
    }

    @PutMapping("/{id}/rechazo")
    public ResponseEntity<Void> rechazar(@PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal CuentaRemota actor) {
        cl.acis.operaciones.catalogo.ReglasCatalogo.version(version);
        servicio.rechazar(id, version, actor);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/visita")
    public Orden iniciarVisita(@PathVariable UUID id, @Valid @RequestBody VisitaSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.iniciarVisita(id, datos, actor);
    }

    @PutMapping("/{id}/informe")
    public Orden guardarInforme(@PathVariable UUID id, @Valid @RequestBody InformeSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.guardarInforme(id, datos, actor);
    }

    @PutMapping("/{id}/revision")
    public Orden revisarCliente(@PathVariable UUID id, @Valid @RequestBody RevisionClienteSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.revisarCliente(id, datos, actor);
    }

    @PutMapping("/{id}/subsanacion")
    public Orden subsanacionTecnico(@PathVariable UUID id, @Valid @RequestBody SubsanacionSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.subsanacionTecnico(id, datos, actor);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal CuentaRemota actor) {
        servicio.eliminar(id, version, actor);
        return ResponseEntity.noContent().build();
    }
}
