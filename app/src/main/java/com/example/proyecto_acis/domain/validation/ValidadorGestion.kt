package com.example.proyecto_acis.domain.validation

import com.example.proyecto_acis.domain.model.operaciones.*
import java.text.SimpleDateFormat
import java.util.*

object FechaRemota {
    fun iso(millis: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))
    fun millis(iso: String): Long {
        val formato = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).apply { isLenient = false }
        return formato.parse(iso.substringBefore('.').let { if (iso.contains('.')) it + iso.substring(iso.indexOf('.')).replace(Regex("^\\.[0-9]+"), "") else iso })?.time
            ?: throw IllegalArgumentException("Fecha no válida")
    }
    fun calendario(millis: Long): Calendar = Calendar.getInstance(TimeZone.getTimeZone("America/Santiago")).apply { timeInMillis = millis; isLenient = false }
    fun texto(millis: Long): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT)
        .apply { timeZone = TimeZone.getTimeZone("America/Santiago") }.format(Date(millis))
}

object ValidadorGestion {
    fun validar(seccion: SeccionGestion, f: FormularioGestion): Map<String, String> = buildMap {
        if (f.padreId.isBlank()) put("padreId", "Selecciona un registro del catálogo.")
        if (seccion == SeccionGestion.ORDENES) {
            if (f.descripcion.isBlank() || f.descripcion.trim().length > 2000) put("descripcion", "Describe el trabajo usando hasta 2000 caracteres.")
        } else {
            if (f.nombre.isBlank() || f.nombre.trim().length > 120) put("nombre", "Ingresa un nombre de hasta 120 caracteres.")
            if (seccion == SeccionGestion.EQUIPOS && (f.tipoEquipo.isBlank() || f.tipoEquipo.trim().length > 120)) put("tipo", "Ingresa el tipo de equipo, hasta 120 caracteres.")
            if (f.direccion.length > 240) put("direccion", "Usa hasta 240 caracteres.")
            if (f.ubicacion.length > 240) put("ubicacion", "Usa hasta 240 caracteres.")
            if (seccion == SeccionGestion.LOCALES && (f.latitud.isNotBlank() || f.longitud.isNotBlank())) {
                val lat = f.latitud.toDoubleOrNull(); val lon = f.longitud.toDoubleOrNull()
                if (lat == null || !lat.isFinite() || lat !in -90.0..90.0) put("latitud", "Ingresa una latitud entre -90 y 90.")
                if (lon == null || !lon.isFinite() || lon !in -180.0..180.0) put("longitud", "Ingresa una longitud entre -180 y 180.")
            }
        }
    }
}
