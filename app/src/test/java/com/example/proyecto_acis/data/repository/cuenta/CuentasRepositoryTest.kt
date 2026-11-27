package com.example.proyecto_acis.data.repository.cuenta

import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.domain.model.cuenta.*
import com.google.gson.JsonParser
import kotlinx.coroutines.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class CuentasRepositoryTest {
    private val servidor = MockWebServer()
    private val cuenta = """{"id":"cuenta-1","nombre":"Matías","correo":"cuenta@example.test","rol":"CLIENTE","activo":true,"version":0}"""
    private val tokens get() = """{"tokenAcceso":"acceso-1","tokenRenovacion":"renovar-1","venceEnSegundos":900,"usuario":$cuenta}"""
    private class Memoria : AlmacenSesion {
        var sesion: SesionGuardada? = null
        var fallar = false
        override fun leer() = sesion
        override fun guardar(sesion: SesionGuardada) { if (fallar) error("Sin almacenamiento"); this.sesion = sesion }
        override fun borrar() { sesion = null }
    }
    private val memoria = Memoria()
    private lateinit var repo: CuentasRepository
    @Before fun preparar() { servidor.start(); repo = CuentasRepository(memoria, true, servidor.url("/").toString()) }
    @After fun terminar() { servidor.shutdown() }
    private fun responder(texto: String, estado: Int = 200) {
        servidor.enqueue(MockResponse().setResponseCode(estado).setHeader("Content-Type", "application/json").setBody(texto))
    }
    private suspend fun entrar() { responder(tokens); repo.login("cuenta@example.test", "clave de prueba"); servidor.takeRequest() }
    private suspend fun fallo(estado: Int, accion: suspend () -> Unit): FalloCuenta {
        try { accion(); fail("Debió rechazar la solicitud") } catch (error: FalloCuenta) { assertEquals(estado, error.estado); return error }
        error("Sin error esperado")
    }

    @Test fun loginGuardaSoloTokensYEnvioDeClaveNoLaRecorta() = runBlocking {
        responder(tokens)
        val usuario = repo.login(" cuenta@example.test ", " clave de prueba ")
        val peticion = servidor.takeRequest()
        assertEquals("/api/v1/auth/login", peticion.path)
        val body = JsonParser.parseString(peticion.body.readUtf8()).asJsonObject
        assertEquals("cuenta@example.test", body["correo"].asString)
        assertEquals(" clave de prueba ", body["clave"].asString)
        assertNull(peticion.getHeader("Authorization"))
        assertEquals(RolCuenta.CLIENTE, usuario.rol)
        assertEquals("renovar-1", memoria.sesion?.renovacion)
    }

    @Test fun registrarNoEnviaRolNiIniciaSesion() = runBlocking {
        responder(cuenta, 201)
        repo.registrar(" Matías ", " cuenta@example.test ", "clave de prueba")
        val body = JsonParser.parseString(servidor.takeRequest().body.readUtf8()).asJsonObject
        assertFalse(body.has("rol")); assertEquals("Matías", body["nombre"].asString)
        assertNull(memoria.sesion)
    }

    @Test fun restaurarCompruebaPerfilConElServidor() = runBlocking {
        memoria.sesion = SesionGuardada(servidor.url("/").toString(), "anterior", "renovar")
        responder(cuenta)
        assertEquals("cuenta-1", repo.restaurar()?.id)
        assertEquals("Bearer anterior", servidor.takeRequest().getHeader("Authorization"))
    }

    @Test fun restaurarNoUsaTokensDeOtroServidor() = runBlocking {
        memoria.sesion = SesionGuardada("https://otro.example.test/", "anterior", "renovar")
        assertNull(repo.restaurar()); assertNull(memoria.sesion); assertEquals(0, servidor.requestCount)
    }

    @Test fun renovarRotaTokensYReintentaSoloUnaVez() = runBlocking {
        entrar(); responder("{}", 401); responder(tokens.replace("acceso-1", "acceso-2").replace("renovar-1", "renovar-2")); responder(cuenta)
        assertEquals("cuenta-1", repo.perfil().id)
        assertEquals("Bearer acceso-1", servidor.takeRequest().getHeader("Authorization"))
        val renovar = servidor.takeRequest()
        assertEquals("/api/v1/auth/renovar", renovar.path)
        assertFalse(renovar.body.readUtf8().contains("clave"))
        assertEquals("Bearer acceso-2", servidor.takeRequest().getHeader("Authorization"))
        assertEquals("renovar-2", memoria.sesion?.renovacion)
    }

    @Test fun renovacionRechazadaBorraSesion() = runBlocking {
        entrar(); responder("{}", 401); responder("{}", 401)
        fallo(401) { repo.perfil() }; assertNull(memoria.sesion)
        assertEquals(3, servidor.requestCount)
    }

    @Test fun segundo401NoCreaBucleDeRenovacion() = runBlocking {
        entrar(); responder("{}", 401); responder(tokens); responder("{}", 401)
        fallo(401) { repo.perfil() }; assertNull(memoria.sesion)
        assertEquals(4, servidor.requestCount)
    }

    @Test fun permisoDenegadoNoRenuevaNiBorraSesion() = runBlocking {
        entrar(); responder("{}", 403)
        fallo(403) { repo.usuarios(0) }; assertNotNull(memoria.sesion)
        assertEquals(2, servidor.requestCount)
    }

    @Test fun servidorCaidoConservaSesionParaReintentar() = runBlocking {
        entrar(); responder("{}", 503)
        fallo(503) { repo.perfil() }; assertNotNull(memoria.sesion)
    }

    @Test fun recuperacionYRestablecimientoCompruebanErroresHttp() = runBlocking {
        responder("{}", 400); fallo(400) { repo.recuperar("cuenta@example.test") }
        responder("{}", 400); fallo(400) { repo.restablecer("codigo", "clave de prueba") }
        responder("", 204); repo.restablecer("codigo", "clave de prueba")
        assertNull(memoria.sesion)
    }

    @Test fun editarEnviaVersionYDevuelveNombreConfirmado() = runBlocking {
        entrar(); responder(cuenta.replace("Matías", "Brian").replace("\"version\":0", "\"version\":1"))
        val editada = repo.editar(" Brian ", 0)
        assertEquals("Brian", editada.nombre); assertEquals(1, editada.version)
        val body = JsonParser.parseString(servidor.takeRequest().body.readUtf8()).asJsonObject
        assertEquals(0, body["version"].asInt); assertEquals("Brian", body["nombre"].asString)
    }

    @Test fun erroresPorCampoLleganSinPerderSuEtiqueta() = runBlocking {
        responder("""{"mensaje":"Revisa los campos.","campos":{"correo":"Este correo ya está registrado."}}""", 409)
        val error = fallo(409) { repo.registrar("Matías", "cuenta@example.test", "clave de prueba") }
        assertEquals("Este correo ya está registrado.", error.campos["correo"])
    }

    @Test fun cerrarBorraTokensAunqueElServidorFalle() = runBlocking {
        entrar(); responder("{}", 503)
        assertFalse(repo.cerrar()); assertNull(memoria.sesion)
    }

    @Test fun cambiarServidorEliminaLaSesionAnterior() = runBlocking {
        entrar(); repo.configurar("https://nuevo.example.test")
        assertEquals("https://nuevo.example.test/", repo.servidor)
        assertNull(memoria.sesion)
        fallo(401) { repo.perfil() }; assertEquals(1, servidor.requestCount)
    }

    @Test fun errorDeAlmacenamientoRevocaLaSesionRecienCreada() = runBlocking {
        memoria.fallar = true; responder(tokens); responder("", 204)
        fallo(401) { repo.login("cuenta@example.test", "clave de prueba") }
        assertNull(memoria.sesion)
        servidor.takeRequest()
        assertEquals("/api/v1/auth/logout", servidor.takeRequest().path)
    }

    @Test fun consultasConcurrentesNoRenuevanElMismoTokenDosVeces() = runBlocking {
        entrar(); responder("{}", 401); responder(tokens); responder(cuenta); responder(cuenta)
        coroutineScope { listOf(async { repo.perfil() }, async { repo.perfil() }).awaitAll() }
        val rutas = (1..4).map { servidor.takeRequest(3, TimeUnit.SECONDS)?.path }
        assertEquals(1, rutas.count { it == "/api/v1/auth/renovar" })
    }
}
