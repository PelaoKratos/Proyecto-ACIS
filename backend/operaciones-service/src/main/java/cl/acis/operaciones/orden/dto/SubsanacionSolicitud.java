package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
public record SubsanacionSolicitud(@NotBlank @Size(max = 2000) String respuesta, @NotNull @PositiveOrZero Long version) { }
