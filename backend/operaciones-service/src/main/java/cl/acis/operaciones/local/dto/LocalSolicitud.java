package cl.acis.operaciones.local.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;
import java.time.OffsetDateTime;
public record LocalSolicitud(@NotNull UUID clienteId, @NotBlank @Size(max=120) String nombre,
    @Size(max=240) String direccion, @DecimalMin("-90") @DecimalMax("90") Double latitud, @DecimalMin("-180") @DecimalMax("180") Double longitud, @PositiveOrZero Long version) { }
