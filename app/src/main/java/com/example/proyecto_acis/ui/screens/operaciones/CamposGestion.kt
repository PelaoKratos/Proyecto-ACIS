package com.example.proyecto_acis.ui.screens.operaciones

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.domain.validation.FechaRemota
import java.util.Calendar

data class OpcionGestion(val id: String, val texto: String)

@Composable
internal fun SeleccionGestion(etiqueta: String, valor: String, opciones: List<OpcionGestion>, enabled: Boolean,
    error: String? = null, onCambio: (String) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Text(etiqueta, style = MaterialTheme.typography.labelLarge)
    OutlinedButton(onClick = { abierto = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(opciones.firstOrNull { it.id == valor }?.texto ?: "Seleccionar $etiqueta")
    }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    if (abierto) AlertDialog(onDismissRequest = { abierto = false }, title = { Text(etiqueta) },
        text = {
            if (opciones.isEmpty()) Text("No hay opciones disponibles. Crea el registro o actualiza el catálogo.")
            else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(opciones.distinctBy { it.id }, key = { it.id }) { opcion ->
                    TextButton(onClick = { abierto = false; onCambio(opcion.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text((if (opcion.id == valor) "✓ " else "") + opcion.texto)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { abierto = false }) { Text("Cerrar") } })
}

@Composable
internal fun FechaGestion(millis: Long, enabled: Boolean, onFecha: (Long) -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    Text("Fecha y hora · Chile", style = MaterialTheme.typography.labelLarge)
    Text(FechaRemota.texto(millis))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(enabled = enabled, onClick = {
            val c = FechaRemota.calendario(millis)
            DatePickerDialog(context, { _, anio, mes, dia ->
                try { c.set(anio, mes, dia); onFecha(c.timeInMillis) } catch (_: IllegalArgumentException) { onError() }
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }) { Text("Cambiar fecha") }
        OutlinedButton(enabled = enabled, onClick = {
            val c = FechaRemota.calendario(millis)
            TimePickerDialog(context, { _, hora, minuto ->
                try { c.set(Calendar.HOUR_OF_DAY, hora); c.set(Calendar.MINUTE, minuto); c.set(Calendar.SECOND, 0); onFecha(c.timeInMillis) }
                catch (_: IllegalArgumentException) { onError() }
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
        }) { Text("Cambiar hora") }
    }
}
