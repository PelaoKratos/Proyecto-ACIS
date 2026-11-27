package cl.acis.operaciones.orden.modelo;
import java.util.UUID;
import java.time.OffsetDateTime;

public record Orden(UUID id, String codigo, UUID equipoId, UUID clienteId, UUID localId, String clienteNombre,
    String localNombre, String equipoNombre, String direccion, Double latitud, Double longitud, String descripcion,
    OffsetDateTime fechaProgramada, TipoTrabajo tipo, Prioridad prioridad, EstadoOrden estado,
    UUID tecnicoId, String tecnicoNombre, Integer horasLlegada, Integer horasResolucion,
    OffsetDateTime checkIn, String ubicacionCheckIn, OffsetDateTime checkOut,
    String diagnostico, String actividad, String materiales,
    String observacionCliente, String respuestaTecnico, OffsetDateTime fechaConformidad, String fotoEvidencia,
    long version) {
    public Orden sinBorrador() {
        return new Orden(id, codigo, equipoId, clienteId, localId, clienteNombre, localNombre, equipoNombre,
            direccion, latitud, longitud, descripcion, fechaProgramada, tipo, prioridad, estado, tecnicoId,
            tecnicoNombre, horasLlegada, horasResolucion, checkIn, ubicacionCheckIn, checkOut,
            null, null, null, observacionCliente, respuestaTecnico, fechaConformidad, null, version);
    }
}
