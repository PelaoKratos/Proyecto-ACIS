package com.example.proyecto_acis.ui.screens.cuenta

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Solicita al sistema el permiso de red local necesario para conectar con un servidor de pruebas. */
@Composable
internal fun PermisoRedLocal(servidor: String, ocupado: Boolean, onConcedido: () -> Unit) {
    if (Build.VERSION.SDK_INT < 37) return
    val host = servidor.toHttpUrlOrNull()?.host.orEmpty()
    val segmentos = host.split('.').mapNotNull { it.toIntOrNull() }
    val local = host.endsWith(".local") || (segmentos.size == 4 &&
        (segmentos[0] == 10 || segmentos.take(2) == listOf(192, 168) || segmentos.take(2) == listOf(169, 254) ||
            (segmentos[0] == 172 && segmentos[1] in 16..31))) ||
        (host.contains(':') && (host.startsWith("fc") || host.startsWith("fd") || host.startsWith("fe80:")))
    if (!local) return
    val context = LocalContext.current
    val permiso = "android.permission.ACCESS_LOCAL_NETWORK"
    var concedido by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, permiso) == PackageManager.PERMISSION_GRANTED) }
    val solicitud = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido ->
        concedido = permitido
        if (permitido) onConcedido()
    }
    if (!concedido) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Conexión al computador", style = MaterialTheme.typography.titleMedium)
            Text("Android necesita tu permiso para conectar con el servidor de tu red local.")
            Button(onClick = { solicitud.launch(permiso) }, enabled = !ocupado) { Text("Permitir conexión local") }
        }
    }
}
