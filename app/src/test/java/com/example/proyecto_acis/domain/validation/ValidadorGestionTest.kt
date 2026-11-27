package com.example.proyecto_acis.domain.validation

import com.example.proyecto_acis.domain.model.operaciones.*
import org.junit.Assert.*
import org.junit.Test
import java.util.*

class ValidadorGestionTest {
    @Test fun localRequiereClienteNombreYCoordenadasCompletas() {
        assertTrue(ValidadorGestion.validar(SeccionGestion.LOCALES, FormularioGestion()).keys.containsAll(listOf("padreId", "nombre")))
        val f = FormularioGestion(padreId = "cliente", nombre = "Local", latitud = "-36.82")
        assertTrue(ValidadorGestion.validar(SeccionGestion.LOCALES, f).containsKey("longitud"))
        assertTrue(ValidadorGestion.validar(SeccionGestion.LOCALES, f.copy(longitud = "-73.05")).isEmpty())
    }
    @Test fun noAceptaCoordenadasFueraDeRangoNiNoFinitas() {
        for (valor in listOf("NaN", "Infinity", "91", "texto"))
            assertTrue(ValidadorGestion.validar(SeccionGestion.LOCALES, FormularioGestion(padreId = "c", nombre = "Local", latitud = valor, longitud = "0")).containsKey("latitud"))
    }
    @Test fun equipoRequiereLocalNombreYTipo() {
        assertTrue(ValidadorGestion.validar(SeccionGestion.EQUIPOS, FormularioGestion(padreId = "local", nombre = "Equipo")).containsKey("tipo"))
        assertTrue(ValidadorGestion.validar(SeccionGestion.EQUIPOS, FormularioGestion(padreId = "local", nombre = "Equipo", tipoEquipo = "Frío")).isEmpty())
    }
    @Test fun ordenRequiereEquipoYDescripcionConLimite() {
        assertTrue(ValidadorGestion.validar(SeccionGestion.ORDENES, FormularioGestion()).containsKey("descripcion"))
        assertTrue(ValidadorGestion.validar(SeccionGestion.ORDENES, FormularioGestion(padreId = "e", descripcion = "a".repeat(2001))).isNotEmpty())
        assertTrue(ValidadorGestion.validar(SeccionGestion.ORDENES, FormularioGestion(padreId = "e", descripcion = "Revisar frío")).isEmpty())
    }
    @Test fun fechaMantieneElInstanteSinDependerDeLaZonaDelTelefono() {
        val anterior = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val instante = FechaRemota.millis("2026-11-28T10:30:00-03:00")
            assertEquals("2026-11-28T13:30:00Z", FechaRemota.iso(instante))
            assertEquals("28/11/2026 10:30", FechaRemota.texto(instante))
            assertEquals(instante, FechaRemota.millis("2026-11-28T13:30:00.000Z"))
        } finally { TimeZone.setDefault(anterior) }
    }
    @Test fun horaInexistentePorCambioHorarioNoSeNormalizaEnSilencio() {
        val c = FechaRemota.calendario(FechaRemota.millis("2026-09-06T12:00:00Z"))
        c.set(2026, Calendar.SEPTEMBER, 6, 0, 30)
        try { c.timeInMillis; fail("La hora de cambio horario no debe ajustarse silenciosamente") } catch (_: IllegalArgumentException) { }
    }
}
