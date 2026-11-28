package com.example.proyecto_acis.ui.screens.cuenta

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.example.proyecto_acis.R
import androidx.compose.ui.unit.dp
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import com.example.proyecto_acis.ui.state.cuenta.PantallaCuenta
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel
import com.example.proyecto_acis.ui.viewmodel.AcisViewModelFactory

/** Selecciona la pantalla de cuenta visible y conecta las acciones de acceso con sus ViewModels. */
@Composable
fun PantallasCuenta(viewModel: CuentasViewModel, fabrica: AcisViewModelFactory, onDemo: () -> Unit, modifier: Modifier = Modifier) {
    val estado by viewModel.estado.collectAsState()
    val cuenta = estado.cuenta
    var operacionClientes by remember { mutableStateOf(false) }
    var volverRemoto by remember { mutableStateOf<(() -> Unit)?>(null) }
    val ocupado = estado.cargando || operacionClientes
    val foco = LocalFocusManager.current
    LaunchedEffect(estado.pantalla, cuenta?.id) { foco.clearFocus() }
    BackHandler(enabled = estado.pantalla != PantallaCuenta.LOGIN && estado.pantalla != PantallaCuenta.INICIO) {
        if (!ocupado) volverRemoto?.invoke() ?: viewModel.navegar(if (cuenta == null) PantallaCuenta.LOGIN else PantallaCuenta.INICIO)
    }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (estado.pantalla != PantallaCuenta.LOGIN && estado.pantalla != PantallaCuenta.INICIO) {
                    IconButton(onClick = { volverRemoto?.invoke() ?: viewModel.navegar(if (cuenta == null) PantallaCuenta.LOGIN else PantallaCuenta.INICIO) },
                        enabled = !ocupado) { Icon(painterResource(R.drawable.ic_acis_back), contentDescription = "Retroceder") }
                }
                Text("ACIS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(cuenta?.rol?.etiqueta ?: "Servicio técnico", style = MaterialTheme.typography.labelLarge)
            }
            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PermisoRedLocal(estado.servidor, estado.cargando, viewModel::restaurar)
                if (estado.error.isNotBlank()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Revisa esta información", style = MaterialTheme.typography.titleSmall)
                        Text(estado.error, color = MaterialTheme.colorScheme.onErrorContainer)
                        if (estado.pantalla == PantallaCuenta.LOGIN) TextButton(enabled = !estado.cargando,
                            onClick = viewModel::restaurar) { Text("Reintentar sesión guardada") }
                    }
                }
                if (estado.mensaje.isNotBlank()) Text(estado.mensaje, color = MaterialTheme.colorScheme.primary)
                if (cuenta == null) key(estado.pantalla) { AccesoCuenta(estado, viewModel, onDemo) }
                else when (estado.pantalla) {
                    PantallaCuenta.OPERACIONES -> com.example.proyecto_acis.ui.screens.operaciones.GestionCuenta(cuenta, fabrica, estado.servidor,
                        viewModel.modelosOperaciones, viewModel::actualizarPerfil, { operacionClientes = it }, { volverRemoto = it }) {
                            viewModel.navegar(PantallaCuenta.CLIENTES)
                        }
                    PantallaCuenta.CLIENTES -> if (cuenta.rol in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR))
                        com.example.proyecto_acis.ui.screens.operaciones.ClientesCuenta(cuenta, fabrica, estado.servidor, viewModel.modelosOperaciones,
                            viewModel::actualizarPerfil) { operacionClientes = it }
                    PantallaCuenta.USUARIOS -> if (cuenta.rol == RolCuenta.ADMINISTRADOR) UsuariosCuenta(estado, viewModel)
                    PantallaCuenta.PERFIL -> PerfilCuenta(estado, viewModel)
                    else -> InicioCuenta(estado, viewModel)
                }
            }
            if (cuenta != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        BotonDestino("Inicio", estado.pantalla == PantallaCuenta.INICIO, !ocupado) { viewModel.navegar(PantallaCuenta.INICIO) }
                        BotonDestino("Mi perfil", estado.pantalla == PantallaCuenta.PERFIL, !ocupado) { viewModel.navegar(PantallaCuenta.PERFIL) }
                        BotonDestino("Registros", estado.pantalla == PantallaCuenta.OPERACIONES, !ocupado) { viewModel.navegar(PantallaCuenta.OPERACIONES) }
                        if (cuenta.rol == RolCuenta.ADMINISTRADOR) BotonDestino("Usuarios", estado.pantalla == PantallaCuenta.USUARIOS, !ocupado) {
                            viewModel.navegar(PantallaCuenta.USUARIOS)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonDestino(texto: String, seleccionado: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (seleccionado) FilledTonalButton(onClick, enabled = enabled) { Text("✓ $texto") }
    else TextButton(onClick, enabled = enabled) { Text(texto) }
}
