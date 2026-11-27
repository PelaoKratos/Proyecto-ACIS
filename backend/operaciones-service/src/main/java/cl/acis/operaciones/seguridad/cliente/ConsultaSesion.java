package cl.acis.operaciones.seguridad.cliente;

import cl.acis.operaciones.seguridad.modelo.CuentaRemota;

public interface ConsultaSesion {
    CuentaRemota consultar(String token);
}
