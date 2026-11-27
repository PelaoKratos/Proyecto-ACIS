package com.example.proyecto_acis.ui.operaciones

import android.widget.DatePicker
import android.widget.TimePicker
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.GestionRepository
import com.example.proyecto_acis.ui.screens.operaciones.GestionRemota
import com.example.proyecto_acis.ui.theme.ProyectoACISTheme
import com.example.proyecto_acis.ui.viewmodel.operaciones.GestionViewModel
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GestionPantallaTest {
    @get:Rule val compose = createComposeRule()
    private val usuarios = MockWebServer(); private val ops = MockWebServer()
    private lateinit var vm: GestionViewModel
    private val cliente = """{"id":"c","nombre":"Cliente de ejemplo","version":0}"""
    private val local = """{"id":"l","clienteId":"c","nombre":"Local de ejemplo","direccion":"Prat 120","version":0}"""
    private val equipo = """{"id":"e","localId":"l","nombre":"Equipo de ejemplo","tipo":"Frío","ubicacion":"","esExterior":false,"version":0}"""
    private val tecnico = """{"id":"t","nombre":"Técnico de ejemplo","correo":"t@example.test","rol":"TECNICO","activo":true}"""
    private val orden = """{"id":"o","codigo":"OT-1001","equipoId":"e","clienteId":"c","localId":"l","clienteNombre":"Cliente de ejemplo","localNombre":"Local de ejemplo","equipoNombre":"Equipo de ejemplo","direccion":"Prat 120","descripcion":"Revisar equipo","fechaProgramada":"2026-11-28T13:30:00Z","tipo":"PREVENTIVA","prioridad":"MEDIA","estado":"ASIGNADA","tecnicoId":"t","tecnicoNombre":"Técnico de ejemplo","version":0}"""
    private fun pagina(valor: String = "", tamano: Int = 100) = """{"contenido":[$valor],"pagina":0,"tamano":$tamano,"total":${if (valor.isEmpty()) 0 else 1}}"""
    private fun responder(texto: String, codigo: Int = 200) { ops.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(texto)) }
    @Before fun preparar() { usuarios.start(); ops.start() }
    @After fun cerrar() { usuarios.shutdown(); ops.shutdown() }
    private fun montar(rol: String = "PLANIFICADOR", inicial: String = pagina(tamano = 20)) {
        val memoria = object : AlmacenSesion {
            var s: SesionGuardada? = null
            override fun leer() = s
            override fun guardar(sesion: SesionGuardada) { s = sesion }
            override fun borrar() { s = null }
        }
        val cuentas = CuentasRepository(memoria, true, usuarios.url("/").toString())
        usuarios.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":{"id":"persona","nombre":"Prueba","correo":"p@example.test","rol":"$rol","activo":true,"version":0}}"""))
        val cuenta = runBlocking { cuentas.login("p@example.test", "clave prueba") }
        val repo = GestionRepository(cuentas, cuenta, cuentas.servidor, ops.url("/").toString(), true)
        responder(inicial)
        compose.setContent { ProyectoACISTheme { Surface {
            vm = remember { GestionViewModel(repo) {} }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { GestionRemota(vm) }
        } } }
        esperar()
    }
    private fun esperar() { compose.waitUntil(15_000) { !vm.estado.value.cargando } }
    private fun tocar(texto: String) { compose.onNode(hasText(texto) and hasClickAction()).performScrollTo().performClick() }
    private fun escribir(campo: String, valor: String) { compose.onNodeWithText(campo).performScrollTo().performTextReplacement(valor) }
    @Test fun recorridoLocalEquipoYOrden() {
        montar()
        responder(pagina(cliente)); responder(pagina(tamano = 20)); tocar("Locales"); esperar()
        responder(pagina(cliente)); tocar("Crear local"); esperar()
        tocar("Seleccionar Cliente"); tocar("Cliente de ejemplo")
        escribir("Nombre", "Local de ejemplo"); escribir("Dirección · opcional", "Prat 120")
        responder(local, 201); responder(pagina(cliente)); responder(pagina(local, 20)); tocar("Guardar registro"); esperar()
        responder(pagina(local)); responder(pagina(tamano = 20)); tocar("Equipos"); esperar()
        responder(pagina(local)); tocar("Crear equipo"); esperar()
        tocar("Seleccionar Local"); tocar("Local de ejemplo · Prat 120")
        escribir("Nombre", "Equipo de ejemplo"); escribir("Tipo de equipo", "Frío")
        responder(equipo, 201); responder(pagina(local)); responder(pagina(equipo, 20)); tocar("Guardar registro"); esperar()
        responder(pagina(tamano = 20)); tocar("Órdenes"); esperar()
        responder(pagina(cliente)); responder(pagina(local)); responder(pagina(equipo)); responder(pagina(tecnico)); tocar("Crear orden"); esperar()
        tocar("Seleccionar Equipo"); tocar("Equipo de ejemplo · Local de ejemplo · Cliente de ejemplo")
        escribir("Trabajo solicitado", "Revisar equipo")
        compose.onNodeWithText("Cambiar fecha").assertExists()
        compose.onNodeWithText("Cambiar hora").assertExists()
        tocar("Sin asignar"); tocar("Técnico de ejemplo · t@example.test")
        responder(orden, 201); responder(pagina(orden, 20)); tocar("Guardar orden"); esperar()
        responder(orden); tocar("Ver orden"); esperar()
        compose.onNodeWithText("Estado: Asignada").assertExists()
        compose.onNodeWithText("Ver ubicación en Maps").assertExists()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val carpeta = File(context.getExternalFilesDir(null), "capturas-cierre-etapa3").apply { mkdirs() }
        File(carpeta, "orden-asignada.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
    @Test fun selectoresNativosAbrenYConfirmanFechaYHora() {
        montar()
        responder(pagina(cliente)); responder(pagina(local)); responder(pagina(equipo)); responder(pagina(tecnico))
        tocar("Crear orden"); esperar()
        tocar("Cambiar fecha")
        onView(isAssignableFrom(DatePicker::class.java)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
        tocar("Cambiar hora")
        onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
    }
    @Test fun tecnicoConsultaSinBotonesDeGestion() {
        montar("TECNICO", pagina(orden, 20))
        compose.onNodeWithText("Crear orden").assertDoesNotExist()
        compose.onNodeWithText("Crear local").assertDoesNotExist()
        responder(orden); tocar("Ver orden"); esperar()
        compose.onNodeWithText("Trabajo solicitado").assertExists()
        compose.onNodeWithText("Asignar o cambiar técnico").assertDoesNotExist()
        compose.onNodeWithText("Eliminar orden").assertDoesNotExist()
    }
    @Test fun tecnicoCompletaVisitaConFotoSinPerderElTextoDelInforme() {
        fun estado(nombre: String, version: Int) = orden.replace("\"ASIGNADA\"", "\"$nombre\"").replace("\"version\":0", "\"version\":$version")
        montar("TECNICO", pagina(orden, 20))
        responder(orden); tocar("Ver orden"); esperar()
        responder(estado("ACEPTADA", 1)); tocar("Aceptar orden"); esperar()
        responder(estado("EN_VISITA", 2)); tocar("Registrar llegada sin ubicación"); esperar()
        escribir("Diagnóstico", "Filtro sucio")
        escribir("Actividad realizada", "Limpieza y prueba")
        escribir("Materiales y repuestos", "Filtro nuevo")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val archivo = File.createTempFile("foto_test_", ".jpg", context.cacheDir)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        archivo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }; bitmap.recycle()
        try {
            responder(estado("EN_VISITA", 3), 201)
            compose.runOnIdle { vm.agregarFoto(requireNotNull(vm.estado.value.detalle), context, android.net.Uri.fromFile(archivo)) }
            esperar()
            compose.onNodeWithText("Filtro sucio").assertExists()
            compose.onNodeWithText("Limpieza y prueba").assertExists()
            responder("""[{"id":"foto","tipoContenido":"image/jpeg"}]""")
            ops.enqueue(MockResponse().setHeader("Content-Type", "image/jpeg").setBody(okio.Buffer().write(archivo.readBytes())))
            tocar("Ver fotografías"); esperar()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription("Fotografía 1 de la visita").fetchSemanticsNodes().isNotEmpty()
            }
            responder(estado("PENDIENTE_CONFORMIDAD", 4)); tocar("Finalizar informe"); esperar()
            compose.onNodeWithText("Estado: Pendiente de conformidad").assertExists()
            compose.onNodeWithText("Galería").assertDoesNotExist()
        } finally { archivo.delete() }
    }
    @Test fun clienteObservaYApruebaUnInformeConConfirmacion() {
        fun estado(nombre: String, version: Int) = orden.replace("\"ASIGNADA\"", "\"$nombre\"").replace("\"version\":0", "\"version\":$version")
        val pendiente = estado("PENDIENTE_CONFORMIDAD", 4)
        montar("CLIENTE", pagina(pendiente, 20))
        responder(pendiente); tocar("Ver orden"); esperar()
        compose.onNodeWithText("Registrar llegada sin ubicación").assertDoesNotExist()
        escribir("Observación o desacuerdo", "Revisar ruido")
        responder(estado("OBSERVADA", 5)); tocar("Enviar observación"); esperar()
        compose.onNodeWithText("Aprobar trabajo (Cerrar orden)").assertDoesNotExist()
        responder(estado("PENDIENTE_CONFORMIDAD", 6)); tocar("Actualizar orden"); esperar()
        tocar("Aprobar trabajo (Cerrar orden)")
        compose.onNodeWithText("¿Aprobar trabajo?").assertExists()
        responder(estado("CERRADA", 7))
        compose.onNode(hasText("Aprobar") and hasClickAction()).performClick()
        esperar()
        compose.onNodeWithText("Estado: Cerrada").assertExists()
    }
}
