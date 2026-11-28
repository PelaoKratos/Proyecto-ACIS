package com.example.proyecto_acis.ui.screens.operaciones

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.domain.model.EstadoOt
import com.example.proyecto_acis.ui.viewmodel.operaciones.*
import com.example.proyecto_acis.ui.viewmodel.AcisViewModelFactory
import com.example.proyecto_acis.ui.screens.cuenta.*
import com.example.proyecto_acis.domain.validation.FechaRemota
import androidx.compose.ui.text.input.KeyboardType

/** Crea el ViewModel asociado a la cuenta y lo conserva mientras permanece en gestión remota. */
@Composable
internal fun GestionCuenta(cuenta: Cuenta, fabrica: AcisViewModelFactory, origen: String, modelos: ModelosOperaciones, accesoInvalido: () -> Unit,
    onOcupado: (Boolean) -> Unit, onVolver: ((() -> Unit)?) -> Unit, onClientes: () -> Unit) {
    val almacen = remember(cuenta.id, cuenta.rol, origen) { modelos.para("$origen|${cuenta.id}|${cuenta.rol}") }
    val vm = remember(almacen) {
        ViewModelProvider(almacen, fabrica.conCuenta(cuenta, accesoInvalido))[GestionViewModel::class.java]
    }
    val estado by vm.estado.collectAsState()
    val volver = remember(vm) { { vm.volver() } }
    LaunchedEffect(estado.cargando) { onOcupado(estado.cargando) }
    LaunchedEffect(estado.formulario != null, estado.detalle != null) { onVolver(if (estado.formulario != null || estado.detalle != null) volver else null) }
    DisposableEffect(Unit) { onDispose { onOcupado(false); onVolver(null) } }
    GestionRemota(vm, onClientes)
}

private data class BorrarGestion(val id: String, val version: Long, val nombre: String)

