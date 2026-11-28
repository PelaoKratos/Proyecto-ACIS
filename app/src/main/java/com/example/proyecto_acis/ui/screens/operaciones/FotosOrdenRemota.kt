package com.example.proyecto_acis.ui.screens.operaciones

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.proyecto_acis.domain.model.EstadoOt
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import com.example.proyecto_acis.ui.state.operaciones.EstadoGestion
import com.example.proyecto_acis.ui.viewmodel.operaciones.GestionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class FotoPreparada(val imagen: ImageBitmap?)

/** Muestra evidencias autorizadas y expone las acciones para adjuntar o retirar fotos remotas. */
@Composable
internal fun FotosOrdenRemota(estado: EstadoGestion, vm: GestionViewModel) {
    val orden = estado.detalle ?: return
    val context = LocalContext.current
    val editable = vm.rol == RolCuenta.TECNICO && orden.estado == EstadoOt.EN_VISITA
    var captura by rememberSaveable(orden.id) { mutableStateOf<String?>(null) }
    var error by rememberSaveable(orden.id) { mutableStateOf("") }
    var borrar by rememberSaveable(orden.id) { mutableStateOf<String?>(null) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && editable && !estado.cargando) vm.agregarFoto(orden, context, uri)
    }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        val archivo = captura?.let(::File)
        captura = null
        if (archivo != null) {
            if (tomada && editable && !estado.cargando) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
                vm.agregarFoto(orden, context, uri, archivo)
            } else archivo.delete()
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Fotografías de la visita", style = MaterialTheme.typography.titleMedium)
            if (editable) {
                Text("Adjunta hasta seis fotos. El cliente las verá al recibir el informe.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !estado.cargando, onClick = {
                        try { galeria.launch("image/*"); error = "" }
                        catch (_: Exception) { error = "No se pudo abrir la galería." }
                    }) { Text("Galería") }
                    OutlinedButton(enabled = !estado.cargando, onClick = {
                        try {
                            val carpeta = File(context.cacheDir, "capturas_remotas").apply { check(isDirectory || mkdirs()) }
                            val archivo = File.createTempFile("foto_", ".jpg", carpeta)
                            captura = archivo.absolutePath
                            camara.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo))
                            error = ""
                        } catch (_: Exception) {
                            captura?.let { File(it).delete() }; captura = null
                            error = "No se pudo abrir la cámara. Puedes elegir una foto de la galería."
                        }
                    }) { Text("Cámara") }
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(enabled = !estado.cargando, onClick = { vm.cargarFotos(orden) }) {
                Text(if (estado.fotosCargadas) "Actualizar fotografías" else "Ver fotografías")
            }
            if (estado.fotosCargadas && estado.evidencias.isEmpty()) Text("Esta orden no tiene fotografías adjuntas.")
            estado.evidencias.forEachIndexed { indice, foto ->
                val preparada by produceState<FotoPreparada?>(null, foto) {
                    value = withContext(Dispatchers.Default) {
                        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(foto.contenido, 0, foto.contenido.size, limites)
                        FotoPreparada(if (limites.outWidth in 1..2048 && limites.outHeight in 1..2048)
                            BitmapFactory.decodeByteArray(foto.contenido, 0, foto.contenido.size)?.asImageBitmap()
                        else null)
                    }
                }
                preparada?.imagen?.let { Image(it, "Fotografía ${indice + 1} de la visita", Modifier.fillMaxWidth().heightIn(max = 280.dp), contentScale = ContentScale.Fit) }
                    ?: Text(if (preparada == null) "Preparando fotografía ${indice + 1}…" else "No se pudo mostrar la fotografía ${indice + 1}. Actualiza las fotografías para reintentar.")
                if (editable) TextButton(enabled = !estado.cargando, onClick = { borrar = foto.id }) { Text("Eliminar fotografía ${indice + 1}") }
            }
        }
    }
    borrar?.let { id ->
        AlertDialog(onDismissRequest = { borrar = null }, title = { Text("¿Eliminar fotografía?") },
            text = { Text("La fotografía se retirará del informe de esta visita.") },
            confirmButton = { TextButton(enabled = !estado.cargando, onClick = { borrar = null; vm.eliminarFoto(orden, id) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { borrar = null }) { Text("Cancelar") } })
    }
}
