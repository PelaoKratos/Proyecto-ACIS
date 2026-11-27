package cl.acis.operaciones.seguridad.modelo;

import cl.acis.comun.modelo.Rol;
import java.util.UUID;

public record CuentaRemota(UUID id, String nombre, String correo, Rol rol, boolean activo, long version) { }
