package com.example.proyecto_acis.data.repository.operaciones

import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.local.operaciones.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*

class ClientesRepositoryTest {
    private val usuarios = MockWebServer()
    private val operaciones = MockWebServer()
    private val persona = """{"id":"cuenta-1","nombre":"Prueba","correo":"p@example.test","rol":"PLANIFICADOR","activo":true,"version":0}"""
    private val clienteJson = """{"id":"cliente-1","nombre":"Cliente","horasLlegada":4,"horasResolucion":24,"version":0}"""
    private val paginaJson get() = """{"contenido":[$clienteJson],"pagina":0,"tamano":20,"total":1}"""
    private class Sesiones : AlmacenSesion {
        var dato: SesionGuardada? = null
        override fun leer() = dato
        override fun guardar(sesion: SesionGuardada) { dato = sesion }
        override fun borrar() { dato = null }
    }
    private class Cache : CacheClientes {
        val datos = mutableMapOf<String, PaginaClientes>()
        var fallar = false
        override fun guardar(espacio: String, pagina: PaginaClientes) { if (fallar) error("Sin espacio"); datos[espacio] = pagina }
        override fun leer(espacio: String, pagina: Int) = datos[espacio]
        override fun borrar(espacio: String) { if (fallar) error("Sin espacio"); datos.remove(espacio) }
    }
    private lateinit var cuentas: CuentasRepository
    private lateinit var repo: ClientesRepository
    private val cache = Cache()
    @Before fun preparar() = runBlocking {
        usuarios.start(); operaciones.start()
        cuentas = CuentasRepository(Sesiones(), true, usuarios.url("/").toString())
        usuarios.enqueue(MockResponse().setHeader("Content-Type","application/json").setBody("""{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":$persona}"""))
        val cuenta = cuentas.login("p@example.test", "clave prueba")
        usuarios.takeRequest()
        repo = ClientesRepository(cuentas, cuenta, cuentas.servidor, operaciones.url("/").toString(), true, cache)
    }
    @After fun terminar() { usuarios.shutdown(); operaciones.shutdown() }
    private fun responder(texto: String, codigo: Int = 200) { operaciones.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type","application/json").setBody(texto)) }
    private suspend fun fallo(codigo: Int, accion: suspend () -> Unit) {
        try { accion(); fail("Debe rechazar la solicitud") } catch (error: FalloCuenta) { assertEquals(codigo, error.estado) }
    }

    @Test fun listadoUsaSesionYGuardaLaPaginaEnSuEspacio() = runBlocking {
        responder(paginaJson); assertEquals(1, repo.listar(0).total)
        val peticion = operaciones.takeRequest()
        assertEquals("Bearer acceso", peticion.getHeader("Authorization"))
        assertEquals("/api/v1/clientes?pagina=0&tamano=20", peticion.path)
        assertEquals(1, cache.datos.size)
        assertTrue(cache.datos.containsKey(EspacioClientes.de(cuentas.servidor, repo.servidor, "cuenta-1")))
    }
    @Test fun crearEditarYEliminarEnvianLaVersionConfirmada() = runBlocking {
        responder(clienteJson,201)
        val creado = repo.crear(DatosClienteRemoto(" Cliente ","4","24"))
        assertEquals("POST", operaciones.takeRequest().method)
        responder(clienteJson.replace("\"version\":0","\"version\":1"))
        val editado = repo.editar(creado,DatosClienteRemoto("Cliente","4","24"))
        val body = JsonParser.parseString(operaciones.takeRequest().body.readUtf8()).asJsonObject
        assertEquals(0,body["version"].asInt)
        responder("",204); repo.eliminar(editado)
        assertEquals("/api/v1/clientes/cliente-1?version=1",operaciones.takeRequest().path)
    }
    @Test fun formularioInvalidoNoHacePeticiones() = runBlocking {
        fallo(0) { repo.crear(DatosClienteRemoto("Cliente","4","")) }
        assertEquals(0,operaciones.requestCount)
    }
    @Test fun conflictoNoModificaLaCopiaLocal() = runBlocking {
        responder(paginaJson); val guardado=repo.listar(0).contenido.first()
        responder("""{"mensaje":"El cliente cambió.","campos":{}}""",409)
        fallo(409) { repo.editar(guardado,DatosClienteRemoto("Otro")) }
        assertEquals("Cliente",cache.datos.values.first().contenido.first().nombre)
    }
    @Test fun accesoRevocadoEliminaSoloSuCache() = runBlocking {
        responder(paginaJson); repo.listar(0)
        cache.datos["otra-cuenta"] = PaginaClientes(emptyList(),0,20,0)
        responder("{}",403); fallo(403) { repo.listar(0) }
        assertEquals(setOf("otra-cuenta"),cache.datos.keys)
    }
    @Test fun cerrarSesionNoPermiteReutilizarElRepositorioDeClientes() = runBlocking {
        usuarios.enqueue(MockResponse().setResponseCode(204)); cuentas.cerrar()
        fallo(401) { repo.listar(0) }; assertEquals(0,operaciones.requestCount)
    }
    @Test fun cambioDeCuentaNoUsaTokensDeLaNuevaCuenta() = runBlocking {
        usuarios.enqueue(MockResponse().setHeader("Content-Type","application/json").setBody("""{"tokenAcceso":"otro","tokenRenovacion":"renovar-otro","venceEnSegundos":900,"usuario":${persona.replace("cuenta-1","cuenta-2")}}"""))
        cuentas.login("otra@example.test","clave prueba")
        fallo(401) { repo.listar(0) }; assertEquals(0,operaciones.requestCount)
    }
    @Test fun falloDeCacheNoConvierteUnGuardadoRemotoEnError() = runBlocking {
        cache.fallar=true
        responder(clienteJson,201)
        assertEquals("cliente-1",repo.crear(DatosClienteRemoto("Cliente")).id)
        responder(paginaJson); assertEquals(1,repo.listar(0).contenido.size)
    }
    @Test fun consultaNoSeSustituyePorDatosCacheadosSiElServidorNoAutoriza() = runBlocking {
        responder(paginaJson); repo.listar(0)
        responder("{}",503); fallo(503) { repo.listar(0) }
        assertEquals(1,cache.datos.size)
    }
    @Test fun falloDeBorradoNoQuitaLaCopiaLocal() = runBlocking {
        responder(paginaJson); val cliente=repo.listar(0).contenido.first()
        responder("{}",409); fallo(409) { repo.eliminar(cliente) }
        assertEquals(1,cache.datos.size)
    }
}
