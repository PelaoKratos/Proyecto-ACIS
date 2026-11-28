package com.example.proyecto_acis.ui.screens.operaciones

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import com.example.proyecto_acis.domain.model.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.validation.FechaRemota
import com.example.proyecto_acis.ui.screens.cuenta.CampoCuenta
import com.example.proyecto_acis.ui.state.operaciones.EstadoGestion
import com.example.proyecto_acis.ui.viewmodel.operaciones.GestionViewModel

/** Construye el formulario remoto de catálogo/orden y enlaza campos con el estado de gestión. */
@Composable
internal fun FormularioGestion(estado: EstadoGestion, vm: GestionViewModel) {
    val f = estado.formulario ?: return
    val enabled = !estado.cargando
    val opciones = when (estado.seccion) {
        SeccionGestion.LOCALES -> estado.clientes.map { OpcionGestion(it.id, it.nombre) }
        SeccionGestion.EQUIPOS -> estado.localesReferencia.map { OpcionGestion(it.id, "${it.nombre} · ${it.direccion}") }
        else -> estado.equiposReferencia.map { equipo ->
            val local = estado.localesReferencia.firstOrNull { it.id == equipo.localId }
            val cliente = estado.clientes.firstOrNull { it.id == local?.clienteId }
            OpcionGestion(equipo.id, "${equipo.nombre} · ${local?.nombre.orEmpty()} · ${cliente?.nombre.orEmpty()}")
        }
    }
    val padre = when (estado.seccion) { SeccionGestion.LOCALES -> "Cliente"; SeccionGestion.EQUIPOS -> "Local"; else -> "Equipo" }
    SeleccionGestion(padre, f.padreId, opciones, enabled && (f.id == null || estado.seccion == SeccionGestion.ORDENES),
        estado.campos["padreId"] ?: estado.campos["${padre.lowercase()}Id"]) { vm.cambiar("padreId", it) }
    if (estado.seccion != SeccionGestion.ORDENES) {
        CampoCuenta("Nombre", f.nombre, { vm.cambiar("nombre", it) }, estado.campos["nombre"], enabled)
        if (estado.seccion == SeccionGestion.LOCALES) {
            CampoCuenta("Dirección · opcional", f.direccion, { vm.cambiar("direccion", it) }, estado.campos["direccion"], enabled)
            Text("Coordenadas · opcionales. Completa ambas o deja ambas vacías.", style = MaterialTheme.typography.bodySmall)
            CampoCuenta("Latitud", f.latitud, { vm.cambiar("latitud", it) }, estado.campos["latitud"], enabled, teclado = KeyboardType.Decimal, ejemplo = "Ejemplo: -36.82")
            CampoCuenta("Longitud", f.longitud, { vm.cambiar("longitud", it) }, estado.campos["longitud"], enabled, teclado = KeyboardType.Decimal, ejemplo = "Ejemplo: -73.05")
        } else {
            CampoCuenta("Tipo de equipo", f.tipoEquipo, { vm.cambiar("tipo", it) }, estado.campos["tipo"], enabled, ejemplo = "Ejemplo: Refrigeración")
            CampoCuenta("Ubicación dentro del local", f.ubicacion, { vm.cambiar("ubicacion", it) }, estado.campos["ubicacion"], enabled)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Equipo en exterior")
                Switch(f.exterior, { valor -> vm.cambiarFormulario { it.copy(exterior = valor) } }, enabled = enabled)
            }
            Text("Última mantención · opcional", style = MaterialTheme.typography.labelLarge)
            if (f.ultimaMantencion == null) {
                Text("Sin fecha registrada.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled = enabled, onClick = { vm.cambiar("ultimaMantencion", FechaRemota.iso(System.currentTimeMillis())) }) { Text("Agregar fecha de mantención") }
            } else {
                FechaGestion(FechaRemota.millis(f.ultimaMantencion), enabled,
                    { vm.cambiar("ultimaMantencion", FechaRemota.iso(it)) }, vm::errorFecha)
                TextButton(enabled = enabled, onClick = { vm.cambiar("ultimaMantencion", "") }) { Text("Quitar fecha de mantención") }
            }
        }
        if (f.id != null) Text("El cliente o local de origen se conserva para mantener sus relaciones.", style = MaterialTheme.typography.bodySmall)
    } else {
        OutlinedTextField(f.descripcion, { vm.cambiar("descripcion", it) }, Modifier.fillMaxWidth(), label = { Text("Trabajo solicitado") },
            minLines = 3, maxLines = 6, enabled = enabled, isError = estado.campos.containsKey("descripcion"),
            supportingText = { estado.campos["descripcion"]?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        FechaGestion(f.fechaMillis, enabled, { valor -> vm.cambiarFormulario { it.copy(fechaMillis = valor) } }, vm::errorFecha)
        estado.campos["fechaProgramada"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        SeleccionGestion("Tipo de trabajo", f.tipo.name, listOf(TipoOt.PREVENTIVA, TipoOt.CORRECTIVA).map { OpcionGestion(it.name, it.etiqueta) }, enabled) {
            valor -> vm.cambiarFormulario { it.copy(tipo = TipoOt.valueOf(valor)) }
        }
        SeleccionGestion("Prioridad", f.prioridad.name, listOf(PrioridadOt.BAJA, PrioridadOt.MEDIA, PrioridadOt.ALTA).map { OpcionGestion(it.name, it.etiqueta) }, enabled) {
            valor -> vm.cambiarFormulario { it.copy(prioridad = PrioridadOt.valueOf(valor)) }
        }
        if (f.id == null) SeleccionGestion("Técnico · opcional", f.tecnicoId.orEmpty(),
            listOf(OpcionGestion("", "Sin asignar")) + estado.tecnicos.map { OpcionGestion(it.id, "${it.nombre} · ${it.correo}") }, enabled, estado.campos["tecnicoId"]) {
            vm.cambiar("tecnicoId", it)
        } else Text("Para cambiar el técnico, usa Asignar en el detalle de la orden.", style = MaterialTheme.typography.bodySmall)
    }
    Button(onClick = vm::guardar, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(if (estado.seccion == SeccionGestion.ORDENES) "Guardar orden" else "Guardar registro") }
    if (f.id != null) OutlinedButton(onClick = { vm.editar(f.id) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Recargar datos del servidor") }
    TextButton(onClick = vm::volver, enabled = enabled) { Text("Cancelar") }
}
