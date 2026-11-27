package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record AsignacionSolicitud(UUID tecnicoId,@NotNull @PositiveOrZero Long version) { }
