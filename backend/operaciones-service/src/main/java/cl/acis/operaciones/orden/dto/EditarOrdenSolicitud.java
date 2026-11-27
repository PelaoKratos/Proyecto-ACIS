package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
import cl.acis.operaciones.orden.modelo.*;
import java.util.UUID;
import java.time.OffsetDateTime;
public record EditarOrdenSolicitud(@NotNull UUID equipoId,@NotBlank @Size(max=2000) String descripcion,
    @NotNull OffsetDateTime fechaProgramada,@NotNull TipoTrabajo tipo,@NotNull Prioridad prioridad,@NotNull @PositiveOrZero Long version) { }
