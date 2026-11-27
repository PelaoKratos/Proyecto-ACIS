package com.example.proyecto_acis.data.repository.operaciones

import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*

class GestionRepositoryTest {
    private val usuarios = MockWebServer(); private val ops = MockWebServer()
    private lateinit var cuentas: CuentasRepository
    private lateinit var repo: GestionRepository
    private val cliente = """{"id":"c","nombre":"Cliente","version":0,"usuarioId":null}"""
    private val local = """{"id":"l","clienteId":"c","nombre":"Local","direccion":"Prat 120","version":0}"""
    private val equipo = """{"id":"e","localId":"l","nombre":"Equipo","tipo":"Frío","ubicacion":"Patio","esExterior":true,"version":0}"""
    private val orden = """{"id":"o","codigo":"OT-1001","equipoId":"e","clienteId":"c","localId":"l","clienteNombre":"Cliente","localNombre":"Local","equipoNombre":"Equipo","direccion":"Prat 120","descripcion":"Revisar","fechaProgramada":"2026-11-28T13:30:00Z","tipo":"PREVENTIVA","prioridad":"MEDIA","estado":"CREADA","version":0}"""
    private fun pagina(valor: String, p: Int = 0, total: Int = 1) = """{"contenido":[$valor],"pagina":$p,"tamano":100,"total":$total}"""
    private class Memoria : AlmacenSesion {
        var s: SesionGuardada? = null
        override fun leer() = s
        override fun guardar(sesion: SesionGuardada) { s = sesion }
        override fun borrar() { s = null }
    }
    private suspend fun entrar(rol: String = "PLANIFICADOR") {
        usuarios.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":{"id":"persona","nombre":"Prueba","correo":"p@example.test","rol":"$rol","activo":true,"version":0}}"""))
        val c = cuentas.login("p@example.test", "clave prueba"); usuarios.takeRequest()
        repo = GestionRepository(cuentas, c, cuentas.servidor, ops.url("/").toString(), true)
    }
    @Before fun preparar() = runBlocking { usuarios.start(); ops.start(); cuentas = CuentasRepository(Memoria(), true, usuarios.url("/").toString()); entrar() }
    @After fun terminar() { usuarios.shutdown(); ops.shutdown() }
    private fun responder(texto: String, codigo: Int = 200) { ops.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(texto)) }
    private suspend fun fallo(codigo: Int, accion: suspend () -> Unit) {
        try { accion(); fail("Debió rechazar la operación") } catch (error: FalloCuenta) { assertEquals(codigo, error.estado) }
    }
    @Test fun selectoresConsultanTodasLasPaginas() = runBlocking {
        responder(pagina(cliente, 0, 101)); responder(pagina(cliente.replace("\"c\"", "\"c2\""), 1, 101))
        assertEquals(2, repo.clientes().size)
        assertEquals("/api/v1/clientes?pagina=0&tamano=100", ops.takeRequest().path)
        assertEquals("/api/v1/clientes?pagina=1&tamano=100", ops.takeRequest().path)
    }
    @Test fun respuestaDePaginaIncorrectaNoCreaUnBucle() = runBlocking {
        responder(pagina(cliente, 2)); fallo(0) { repo.clientes() }; assertEquals(1, ops.requestCount)
    }
    @Test fun clienteOTecnicoNoPuedenAdministrarPeroSiConsultarOrdenes() = runBlocking {
        entrar("TECNICO")
        fallo(403) { repo.todosLocales() }; assertEquals(0, ops.requestCount)
        responder(pagina(orden)); assertEquals("o", repo.ordenes(0).contenido.first().id)
        assertEquals("Bearer acceso", ops.takeRequest().getHeader("Authorization"))
    }
    @Test fun guardarLocalIncluyeRelacionYVersion() = runBlocking {
        responder(local, 201)
        repo.guardarLocal(FormularioGestion(padreId = "c", nombre = "Local", latitud = "-36.82", longitud = "-73.05"))
        val body = JsonParser.parseString(ops.takeRequest().body.readUtf8()).asJsonObject
        assertEquals("c", body["clienteId"].asString); assertEquals(-36.82, body["latitud"].asDouble, 0.0); assertFalse(body.has("version"))
        responder(local); repo.guardarLocal(FormularioGestion(id = "l", padreId = "c", nombre = "Editado", version = 0))
        assertEquals("PUT", ops.takeRequest().method)
    }
    @Test fun crearOrdenNoEnviaDuenoNiEstadoDesdeElFormulario() = runBlocking {
        responder(orden, 201); repo.guardarOrden(FormularioGestion(padreId = "e", descripcion = "Revisar"))
        val body = JsonParser.parseString(ops.takeRequest().body.readUtf8()).asJsonObject
        assertFalse(body.has("clienteId")); assertFalse(body.has("estado")); assertFalse(body.has("version")); assertEquals("e", body["equipoId"].asString)
    }
    @Test fun editarNoCambiaLaAsignacionPorLaRutaGenerica() = runBlocking {
        responder(orden); repo.guardarOrden(FormularioGestion(id = "o", padreId = "e", descripcion = "Editado", tecnicoId = "otro", version = 3))
        val body = JsonParser.parseString(ops.takeRequest().body.readUtf8()).asJsonObject
        assertFalse(body.has("tecnicoId")); assertEquals(3, body["version"].asInt)
    }
    @Test fun borrarExigeVersionYNoDaExitoSiElServidorRechaza() = runBlocking {
        responder("{}", 409); fallo(409) { repo.eliminar(SeccionGestion.EQUIPOS, "e", 2) }
        assertEquals("/api/v1/equipos/e?version=2", ops.takeRequest().path)
    }
    @Test fun asociarCuentaNoModificaElRolYRequiereVersion() = runBlocking {
        responder(cliente); repo.asociar(ClienteRemoto("c", "Cliente", null, null, 4), "persona-cliente")
        val req = ops.takeRequest(); assertEquals("/api/v1/clientes/c/cuenta", req.path)
        val body = JsonParser.parseString(req.body.readUtf8()).asJsonObject
        assertEquals(4, body["version"].asInt); assertEquals("persona-cliente", body["usuarioId"].asString); assertFalse(body.has("rol"))
    }
    @Test fun fotografiasUsanSesionBinarioYVersionSinReenviarTrasConflicto() = runBlocking {
        entrar("TECNICO")
        responder(orden)
        val o = repo.orden("o"); ops.takeRequest()
        responder(orden, 201)
        val bytes = byteArrayOf(1, 2, 3)
        repo.agregarFoto(o, bytes)
        val subida = ops.takeRequest()
        assertEquals("/api/v1/ordenes/o/evidencias?version=0", subida.path)
        assertEquals("Bearer acceso", subida.getHeader("Authorization"))
        assertEquals("image/jpeg", subida.getHeader("Content-Type"))
        assertArrayEquals(bytes, subida.body.readByteArray())
        responder("{}", 409)
        fallo(409) { repo.agregarFoto(o, bytes) }
        ops.takeRequest()
        assertEquals(3, ops.requestCount)
    }
    @Test fun descargaDeEvidenciasEsAutenticadaYBorradoLlevaVersion() = runBlocking {
        responder("""[{"id":"f","tipoContenido":"image/jpeg"}]""")
        ops.enqueue(MockResponse().setHeader("Content-Type", "image/jpeg").setBody(okio.Buffer().write(byteArrayOf(4, 5))))
        assertArrayEquals(byteArrayOf(4, 5), repo.evidencias("o").single().contenido)
        assertEquals("/api/v1/ordenes/o/evidencias", ops.takeRequest().path)
        assertEquals("Bearer acceso", ops.takeRequest().getHeader("Authorization"))
        responder(orden)
        val o = repo.orden("o"); ops.takeRequest()
        responder(orden)
        repo.eliminarFoto(o, "f")
        assertEquals("/api/v1/ordenes/o/evidencias/f?version=0", ops.takeRequest().path)
    }
}
