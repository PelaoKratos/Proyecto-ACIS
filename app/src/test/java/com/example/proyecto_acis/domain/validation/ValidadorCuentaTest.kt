package com.example.proyecto_acis.domain.validation

import com.example.proyecto_acis.data.remote.cuenta.ClienteCuentas
import com.example.proyecto_acis.domain.model.cuenta.FalloCuenta
import org.junit.Assert.*
import org.junit.Test

class ValidadorCuentaTest {
    @Test fun nombreYCorreoTienenLimitesYErroresComprensibles() {
        assertNotNull(ValidadorCuenta.nombre(" ")); assertNotNull(ValidadorCuenta.nombre("a".repeat(121)))
        assertNull(ValidadorCuenta.nombre("Matías Guerra"))
        listOf("", "usuario", "a@", "a b@correo.cl").forEach { assertNotNull(ValidadorCuenta.correo(it)) }
        assertNull(ValidadorCuenta.correo(" cuenta@correo.cl "))
    }
    @Test fun claveRespetaElLimiteUtf8DelServidor() {
        assertNotNull(ValidadorCuenta.clave(" ".repeat(8)))
        assertNotNull(ValidadorCuenta.clave("1234567"))
        assertNotNull(ValidadorCuenta.clave("a".repeat(65)))
        assertNotNull(ValidadorCuenta.clave("ñ".repeat(37)))
        assertNull(ValidadorCuenta.clave("ñ".repeat(36)))
        assertNull(ValidadorCuenta.clave(" clave segura "))
    }
    @Test fun codigoDebeEstarCompleto() {
        assertNotNull(ValidadorCuenta.codigo("codigo"))
        assertNull(ValidadorCuenta.codigo("a".repeat(41) + "_-"))
    }
    @Test fun conexionDeEntregaExigeHttpsSinCredencialesNiRutas() {
        listOf("http://localhost:8081", "https://cuenta:clave@ejemplo.cl", "https://ejemplo.cl/api", "https://ejemplo.cl/?token=a",
            "https://ejemplo.cl/#seccion", "no es una url").forEach { direccion ->
            try { ClienteCuentas.direccion(direccion, false); fail("Debe rechazar $direccion") } catch (_: FalloCuenta) { }
        }
        assertEquals("https://ejemplo.cl/", ClienteCuentas.direccion(" https://ejemplo.cl ", false))
    }
    @Test fun desarrolloAdmiteDireccionLocalDeEmulador() {
        assertEquals("http://10.0.2.2:8081/", ClienteCuentas.direccion("http://10.0.2.2:8081", true))
    }
}
