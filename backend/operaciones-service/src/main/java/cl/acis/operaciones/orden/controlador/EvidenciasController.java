package cl.acis.operaciones.orden.controlador;

import cl.acis.operaciones.orden.modelo.Orden;
import cl.acis.operaciones.orden.servicio.EvidenciasService;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/ordenes/{ordenId}/evidencias")
public class EvidenciasController {
    private final EvidenciasService servicio;
    public EvidenciasController(EvidenciasService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<EvidenciasService.Referencia> listar(@PathVariable UUID ordenId, @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.listar(ordenId, actor);
    }

    @GetMapping("/{fotoId}")
    public ResponseEntity<byte[]> descargar(@PathVariable UUID ordenId, @PathVariable UUID fotoId, @AuthenticationPrincipal CuentaRemota actor) {
        var foto = servicio.descargar(ordenId, fotoId, actor);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(foto.tipoContenido()))
            .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff").body(foto.contenido());
    }

    @PostMapping(consumes = {"image/jpeg", "image/png"})
    public ResponseEntity<Orden> agregar(@PathVariable UUID ordenId, @RequestParam long version,
        HttpServletRequest peticion, @AuthenticationPrincipal CuentaRemota actor) throws IOException {
        // Lectura acotada incluso si no llega Content-Length o se usa transferencia fragmentada.
        byte[] datos = peticion.getInputStream().readNBytes(EvidenciasService.LIMITE_BYTES + 1);
        var orden = servicio.agregar(ordenId, version, datos,
            MediaType.parseMediaType(peticion.getContentType()).getType() + "/" + MediaType.parseMediaType(peticion.getContentType()).getSubtype(), actor);
        return ResponseEntity.status(201).body(orden);
    }

    @DeleteMapping("/{fotoId}")
    public Orden eliminar(@PathVariable UUID ordenId, @PathVariable UUID fotoId, @RequestParam long version,
        @AuthenticationPrincipal CuentaRemota actor) {
        return servicio.eliminar(ordenId, fotoId, version, actor);
    }
}
