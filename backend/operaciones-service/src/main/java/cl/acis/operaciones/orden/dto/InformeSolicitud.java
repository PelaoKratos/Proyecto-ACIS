package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
public record InformeSolicitud(@Size(max = 2000) String diagnostico, @Size(max = 2000) String actividad,
    @Size(max = 2000) String materiales, @Size(max = 2000) String fotoEvidencia, @NotNull Boolean finalizar,
    @NotNull @PositiveOrZero Long version) { }
