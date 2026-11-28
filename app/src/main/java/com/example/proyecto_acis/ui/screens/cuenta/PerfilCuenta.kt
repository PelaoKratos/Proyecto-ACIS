package com.example.proyecto_acis.ui.screens.cuenta

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import com.example.proyecto_acis.ui.state.cuenta.*
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel

/** Muestra las opciones disponibles tras autenticar una cuenta remota. */
@Composable
internal fun InicioCuenta(estado: EstadoCuentas, vm: CuentasViewModel) {
    val cuenta = estado.cuenta ?: return
    Text("Hola, ${cuenta.nombre}", style = MaterialTheme.typography.headlineMedium)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(cuenta.rol.etiqueta, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(when (cuenta.rol) {
                RolCuenta.ADMINISTRADOR -> "Gestiona las cuentas, sus roles y su acceso al servicio."
                RolCuenta.PLANIFICADOR -> "Administra clientes, locales y equipos. Programa y asigna las órdenes."
                RolCuenta.TECNICO -> "Consulta las órdenes que te han asignado y sus datos de servicio."
                RolCuenta.CLIENTE -> "Consulta las órdenes de los locales vinculados a tu cuenta."
            })
            if (cuenta.rol == RolCuenta.ADMINISTRADOR) Button(onClick = { vm.navegar(PantallaCuenta.USUARIOS) },
                enabled = !estado.cargando, modifier = Modifier.fillMaxWidth()) { Text("Administrar usuarios") }
            if (cuenta.rol in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR)) Button(onClick = { vm.navegar(PantallaCuenta.CLIENTES) },
                enabled = !estado.cargando, modifier = Modifier.fillMaxWidth()) { Text("Administrar clientes") }
            Button(onClick = { vm.navegar(PantallaCuenta.OPERACIONES) }, enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()) { Text(if (cuenta.rol in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR)) "Órdenes y catálogo" else "Ver mis órdenes") }
        }
    }
    OutlinedButton(onClick = { vm.navegar(PantallaCuenta.PERFIL) }, enabled = !estado.cargando,
        modifier = Modifier.fillMaxWidth()) { Text("Ver mi perfil") }
    Text("Sesión verificada con el servidor. Los registros de la demostración local se mantienen separados.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Permite consultar y editar los datos personales de la cuenta autenticada. */
@Composable
internal fun PerfilCuenta(estado: EstadoCuentas, vm: CuentasViewModel) {
    val cuenta = estado.cuenta ?: return
    var nombre by remember(cuenta.id, cuenta.version) { mutableStateOf(cuenta.nombre) }
    var confirmar by remember { mutableStateOf(false) }
    Text("Mi perfil", style = MaterialTheme.typography.headlineMedium)
    Text(cuenta.correo)
    Text("Rol: ${cuenta.rol.etiqueta}", color = MaterialTheme.colorScheme.primary)
    CampoCuenta("Nombre", nombre, { nombre = it; vm.limpiarCampo("nombre") }, estado.campos["nombre"], !estado.cargando)
    Button(onClick = { vm.editar(nombre) }, enabled = !estado.cargando && nombre.trim() != cuenta.nombre,
        modifier = Modifier.fillMaxWidth()) { Text("Guardar nombre") }
    OutlinedButton(onClick = vm::actualizarPerfil, enabled = !estado.cargando,
        modifier = Modifier.fillMaxWidth()) { Text("Actualizar perfil") }
    Text("El correo identifica tu cuenta. Solo el administrador puede cambiar tu rol.", style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { confirmar = true }, enabled = !estado.cargando) { Text("Cerrar sesión") }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false }, title = { Text("¿Cerrar sesión?") },
        text = { Text("Necesitarás tu correo y clave para entrar nuevamente.") },
        confirmButton = { TextButton(onClick = { confirmar = false; vm.cerrar() }) { Text("Cerrar sesión") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
}
