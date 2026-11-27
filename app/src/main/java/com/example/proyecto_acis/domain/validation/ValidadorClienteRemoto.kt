package com.example.proyecto_acis.domain.validation

import com.example.proyecto_acis.domain.model.operaciones.DatosClienteRemoto

object ValidadorClienteRemoto {
    fun validar(datos: DatosClienteRemoto): Map<String, String> = buildMap {
        ValidadorCuenta.nombre(datos.nombre)?.let { put("nombre", if (datos.nombre.isBlank()) "Ingresa el nombre del cliente." else it) }
        if (datos.horasLlegada.isBlank() && datos.horasResolucion.isBlank()) return@buildMap
        val llegada = datos.horasLlegada.trim().toIntOrNull()
        val resolucion = datos.horasResolucion.trim().toIntOrNull()
        if (llegada == null || llegada !in 1..720) put("horasLlegada", "Ingresa entre 1 y 720 horas.")
        if (resolucion == null || resolucion !in 1..720) put("horasResolucion", "Ingresa entre 1 y 720 horas.")
        if (isEmpty() && llegada != null && resolucion != null && resolucion < llegada)
            put("horasResolucion", "Debe ser igual o mayor al plazo de llegada.")
    }
}
