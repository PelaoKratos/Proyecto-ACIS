package cl.acis.operaciones.orden.dto;
import jakarta.validation.constraints.*;
public record VisitaSolicitud(@Size(max = 240) String ubicacionCheckIn, Double latitud, Double longitud, @NotNull @PositiveOrZero Long version) { }
