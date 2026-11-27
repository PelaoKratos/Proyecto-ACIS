package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
public record RevisionClienteSolicitud(@NotNull Boolean aprobar, @Size(max = 2000) String observacion, @NotNull @PositiveOrZero Long version) { }
