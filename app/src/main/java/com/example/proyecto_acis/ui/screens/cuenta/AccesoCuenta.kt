package com.example.proyecto_acis.ui.screens.cuenta

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.BuildConfig
import com.example.proyecto_acis.ui.state.cuenta.*
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel

/** Muestra registro, inicio de sesión y recuperación según el estado de navegación de cuenta. */
@Composable
internal fun AccesoCuenta(estado: EstadoCuentas, vm: CuentasViewModel, onDemo: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var confirmacion by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var configuracion by remember { mutableStateOf(false) }
    var servidor by remember(estado.servidor) { mutableStateOf(estado.servidor) }
    var errorConfirmacion by remember { mutableStateOf<String?>(null) }
    val habilitado = !estado.cargando
    val pantalla = estado.pantalla
    Text(when (pantalla) {
        PantallaCuenta.REGISTRO -> "Crea tu cuenta"
        PantallaCuenta.RECUPERAR -> "Recupera tu acceso"
        PantallaCuenta.RESTABLECER -> "Cambia tu clave"
        else -> "Bienvenido a ACIS"
    }, style = MaterialTheme.typography.headlineMedium)
    Text(when (pantalla) {
        PantallaCuenta.REGISTRO -> "El registro crea una cuenta de cliente. El administrador asigna los otros roles."
        PantallaCuenta.RECUPERAR -> "Ingresa el correo de tu cuenta para recibir un código."
        PantallaCuenta.RESTABLECER -> "El código vence en 15 minutos y se usa una sola vez."
        else -> "Inicia sesión para acceder con tu cuenta."
    }, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (pantalla == PantallaCuenta.REGISTRO) CampoCuenta("Nombre", nombre, { nombre = it; vm.limpiarCampo("nombre") }, estado.campos["nombre"], habilitado)
    if (pantalla != PantallaCuenta.RESTABLECER) CampoCuenta("Correo", correo, { correo = it; vm.limpiarCampo("correo") }, estado.campos["correo"],
        habilitado, teclado = KeyboardType.Email, ejemplo = "nombre@correo.cl")
    if (pantalla == PantallaCuenta.RESTABLECER) CampoCuenta("Código del correo", codigo, { codigo = it; vm.limpiarCampo("token") }, estado.campos["token"],
        habilitado, teclado = KeyboardType.Ascii)
    if (pantalla != PantallaCuenta.RECUPERAR) CampoCuenta(if (pantalla == PantallaCuenta.RESTABLECER) "Nueva clave" else "Clave", clave,
        { clave = it; vm.limpiarCampo("clave"); errorConfirmacion = null }, estado.campos["clave"], habilitado, clave = true,
        ejemplo = if (pantalla == PantallaCuenta.LOGIN) null else "Entre 8 y 64 caracteres")
    if (pantalla == PantallaCuenta.REGISTRO || pantalla == PantallaCuenta.RESTABLECER) {
        CampoCuenta("Repite la clave", confirmacion, { confirmacion = it; errorConfirmacion = null }, errorConfirmacion, habilitado, clave = true)
    }
    Button(onClick = {
        if (pantalla in listOf(PantallaCuenta.REGISTRO, PantallaCuenta.RESTABLECER) && clave != confirmacion) {
            errorConfirmacion = "Las claves deben coincidir."
        } else when (pantalla) {
            PantallaCuenta.REGISTRO -> vm.registrar(nombre, correo, clave)
            PantallaCuenta.RECUPERAR -> vm.recuperar(correo)
            PantallaCuenta.RESTABLECER -> vm.restablecer(codigo, clave)
            else -> vm.login(correo, clave)
        }
    }, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
        Text(when (pantalla) {
            PantallaCuenta.REGISTRO -> "Crear cuenta"
            PantallaCuenta.RECUPERAR -> "Enviar código"
            PantallaCuenta.RESTABLECER -> "Guardar nueva clave"
            else -> "Iniciar sesión"
        })
    }
    if (pantalla == PantallaCuenta.LOGIN) {
        OutlinedButton(onClick = { vm.navegar(PantallaCuenta.REGISTRO) }, enabled = habilitado, modifier = Modifier.fillMaxWidth()) { Text("Crear una cuenta") }
        TextButton(onClick = { vm.navegar(PantallaCuenta.RECUPERAR) }, enabled = habilitado) { Text("Olvidé mi clave") }
        TextButton(onClick = { vm.navegar(PantallaCuenta.RESTABLECER) }, enabled = habilitado) { Text("Ya tengo un código") }
        HorizontalDivider()
        OutlinedButton(onClick = onDemo, enabled = habilitado, modifier = Modifier.fillMaxWidth()) { Text("Explorar demostración local") }
        Text("La demostración conserva los registros de este dispositivo y no usa tu cuenta.", style = MaterialTheme.typography.bodySmall)
    } else TextButton(onClick = { vm.navegar(PantallaCuenta.LOGIN) }, enabled = habilitado) { Text("Volver al inicio de sesión") }
    HorizontalDivider()
    TextButton(onClick = { configuracion = !configuracion }, enabled = habilitado) { Text("Configurar conexión") }
    if (configuracion || estado.campos.containsKey("servidor")) {
        CampoCuenta("Servidor de cuentas", servidor, { servidor = it; vm.limpiarCampo("servidor") }, estado.campos["servidor"], habilitado,
            teclado = KeyboardType.Uri, ejemplo = if (BuildConfig.DEBUG) "Emulador: http://10.0.2.2:8081" else "Dirección HTTPS del servidor")
        Text(if (BuildConfig.DEBUG) "En el celular usa la dirección del computador en tu red. El backend debe estar encendido."
            else "La versión de entrega necesita un servidor con HTTPS.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { vm.configurar(servidor) }, enabled = habilitado) { Text("Guardar conexión") }
    }
}
