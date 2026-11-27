package cl.acis.operaciones.equipo.modelo;
import java.util.UUID;
import java.time.OffsetDateTime;
public record Equipo(UUID id, UUID localId, String nombre, String tipo, String ubicacion, boolean esExterior, OffsetDateTime ultimaMantencion, long version) { }
