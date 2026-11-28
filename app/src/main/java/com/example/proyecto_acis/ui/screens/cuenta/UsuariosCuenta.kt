package com.example.proyecto_acis.ui.screens.cuenta

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.ui.state.cuenta.EstadoCuentas
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel

/** Presenta la lista administrativa de usuarios y permite editar rol/estado según permisos. */
@Composable
internal fun UsuariosCuenta(estado: EstadoCuentas, vm: CuentasViewModel) {
    Text("Usuarios", style = MaterialTheme.typography.headlineMedium)
    Text("Asigna un rol y controla el acceso de cada cuenta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    val pagina = estado.usuarios
    OutlinedButton(onClick = { vm.usuarios(pagina?.pagina ?: 0) }, enabled = !estado.cargando) { Text("Actualizar lista") }
    if (pagina == null && !estado.cargando) Text("Pulsa actualizar para consultar los usuarios.")
    if (pagina != null) {
        Text("${pagina.total} cuentas · página ${pagina.pagina + 1}")
        if (pagina.contenido.isEmpty()) Text("No hay cuentas en esta página.")
        pagina.contenido.forEach { cuenta ->
            key(cuenta.id, cuenta.version) {
                TarjetaUsuario(cuenta, estado.cuenta?.id == cuenta.id, !estado.cargando) { rol, activo -> vm.permisos(cuenta, rol, activo) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { vm.usuarios(pagina.pagina - 1) }, enabled = !estado.cargando && pagina.pagina > 0) { Text("Anterior") }
            TextButton(onClick = { vm.usuarios(pagina.pagina + 1) },
                enabled = !estado.cargando && (pagina.pagina.toLong() + 1) * pagina.tamano < pagina.total) { Text("Siguiente") }
        }
    }
}

@Composable
private fun TarjetaUsuario(cuenta: Cuenta, propia: Boolean, habilitado: Boolean, onGuardar: (RolCuenta, Boolean) -> Unit) {
    var rol by remember { mutableStateOf(cuenta.rol) }
    var activo by remember { mutableStateOf(cuenta.activo) }
    var opciones by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(cuenta.nombre + if (propia) " · tú" else "", style = MaterialTheme.typography.titleMedium)
            Text(cuenta.correo, style = MaterialTheme.typography.bodyMedium)
            Text(if (cuenta.activo) "Acceso activo" else "Acceso desactivado", style = MaterialTheme.typography.labelLarge)
            Box {
                OutlinedButton(onClick = { opciones = true }, enabled = habilitado, modifier = Modifier.fillMaxWidth()) { Text("Rol: ${rol.etiqueta} ▾") }
                DropdownMenu(expanded = opciones, onDismissRequest = { opciones = false }) {
                    RolCuenta.entries.forEach { opcion ->
                        DropdownMenuItem(text = { Text(opcion.etiqueta) }, onClick = { rol = opcion; opciones = false })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Permitir acceso", modifier = Modifier.weight(1f))
                Switch(checked = activo, onCheckedChange = { activo = it }, enabled = habilitado)
            }
            Button(onClick = { confirmar = true }, enabled = habilitado && (rol != cuenta.rol || activo != cuenta.activo),
                modifier = Modifier.fillMaxWidth()) { Text("Guardar permisos") }
        }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false }, title = { Text("¿Cambiar permisos?") },
        text = { Text("${cuenta.nombre}: ${rol.etiqueta}, acceso ${if (activo) "activo" else "desactivado"}. " +
            "Sus sesiones anteriores se cerrarán." + if (propia) " También deberás iniciar sesión nuevamente." else "") },
        confirmButton = { TextButton(onClick = { confirmar = false; onGuardar(rol, activo) }, enabled = habilitado) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
}