/** Presenta órdenes, clientes y catálogo remoto según el rol autorizado de la cuenta. */
@Composable
internal fun GestionRemota(vm: GestionViewModel, onClientes: () -> Unit = {}) {
    val estado by vm.estado.collectAsState()
    var borrar by remember { mutableStateOf<BorrarGestion?>(null) }
    var configurar by remember { mutableStateOf(false) }
    var direccion by remember(estado.servidor) { mutableStateOf(estado.servidor) }
    BackHandler(enabled = estado.formulario != null || estado.detalle != null) { vm.volver() }
    Text(if (estado.formulario != null) if (estado.formulario?.id == null) "Nuevo registro · ${estado.seccion.etiqueta}" else "Editar · ${estado.seccion.etiqueta}"
        else estado.detalle?.codigo ?: estado.seccion.etiqueta, style = MaterialTheme.typography.headlineMedium)
    if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
    PermisoRedLocal(estado.servidor, estado.cargando) { vm.actualizar(0) }
    if (estado.error.isNotBlank()) Text("No se pudo completar: ${estado.error}", color = MaterialTheme.colorScheme.error)
    if (estado.mensaje.isNotBlank()) Text(estado.mensaje, color = MaterialTheme.colorScheme.primary)
    if (estado.formulario != null) FormularioGestion(estado, vm)
    else if (estado.detalle != null) DetalleOrdenRemota(estado, vm) {
        val o = estado.detalle!!; borrar = BorrarGestion(o.id, o.version, o.codigo)
    } else {
        if (estado.gestor) {
            SeccionGestion.entries.chunked(2).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { seccion -> FilterChip(selected = estado.seccion == seccion, onClick = { vm.seccion(seccion) },
                        enabled = !estado.cargando, label = { Text(seccion.etiqueta) }, modifier = Modifier.weight(1f)) }
                }
            }
            if (estado.seccion != SeccionGestion.CUENTAS) Button(onClick = vm::nuevo, enabled = !estado.cargando && estado.servidor.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(when (estado.seccion) { SeccionGestion.ORDENES -> "Crear orden"; SeccionGestion.LOCALES -> "Crear local"; else -> "Crear equipo" })
            }
            TextButton(onClick = onClientes, enabled = !estado.cargando) { Text("Administrar clientes") }
        }
        OutlinedButton(onClick = { vm.actualizar() }, enabled = !estado.cargando && estado.servidor.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Actualizar listado") }
        if (!estado.cargando && estado.total == 0L && estado.error.isBlank()) Text("No hay registros disponibles para tu cuenta en esta sección.")
        when (estado.seccion) {
            SeccionGestion.ORDENES -> estado.ordenes.forEach { o -> TarjetaGestion(o.codigo, o.equipoNombre,
                "${o.localNombre} · ${o.estado.etiqueta}\n${FechaRemota.texto(FechaRemota.millis(o.fechaProgramada))}\nTécnico: ${o.tecnicoNombre ?: "Sin asignar"}") {
                OutlinedButton(onClick = { vm.detalle(o.id) }, enabled = !estado.cargando) { Text("Ver orden") }
            } }
            SeccionGestion.LOCALES -> estado.locales.forEach { l -> TarjetaGestion(l.nombre,
                estado.clientes.firstOrNull { it.id == l.clienteId }?.nombre.orEmpty(), l.direccion.ifBlank { "Sin dirección" }) {
                BotonesCatalogo(!estado.cargando, { vm.editar(l.id) }, { borrar = BorrarGestion(l.id, l.version, l.nombre) })
            } }
            SeccionGestion.EQUIPOS -> estado.equipos.forEach { e -> TarjetaGestion(e.nombre,
                estado.localesReferencia.firstOrNull { it.id == e.localId }?.nombre.orEmpty(), "${e.tipo} · ${if (e.esExterior) "Exterior" else "Interior"}\n${e.ubicacion}") {
                BotonesCatalogo(!estado.cargando, { vm.editar(e.id) }, { borrar = BorrarGestion(e.id, e.version, e.nombre) })
            } }
            SeccionGestion.CUENTAS -> estado.clientes.forEach { c -> TarjetaGestion(c.nombre,
                if (c.usuarioId == null) "Sin cuenta vinculada" else "Cuenta vinculada", "La cuenta elegida podrá consultar sus órdenes.") {
                OutlinedButton(onClick = { vm.prepararAsociacion(c.id) }, enabled = !estado.cargando) { Text("Vincular o revisar cuenta") }
            } }
        }
        if (estado.seccion != SeccionGestion.CUENTAS) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { vm.actualizar(estado.pagina - 1) }, enabled = !estado.cargando && estado.pagina > 0) { Text("Anterior") }
            Text("Página ${estado.pagina + 1}")
            TextButton(onClick = { vm.actualizar(estado.pagina + 1) }, enabled = !estado.cargando && (estado.pagina.toLong() + 1) * estado.tamano < estado.total) { Text("Siguiente") }
        }
        TextButton(onClick = { configurar = !configurar }, enabled = !estado.cargando) { Text("Configurar operaciones") }
        if (configurar || estado.servidor.isBlank() || estado.campos.containsKey("servidor")) {
            CampoCuenta("Servidor de operaciones", direccion, { direccion = it }, estado.campos["servidor"], !estado.cargando, teclado = KeyboardType.Uri)
            Button(onClick = { vm.configurar(direccion) }, enabled = !estado.cargando) { Text("Guardar conexión de operaciones") }
        }
    }
    borrar?.let { registro -> AlertDialog(onDismissRequest = { if (!estado.cargando) borrar = null }, title = { Text("¿Eliminar registro?") },
        text = { Text("Se eliminará ${registro.nombre} del servidor. Las relaciones y órdenes iniciadas impiden el borrado.") },
        confirmButton = { TextButton(onClick = { borrar = null; vm.eliminar(registro.id, registro.version) }, enabled = !estado.cargando) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { borrar = null }) { Text("Cancelar") } }) }
    if (estado.asignando != null || estado.asociando != null) {
        val asignacion = estado.asignando != null
        val actual = if (asignacion) estado.asignando?.tecnicoId else estado.asociando?.usuarioId
        val opciones = if (asignacion) estado.tecnicos else estado.cuentas
        DialogoVinculo(if (asignacion) "Asignar técnico · ${estado.asignando?.codigo}" else "Cuenta de ${estado.asociando?.nombre}",
            actual, opciones.map { OpcionGestion(it.id, "${it.nombre} · ${it.correo}") }, estado.cargando, estado.error,
            vm::cerrarSeleccion) { if (asignacion) vm.asignar(it) else vm.asociar(it) }
    }
}

@Composable
private fun TarjetaGestion(titulo: String, subtitulo: String, texto: String, acciones: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            if (subtitulo.isNotBlank()) Text(subtitulo, style = MaterialTheme.typography.titleMedium)
            Text(texto)
            acciones()
        }
    }
}

@Composable
private fun BotonesCatalogo(enabled: Boolean, editar: () -> Unit, eliminar: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = editar, enabled = enabled) { Text("Editar") }
        TextButton(onClick = eliminar, enabled = enabled) { Text("Eliminar") }
    }
}

@Composable
private fun DialogoVinculo(titulo: String, actual: String?, opciones: List<OpcionGestion>, ocupado: Boolean,
    error: String, cerrar: () -> Unit, confirmar: (String?) -> Unit) {
    var elegido by remember(titulo, actual) { mutableStateOf(actual.orEmpty()) }
    AlertDialog(onDismissRequest = cerrar, title = { Text(titulo) }, text = {
        Column {
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.heightIn(max = 300.dp)) {
                items(listOf(OpcionGestion("", "Sin vincular")) + opciones, key = { it.id }) { opcion ->
                    TextButton(onClick = { elegido = opcion.id }, enabled = !ocupado) { Text((if (elegido == opcion.id) "✓ " else "") + opcion.texto) }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { confirmar(elegido.ifBlank { null }) }, enabled = !ocupado) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = cerrar, enabled = !ocupado) { Text("Cancelar") } })
}
