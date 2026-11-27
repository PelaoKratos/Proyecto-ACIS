package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
public record RespuestaTecnicoSolicitud(@NotNull Boolean aceptar, OffsetDateTime fechaProgramada, @NotNull @PositiveOrZero Long version) { }
