package cl.acis.operaciones.cliente.dto;

import jakarta.validation.constraints.*;

public record EditarClienteSolicitud(
    @NotBlank(message = "Ingresa el nombre del cliente.") @Size(max = 120, message = "Usa hasta 120 caracteres.") String nombre,
    @Min(1) @Max(720) Integer horasLlegada, @Min(1) @Max(720) Integer horasResolucion,
    @NotNull @PositiveOrZero Long version) { }
