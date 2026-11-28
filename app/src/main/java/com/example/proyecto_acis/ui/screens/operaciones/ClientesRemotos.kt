package com.example.proyecto_acis.ui.screens.operaciones

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.domain.model.operaciones.ClienteRemoto
import com.example.proyecto_acis.ui.screens.cuenta.CampoCuenta
import com.example.proyecto_acis.ui.screens.cuenta.PermisoRedLocal
import com.example.proyecto_acis.ui.viewmodel.operaciones.ClientesViewModel
import com.example.proyecto_acis.ui.viewmodel.AcisViewModelFactory
import androidx.compose.ui.text.input.KeyboardType
import androidx.activity.compose.BackHandler

/** Mantiene el ViewModel de clientes asociado a la sesión y al origen de datos actual. */
@Composable
internal fun ClientesCuenta(cuenta: Cuenta, fabrica: AcisViewModelFactory, origen: String,
    modelos: com.example.proyecto_acis.ui.viewmodel.operaciones.ModelosOperaciones,
    onAccesoInvalido: () -> Unit, onOcupado: (Boolean) -> Unit) {
    val almacen = remember(cuenta.id, cuenta.rol, origen) { modelos.para("$origen|${cuenta.id}|${cuenta.rol}") }
    val vm = remember(almacen) {
        ViewModelProvider(almacen, fabrica.conCuenta(cuenta, onAccesoInvalido))[ClientesViewModel::class.java]
    }
    val estado by vm.estado.collectAsState()
    LaunchedEffect(estado.cargando) { onOcupado(estado.cargando) }
    DisposableEffect(Unit) { onDispose { onOcupado(false) } }
    ClientesRemotos(vm)
}

/** Muestra y administra los clientes almacenados en el backend para los roles autorizados. */
@Composable
internal fun ClientesRemotos(vm: ClientesViewModel) {
    val estado by vm.estado.collectAsState()
    BackHandler(enabled = estado.mostrarFormulario) { if (!estado.cargando) vm.cancelar() }
    var configurar by remember { mutableStateOf(false) }
    var direccion by remember(estado.servidor) { mutableStateOf(estado.servidor) }
    var eliminar by remember { mutableStateOf<ClienteRemoto?>(null) }
    Text(if (estado.mostrarFormulario) if (estado.editando == null) "Nuevo cliente" else "Editar cliente" else "Clientes", style = MaterialTheme.typography.headlineMedium)
    if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
    PermisoRedLocal(estado.servidor, estado.cargando) { vm.listar() }
    if (estado.error.isNotBlank()) Text("No se pudo completar: ${estado.error}", color = MaterialTheme.colorScheme.error)
    if (estado.mensaje.isNotBlank()) Text(estado.mensaje, color = MaterialTheme.colorScheme.primary)
    if (estado.mostrarFormulario) {
        CampoCuenta("Nombre del cliente", estado.formulario.nombre, { vm.cambiar("nombre", it) }, estado.campos["nombre"], !estado.cargando)
        Text("Plazos del servicio · opcionales", style = MaterialTheme.typography.titleMedium)
        Text("Completa ambos en horas o deja ambos vacíos.", style = MaterialTheme.typography.bodySmall)
        CampoCuenta("Horas para llegar", estado.formulario.horasLlegada, { vm.cambiar("horasLlegada", it) }, estado.campos["horasLlegada"], !estado.cargando, teclado = KeyboardType.Number, ejemplo = "Ejemplo: 4")
        CampoCuenta("Horas para resolver", estado.formulario.horasResolucion, { vm.cambiar("horasResolucion", it) }, estado.campos["horasResolucion"], !estado.cargando, teclado = KeyboardType.Number, ejemplo = "Ejemplo: 24")
        Button(onClick = vm::guardar, enabled = !estado.cargando, modifier = Modifier.fillMaxWidth()) { Text("Guardar cliente") }
        if (estado.editando != null) OutlinedButton(onClick = { vm.editar(estado.editando!!.id) }, enabled = !estado.cargando,
            modifier = Modifier.fillMaxWidth()) { Text("Recargar datos del cliente") }
        TextButton(onClick = vm::cancelar, enabled = !estado.cargando) { Text("Cancelar") }
    } else {
        Button(onClick = vm::nuevo, enabled = !estado.cargando && estado.servidor.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Crear cliente") }
        OutlinedButton(onClick = { vm.listar(estado.lista?.pagina ?: 0) }, enabled = !estado.cargando && estado.servidor.isNotBlank(),
            modifier = Modifier.fillMaxWidth()) { Text("Actualizar clientes") }
        val lista = estado.lista
        if (lista?.contenido?.isEmpty() == true) Text("Todavía no hay clientes en esta página. Puedes crear uno con el botón superior.")
        if (lista != null) {
            Text("${lista.total} clientes · página ${lista.pagina + 1}")
            lista.contenido.forEach { cliente ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(cliente.nombre, style = MaterialTheme.typography.titleLarge)
                        Text(if (cliente.horasLlegada == null) "Sin plazos acordados" else "Llegada: ${cliente.horasLlegada} h · resolución: ${cliente.horasResolucion} h")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { vm.editar(cliente.id) }, enabled = !estado.cargando) { Text("Editar") }
                            TextButton(onClick = { eliminar = cliente }, enabled = !estado.cargando) { Text("Eliminar") }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { vm.listar(lista.pagina - 1) }, enabled = !estado.cargando && lista.pagina > 0) { Text("Anterior") }
                TextButton(onClick = { vm.listar(lista.pagina + 1) }, enabled = !estado.cargando && (lista.pagina.toLong() + 1) * lista.tamano < lista.total) { Text("Siguiente") }
            }
        }
        Text("Información del servidor. Los registros de demostración se mantienen separados.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { configurar = !configurar }, enabled = !estado.cargando) { Text("Configurar operaciones") }
        if (configurar || estado.servidor.isBlank() || estado.campos.containsKey("servidor")) {
            CampoCuenta("Servidor de operaciones", direccion, { direccion = it }, estado.campos["servidor"], !estado.cargando,
                teclado = KeyboardType.Uri, ejemplo = "Desarrollo: http://10.0.2.2:8082")
            Button(onClick = { vm.configurar(direccion) }, enabled = !estado.cargando) { Text("Guardar conexión de operaciones") }
        }
    }
    eliminar?.let { cliente -> AlertDialog(onDismissRequest = { eliminar = null }, title = { Text("¿Eliminar cliente?") },
        text = { Text("Se eliminará ${cliente.nombre} del servidor. Esta acción no se puede deshacer.") },
        confirmButton = { TextButton(onClick = { eliminar = null; vm.eliminar(cliente) }, enabled = !estado.cargando) { Text("Eliminar cliente") } },
        dismissButton = { TextButton(onClick = { eliminar = null }) { Text("Cancelar") } }) }
}
