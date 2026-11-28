package com.example.proyecto_acis.ui.screens.operaciones

import androidx.compose.foundation.layout.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import com.example.proyecto_acis.device.location.obtenerUbicacionCheckIn
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.domain.model.EstadoOt
import com.example.proyecto_acis.domain.validation.FechaRemota
import com.example.proyecto_acis.ui.state.operaciones.EstadoGestion
import com.example.proyecto_acis.ui.viewmodel.operaciones.GestionViewModel

/** Presenta el ciclo remoto de la orden y muestra acciones disponibles para el rol actual. */
@Composable
internal fun DetalleOrdenRemota(estado: EstadoGestion, vm: GestionViewModel, onEliminar: () -> Unit) {
    val o = estado.detalle ?: return
    val context = LocalContext.current
    var errorMapa by remember { mutableStateOf(false) }

    val tecnico = vm.rol == RolCuenta.TECNICO
    val cliente = vm.rol == RolCuenta.CLIENTE
    val scope = rememberCoroutineScope()
    val foco = LocalFocusManager.current
    var buscando by remember(o.id) { mutableStateOf(false) }
    var sinUbicacion by remember(o.id) { mutableStateOf(false) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido ->
        if (permitido) {
            buscando = true
            scope.launch {
                try {
                    val ubicacion = obtenerUbicacionCheckIn(context)
                    if (ubicacion == null) sinUbicacion = true
                    else vm.iniciarVisita(o, ubicacion)
                } finally { buscando = false }
            }
        } else sinUbicacion = true
    }
    var postergar by rememberSaveable(o.id) { mutableStateOf(false) }
    var rechazar by rememberSaveable(o.id) { mutableStateOf(false) }
    var aprobar by rememberSaveable(o.id) { mutableStateOf(false) }
    var fecha by rememberSaveable(o.id, o.version) { mutableStateOf(maxOf(System.currentTimeMillis(), FechaRemota.millis(o.fechaProgramada)) + 3_600_000) }
    var fechaInvalida by rememberSaveable(o.id) { mutableStateOf(false) }
    val disponible = !estado.cargando && !buscando

    var diagnostico by rememberSaveable(o.id, o.diagnostico) { mutableStateOf(o.diagnostico.orEmpty()) }
    var actividad by rememberSaveable(o.id, o.actividad) { mutableStateOf(o.actividad.orEmpty()) }
    var materiales by rememberSaveable(o.id, o.materiales) { mutableStateOf(o.materiales.orEmpty()) }
    var observacion by rememberSaveable(o.id, o.version) { mutableStateOf("") }
    var respuestaSubsanacion by rememberSaveable(o.id, o.version) { mutableStateOf("") }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(o.codigo, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            Text(o.equipoNombre, style = MaterialTheme.typography.titleLarge)
            Text("${o.clienteNombre} · ${o.localNombre}")
            Text("Estado: ${o.estado.etiqueta}")
            Text("Prioridad: ${o.prioridad.etiqueta} · ${o.tipo.etiqueta}")
            Text("Programada: ${FechaRemota.texto(FechaRemota.millis(o.fechaProgramada))}")
            Text("Técnico: ${o.tecnicoNombre ?: "Sin asignar"}")
            Text("Trabajo solicitado", style = MaterialTheme.typography.titleMedium)
            Text(o.descripcion)

            if (!o.checkIn.isNullOrBlank()) {
                Text("Check-in / Llegada", style = MaterialTheme.typography.titleSmall)
                Text("${FechaRemota.texto(FechaRemota.millis(o.checkIn))} ${o.ubicacionCheckIn.orEmpty()}")
            }
            val llegada = o.ubicacionCheckIn
            if (!llegada.isNullOrBlank() && com.example.proyecto_acis.domain.validation.ValidadorCatastro.leerUbicacion(llegada) != null) {
                OutlinedButton(onClick = {
                    errorMapa = !com.example.proyecto_acis.device.maps.abrirUbicacionVisita(context, llegada)
                }) { Text("Ver llegada en Maps") }
            }
            if (!o.checkOut.isNullOrBlank()) {
                Text("Check-out / Salida: ${FechaRemota.texto(FechaRemota.millis(o.checkOut))}")
            }
            if (!o.diagnostico.isNullOrBlank()) {
                Text("Diagnóstico", style = MaterialTheme.typography.titleSmall)
                Text(o.diagnostico)
            }
            if (!o.actividad.isNullOrBlank()) {
                Text("Actividades realizadas", style = MaterialTheme.typography.titleSmall)
                Text(o.actividad)
            }
            if (!o.materiales.isNullOrBlank()) {
                Text("Materiales utilizados", style = MaterialTheme.typography.titleSmall)
                Text(o.materiales)
            }
            if (!o.observacionCliente.isNullOrBlank()) {
                Text("Observación del cliente", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Text(o.observacionCliente)
            }
            if (!o.respuestaTecnico.isNullOrBlank()) {
                Text("Respuesta del técnico", style = MaterialTheme.typography.titleSmall)
                Text(o.respuestaTecnico)
            }
            if (!o.fechaConformidad.isNullOrBlank()) {
                Text("Fecha de conformidad: ${FechaRemota.texto(FechaRemota.millis(o.fechaConformidad))}", color = MaterialTheme.colorScheme.primary)
            }

            if (o.horasLlegada != null) Text("Plazos acordados · llegada: ${o.horasLlegada} h · resolución: ${o.horasResolucion} h")
            Text(o.direccion.ifBlank { "Sin dirección registrada" })
            if (o.direccion.isNotBlank() || o.latitud != null) OutlinedButton(onClick = {
                val destino = if (o.latitud != null && o.longitud != null) "${o.latitud},${o.longitud}" else "${o.localNombre} ${o.direccion}"
                errorMapa = !com.example.proyecto_acis.device.maps.buscarLocalEnMapa(context, destino)
            }) { Text("Ver ubicación en Maps") }
            if (errorMapa) Text("No se pudo abrir el mapa.", color = MaterialTheme.colorScheme.error)
        }
    }

    if (!(cliente && o.estado == EstadoOt.EN_VISITA)) FotosOrdenRemota(estado, vm)

    // Acciones del técnico
    if (tecnico && o.estado == EstadoOt.ASIGNADA) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.responderTecnico(o, true) }, enabled = disponible, modifier = Modifier.weight(1f)) {
                Text("Aceptar orden")
            }
            OutlinedButton(onClick = { postergar = true }, enabled = disponible, modifier = Modifier.weight(1f)) {
                Text("Postergar")
            }
        }
    }

    if (tecnico && o.estado == EstadoOt.ASIGNADA) {
        TextButton(onClick = { rechazar = true }, enabled = disponible) { Text("Rechazar orden") }
    }
    if (tecnico && o.estado == EstadoOt.ACEPTADA) {
        OutlinedButton(onClick = { postergar = true }, enabled = disponible) { Text("Postergar") }
        Button(onClick = { permiso.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }, enabled = disponible,
            modifier = Modifier.fillMaxWidth()) { Text(if (buscando) "Buscando ubicación…" else "Registrar llegada con ubicación") }
        OutlinedButton(onClick = { vm.iniciarVisita(o, null) }, enabled = disponible,
            modifier = Modifier.fillMaxWidth()) { Text("Registrar llegada sin ubicación") }
        if (sinUbicacion) Text("No se obtuvo la ubicación. Puedes reintentar o registrar la llegada sin ella.")
    }
    if (postergar) AlertDialog(onDismissRequest = { postergar = false }, title = { Text("Postergar orden") },
        text = { Column {
            FechaGestion(fecha, disponible, { fecha = it; fechaInvalida = false }, { fechaInvalida = true })
            if (fechaInvalida) Text("Elige una fecha futura posterior a la programada.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(onClick = {
            if (fecha <= maxOf(System.currentTimeMillis(), FechaRemota.millis(o.fechaProgramada))) fechaInvalida = true
            else { postergar = false; vm.responderTecnico(o, false, fecha) }
        }, enabled = disponible) { Text("Guardar fecha") } },
        dismissButton = { TextButton(onClick = { postergar = false }) { Text("Cancelar") } })
    if (rechazar) AlertDialog(onDismissRequest = { rechazar = false }, title = { Text("¿Rechazar orden?") },
        text = { Text("La orden volverá al planificador para que pueda asignarla nuevamente.") },
        confirmButton = { TextButton(onClick = { rechazar = false; vm.rechazar(o) }, enabled = disponible) { Text("Rechazar") } },
        dismissButton = { TextButton(onClick = { rechazar = false }) { Text("Cancelar") } })

    if (tecnico && o.estado == EstadoOt.EN_VISITA) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Informe de la visita", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = diagnostico, enabled = disponible,
                    isError = estado.campos.containsKey("diagnostico"), supportingText = { estado.campos["diagnostico"]?.let { Text(it) } },
                    onValueChange = { diagnostico = it }, label = { Text("Diagnóstico") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actividad, enabled = disponible,
                    isError = estado.campos.containsKey("actividad"), supportingText = { estado.campos["actividad"]?.let { Text(it) } },
                    onValueChange = { actividad = it }, label = { Text("Actividad realizada") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = materiales, enabled = disponible,
                    isError = estado.campos.containsKey("materiales"), supportingText = { estado.campos["materiales"]?.let { Text(it) } },
                    onValueChange = { materiales = it }, label = { Text("Materiales y repuestos") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { foco.clearFocus(); vm.guardarInforme(o, diagnostico, actividad, materiales, false) }, enabled = disponible, modifier = Modifier.weight(1f)) {
                        Text("Borrador")
                    }
                    Button(onClick = { foco.clearFocus(); vm.guardarInforme(o, diagnostico, actividad, materiales, true) }, enabled = disponible, modifier = Modifier.weight(1f)) {
                        Text("Finalizar informe")
                    }
                }
            }
        }
    }

    if (tecnico && o.estado == EstadoOt.OBSERVADA) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Responder observación al cliente", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = respuestaSubsanacion, enabled = disponible,
                    isError = estado.campos.containsKey("respuesta"), supportingText = { estado.campos["respuesta"]?.let { Text(it) } },
                    onValueChange = { respuestaSubsanacion = it }, label = { Text("Respuesta / Corrección") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { vm.responderSubsanacion(o, respuestaSubsanacion) }, enabled = disponible && respuestaSubsanacion.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Enviar respuesta")
                }
            }
        }
    }

    // Acciones del cliente
    if (cliente && o.estado == EstadoOt.PENDIENTE_CONFORMIDAD) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Revisión de conformidad", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { aprobar = true }, enabled = disponible, modifier = Modifier.fillMaxWidth()) {
                    Text("Aprobar trabajo (Cerrar orden)")
                }
                HorizontalDivider()
                OutlinedTextField(value = observacion, enabled = disponible,
                    isError = estado.campos.containsKey("observacion"), supportingText = { estado.campos["observacion"]?.let { Text(it) } },
                    onValueChange = { observacion = it }, label = { Text("Observación o desacuerdo") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { vm.revisarCliente(o, false, observacion) }, enabled = disponible && observacion.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Enviar observación")
                }
            }
        }
    }

    if (aprobar) AlertDialog(onDismissRequest = { aprobar = false }, title = { Text("¿Aprobar trabajo?") },
        text = { Text("Al aprobar el informe se cerrará la orden.") },
        confirmButton = { TextButton(onClick = { aprobar = false; vm.revisarCliente(o, true, null) }, enabled = disponible) { Text("Aprobar") } },
        dismissButton = { TextButton(onClick = { aprobar = false }) { Text("Cancelar") } })

    // Acciones de administración
    if (estado.gestor && o.estado in listOf(EstadoOt.CREADA, EstadoOt.ASIGNADA)) {
        Button(onClick = { vm.prepararAsignacion(o.id) }, enabled = disponible, modifier = Modifier.fillMaxWidth()) { Text("Asignar o cambiar técnico") }
        OutlinedButton(onClick = { vm.editar(o.id) }, enabled = disponible, modifier = Modifier.fillMaxWidth()) { Text("Editar orden") }
        TextButton(onClick = onEliminar, enabled = disponible) { Text("Eliminar orden") }
    }

    TextButton(onClick = { vm.detalle(o.id) }, enabled = disponible) { Text("Actualizar orden") }
    TextButton(onClick = vm::volver, enabled = disponible) { Text("Volver al listado") }
}
