package cl.acis.operaciones.orden.servicio;

import cl.acis.comun.modelo.Rol;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.catalogo.ReglasCatalogo;
import cl.acis.operaciones.orden.modelo.EstadoOrden;
import cl.acis.operaciones.orden.modelo.Orden;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;

/** Valida permisos y versiones al guardar, consultar o retirar fotografías de una orden. */
@Service
public class EvidenciasService {
    public static final int LIMITE_BYTES = 3 * 1024 * 1024;
    private final OrdenService ordenes;
    private final JdbcTemplate jdbc;
    public record Referencia(UUID id, String tipoContenido) { }
    public record Imagen(byte[] contenido, String tipoContenido) { }

    public EvidenciasService(OrdenService ordenes, JdbcTemplate jdbc) { this.ordenes = ordenes; this.jdbc = jdbc; }

    private Orden consultar(UUID ordenId, CuentaRemota actor) {
        var orden = ordenes.buscar(ordenId, actor);
        if (actor.rol() == Rol.CLIENTE && orden.estado() == EstadoOrden.EN_VISITA)
            throw new FalloApi(404, "EVIDENCIA_NO_DISPONIBLE", "Las fotografías estarán disponibles al enviar el informe.");
        return orden;
    }

    /** Lista referencias de fotos sin exponer su contenido binario. */
    @Transactional(readOnly = true)
    public List<Referencia> listar(UUID ordenId, CuentaRemota actor) {
        consultar(ordenId, actor);
        return jdbc.query("SELECT id,tipo_contenido FROM ordenes_fotos WHERE orden_id=? AND contenido IS NOT NULL ORDER BY creado_en,id",
            (rs, n) -> new Referencia(rs.getObject("id", UUID.class), rs.getString("tipo_contenido")), ordenId);
    }

    /** Descarga una foto solo si el usuario puede consultar la orden asociada. */
    @Transactional(readOnly = true)
    public Imagen descargar(UUID ordenId, UUID fotoId, CuentaRemota actor) {
        consultar(ordenId, actor);
        return jdbc.query("SELECT contenido,tipo_contenido FROM ordenes_fotos WHERE orden_id=? AND id=? AND contenido IS NOT NULL",
            (rs, n) -> new Imagen(rs.getBytes("contenido"), rs.getString("tipo_contenido")), ordenId, fotoId).stream().findFirst()
            .orElseThrow(() -> new FalloApi(404, "EVIDENCIA_NO_DISPONIBLE", "La fotografía no está disponible."));
    }

    /** Exige al técnico asignado y bloquea la versión de la orden antes de cambiar sus fotos. */
    private void modificar(UUID ordenId, long version, CuentaRemota actor) {
        ReglasCatalogo.version(version);
        var orden = ordenes.buscar(ordenId, actor);
        if (actor.rol() != Rol.TECNICO || !actor.id().equals(orden.tecnicoId()))
            throw new FalloApi(403, "ACCESO_DENEGADO", "Solo el técnico asignado puede modificar las fotografías.");
        // El incremento bloquea la fila y coordina fotos, borradores y envío del informe.
        if (jdbc.update("UPDATE ordenes SET version=version+1 WHERE id=? AND version=? AND estado='EN_VISITA'", ordenId, version) != 1)
            throw ReglasCatalogo.conflicto();
    }

    /** Rechaza archivos vacíos, grandes, con tipo falso o dimensiones fuera del límite. */
    private void validar(byte[] datos, String tipo) {
        if (datos.length == 0 || datos.length > LIMITE_BYTES)
            throw new FalloApi(413, "FOTO_DEMASIADO_GRANDE", "Selecciona una fotografía de hasta 3 MB.");
        if (!Set.of("image/jpeg", "image/png").contains(tipo))
            throw new FalloApi(415, "TIPO_NO_ADMITIDO", "La fotografía debe ser JPEG o PNG.");
        try (var entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(datos))) {
            var lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) throw new IOException();
            var lector = lectores.next();
            try {
                lector.setInput(entrada);
                String formato = lector.getFormatName();
                if (!(tipo.equals("image/jpeg") && formato.equalsIgnoreCase("JPEG")) &&
                    !(tipo.equals("image/png") && formato.equalsIgnoreCase("PNG"))) throw new IOException();
                int ancho = lector.getWidth(0), alto = lector.getHeight(0);
                if (ancho <= 0 || alto <= 0 || ancho > 2048 || alto > 2048) throw new IOException();
                if (lector.read(0) == null) throw new IOException();
            } finally { lector.dispose(); }
        } catch (IOException | RuntimeException error) {
            throw new FalloApi(400, "FOTO_INVALIDA", "Usa una imagen JPEG o PNG válida de hasta 2048 × 2048 píxeles.");
        }
    }

    /** Valida y guarda una evidencia binaria si la orden permite cambios del técnico. */
    @Transactional
    public Orden agregar(UUID ordenId, long version, byte[] datos, String tipo, CuentaRemota actor) {
        modificar(ordenId, version, actor);
        validar(datos, tipo);
        if (jdbc.queryForObject("SELECT count(*) FROM ordenes_fotos WHERE orden_id=?", Integer.class, ordenId) >= 6)
            throw new FalloApi(409, "LIMITE_FOTOS", "Puedes adjuntar hasta seis fotografías por orden.");
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO ordenes_fotos(id,orden_id,url,contenido,tipo_contenido) VALUES (?,?,?,?,?)",
            id, ordenId, "/api/v1/ordenes/" + ordenId + "/evidencias/" + id, datos, tipo);
        return ordenes.buscar(ordenId, actor);
    }

    /** Retira la foto solicitada, preservando la transacción y el control de versión. */
    @Transactional
    public Orden eliminar(UUID ordenId, UUID fotoId, long version, CuentaRemota actor) {
        modificar(ordenId, version, actor);
        if (jdbc.update("DELETE FROM ordenes_fotos WHERE orden_id=? AND id=?", ordenId, fotoId) != 1)
            throw new FalloApi(404, "EVIDENCIA_NO_DISPONIBLE", "La fotografía no está disponible.");
        return ordenes.buscar(ordenId, actor);
    }
}
