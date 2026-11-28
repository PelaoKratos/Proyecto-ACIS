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

/** Publica los endpoints REST autenticados para el ciclo de órdenes de trabajo. */
@RestController
@RequestMapping("/api/v1/ordenes")
public class OrdenController {
    private final OrdenService servicio;

    public OrdenController(OrdenService servicio) { this.servicio = servicio; }

    /** Lista órdenes visibles para el usuario actual con paginación. */
    @GetMapping
    public PaginaOrdenes listar(@AuthenticationPrincipal CuentaRemota actor, @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
        return servicio.listar(actor, pagina, tamano);
    }

    /** Devuelve el detalle de una orden dentro del ámbito autorizado. */
    @GetMapping("/{id}")
    public Orden buscar(@PathVariable UUID id, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.buscar(id, actor);
    }

    /** Crea una orden y responde con su ubicación REST recién creada. */
    @PostMapping
    public ResponseEntity<Orden> crear(@Valid @RequestBody CrearOrdenSolicitud datos, @AuthenticationPrincipal CuentaRemota actor, @RequestHeader("Authorization") String token) {
        var orden = servicio.crear(datos, actor, token.substring(7));
        return ResponseEntity.created(URI.create("/api/v1/ordenes/" + orden.id())).body(orden);
    }

    /** Actualiza los datos editables de una orden antes de iniciar la visita. */
    @PutMapping("/{id}")
    public Orden editar(@PathVariable UUID id, @Valid @RequestBody EditarOrdenSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.editar(id, datos, actor);
    }

    /** Asigna o reasigna la orden a un técnico validado por el directorio de usuarios. */
    @PutMapping("/{id}/asignacion")
    public Orden asignar(@PathVariable UUID id, @Valid @RequestBody AsignacionSolicitud datos, @AuthenticationPrincipal CuentaRemota actor, @RequestHeader("Authorization") String token) {
        return servicio.asignar(id, datos, actor, token.substring(7));
    }

    /** Registra aceptación o postergación de la orden por parte del técnico. */
    @PutMapping("/{id}/respuesta")
    public Orden responderTecnico(@PathVariable UUID id, @Valid @RequestBody RespuestaTecnicoSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.responderTecnico(id, datos, actor);
    }

    /** Registra el rechazo del técnico y deja la orden disponible para reasignación. */
    @PutMapping("/{id}/rechazo")
    public ResponseEntity<Void> rechazar(@PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal CuentaRemota actor) {
        cl.acis.operaciones.catalogo.ReglasCatalogo.version(version);
        servicio.rechazar(id, version, actor);
        return ResponseEntity.noContent().build();
    }

    /** Registra el inicio de visita y los datos de llegada del técnico. */
    @PutMapping("/{id}/visita")
    public Orden iniciarVisita(@PathVariable UUID id, @Valid @RequestBody VisitaSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.iniciarVisita(id, datos, actor);
    }

    /** Guarda el informe o borrador de la atención técnica. */
    @PutMapping("/{id}/informe")
    public Orden guardarInforme(@PathVariable UUID id, @Valid @RequestBody InformeSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.guardarInforme(id, datos, actor);
    }

    /** Registra la aprobación del cliente o una observación para el técnico. */
    @PutMapping("/{id}/revision")
    public Orden revisarCliente(@PathVariable UUID id, @Valid @RequestBody RevisionClienteSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.revisarCliente(id, datos, actor);
    }

    /** Registra la respuesta del técnico a una observación del cliente. */
    @PutMapping("/{id}/subsanacion")
    public Orden subsanacionTecnico(@PathVariable UUID id, @Valid @RequestBody SubsanacionSolicitud datos, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.subsanacionTecnico(id, datos, actor);
    }

    /** Elimina una orden cuando su estado y versión permiten hacerlo. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal CuentaRemota actor) {
        servicio.eliminar(id, version, actor);
        return ResponseEntity.noContent().build();
    }
}
