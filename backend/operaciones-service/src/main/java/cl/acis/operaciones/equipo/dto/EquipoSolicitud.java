package cl.acis.operaciones.equipo.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;
import java.time.OffsetDateTime;
public record EquipoSolicitud(@NotNull UUID localId, @NotBlank @Size(max=120) String nombre,
    @NotBlank @Size(max=120) String tipo, @Size(max=240) String ubicacion, boolean esExterior, OffsetDateTime ultimaMantencion, @PositiveOrZero Long version) { }
