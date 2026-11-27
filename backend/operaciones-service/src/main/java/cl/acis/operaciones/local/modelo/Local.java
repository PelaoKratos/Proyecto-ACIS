package cl.acis.operaciones.local.modelo;
import java.util.UUID;
import java.time.OffsetDateTime;
public record Local(UUID id, UUID clienteId, String nombre, String direccion, Double latitud, Double longitud, long version) { }
