package cl.acis.comun.modelo;

import java.util.UUID;

public record CuentaReferencia(UUID id, String nombre, String correo, Rol rol, boolean activo) { }
