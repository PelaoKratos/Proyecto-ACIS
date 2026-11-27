package cl.acis.operaciones.cliente.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record CuentaClienteSolicitud(UUID usuarioId, @NotNull @PositiveOrZero Long version) { }
