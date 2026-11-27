package com.example.proyecto_acis.ui.cuenta

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import com.example.proyecto_acis.AcisApplication
import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.ui.screens.cuenta.PantallasCuenta
import com.example.proyecto_acis.ui.theme.ProyectoACISTheme
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel
import com.example.proyecto_acis.ui.viewmodel.AcisViewModelFactory
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CuentasPantallaTest {
    @get:Rule val compose = createComposeRule()
    private val servidor = MockWebServer()
    private lateinit var vm: CuentasViewModel
    private val usuario = """{"id":"cuenta-1","nombre":"Matías","correo":"cuenta@example.test","rol":"CLIENTE","activo":true,"version":0}"""
    private class Memoria : AlmacenSesion {
        var sesion: SesionGuardada? = null
        override fun leer() = sesion
        override fun guardar(sesion: SesionGuardada) { this.sesion = sesion }
        override fun borrar() { sesion = null }
    }
    private val memoria = Memoria()

    @Before fun preparar() {
        servidor.start()
        val direccion = servidor.url("/").toString()
        compose.setContent {
            ProyectoACISTheme {
                vm = androidx.compose.runtime.remember {
                    CuentasViewModel(CuentasRepository(memoria, true, direccion))
                }
                val app = ApplicationProvider.getApplicationContext<AcisApplication>()
                PantallasCuenta(vm, AcisViewModelFactory(app.container), {})
            }
        }
        esperar()
    }
    @After fun terminar() { servidor.shutdown() }
    private fun esperar() { compose.waitUntil(15_000) { !vm.estado.value.cargando } }
    private fun respuesta(texto: String, codigo: Int = 200) {
        servidor.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(texto))
    }
    private fun click(texto: String) { compose.onNodeWithText(texto).performScrollTo().performClick() }
    private fun campo(nombre: String, valor: String) { compose.onNodeWithText(nombre).performScrollTo().performTextInput(valor) }
    private fun entrar(rol: String = "CLIENTE") {
        respuesta("""{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":${usuario.replace("CLIENTE", rol)}}""")
        campo("Correo", "cuenta@example.test"); campo("Clave", "clave segura")
        click("Iniciar sesión"); esperar()
    }

    @Test fun loginPerfilYCierreMantienenSeparadaLaDemostracion() {
        entrar()
        compose.onNodeWithText("Hola, Matías").assertIsDisplayed()
        capturar("inicio-cliente.png")
        compose.onNodeWithText("Explorar demostración local").assertDoesNotExist()
        compose.onNodeWithText("Usuarios").assertDoesNotExist()
        compose.onNodeWithText("Mi perfil").performClick()
        compose.onNodeWithText("Nombre").performTextReplacement("Brian")
        respuesta(usuario.replace("Matías", "Brian").replace("\"version\":0", "\"version\":1"))
        click("Guardar nombre"); esperar()
        compose.onNodeWithText("Nombre actualizado.").assertExists()
        capturar("perfil-cliente.png")
        respuesta("", 204)
        click("Cerrar sesión")
        compose.onAllNodesWithText("Cerrar sesión").onLast().performClick()
        esperar()
        compose.onNodeWithText("Bienvenido a ACIS").assertExists()
        assertNull(memoria.sesion)
    }

    @Test fun formularioInvalidoNoEnviaDatosAlServidor() {
        click("Crear una cuenta")
        click("Crear cuenta")
        compose.onNodeWithText("Ingresa tu nombre.").assertExists()
        compose.onNodeWithText("Ingresa un correo válido.").assertExists()
        assertEquals(0, servidor.requestCount)
    }

    @Test fun registroYRecuperacionCompletanElRecorridoConConfirmaciones() {
        click("Crear una cuenta")
        campo("Nombre", "Matías"); campo("Correo", "cuenta@example.test")
        campo("Clave", "clave segura"); campo("Repite la clave", "clave segura")
        respuesta(usuario, 201)
        click("Crear cuenta"); esperar()
        compose.onNodeWithText("Cuenta creada. Inicia sesión con tu correo y clave.").assertExists()
        click("Olvidé mi clave")
        campo("Correo", "cuenta@example.test")
        respuesta("{}")
        click("Enviar código"); esperar()
        compose.onNodeWithText("Cambia tu clave").assertExists()
        campo("Código del correo", "a".repeat(43))
        campo("Nueva clave", "nueva clave"); campo("Repite la clave", "nueva clave")
        respuesta("", 204)
        click("Guardar nueva clave"); esperar()
        compose.onNodeWithText("Clave actualizada. Inicia sesión nuevamente.").assertExists()
    }

    @Test fun administradorVeUsuariosYElErrorDelUltimoAdministrador() {
        entrar("ADMINISTRADOR")
        val admin = usuario.replace("CLIENTE", "ADMINISTRADOR")
        respuesta("""{"contenido":[$admin],"pagina":0,"tamano":20,"total":1}""")
        click("Administrar usuarios"); esperar()
        compose.onNodeWithText("Matías · tú").assertExists()
        capturar("usuarios-administrador.png")
        click("Rol: Administrador ▾")
        compose.onNodeWithText("Cliente").performClick()
        click("Guardar permisos")
        respuesta("""{"mensaje":"Debe quedar al menos un administrador activo.","campos":{}}""", 409)
        compose.onNodeWithText("Confirmar").performClick(); esperar()
        compose.onNodeWithText("Debe quedar al menos un administrador activo.").assertExists()
        assertNotNull(memoria.sesion)
    }

    private fun capturar(nombre: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val salida = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val carpeta = (salida?.let { File(it, "capturas-cuentas") }
            ?: File(context.getExternalFilesDir(null), "capturas-cuentas")).apply { mkdirs() }
        File(carpeta, nombre).outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
