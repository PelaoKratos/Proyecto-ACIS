package com.example.proyecto_acis.ui.viewmodel

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.local.operaciones.CacheClientes
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.*
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.model.EstadoOt
import com.example.proyecto_acis.ui.state.cuenta.PantallaCuenta
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel
import com.example.proyecto_acis.ui.viewmodel.operaciones.*
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RemotosViewModelTest {
    private val usuarios = MockWebServer()
    private val ops = MockWebServer()
    private val modelos = ViewModelStore()
    private var numeroModelo = 0
    private lateinit var cuentas: CuentasRepository
    private val memoria = object : AlmacenSesion {
        var sesion: SesionGuardada? = null
        override fun leer() = sesion
        override fun guardar(sesion: SesionGuardada) { this.sesion = sesion }
        override fun borrar() { sesion = null }
    }
    private val cache = object : CacheClientes {
        override fun guardar(espacio: String, pagina: PaginaClientes) = Unit
        override fun leer(espacio: String, pagina: Int): PaginaClientes? = null
        override fun borrar(espacio: String) = Unit
    }
    private fun persona(rol: String = "PLANIFICADOR", nombre: String = "Prueba", version: Int = 0) =
        """{"id":"persona","nombre":"$nombre","correo":"p@example.test","rol":"$rol","activo":true,"version":$version}"""
    private val cliente = """{"id":"c","nombre":"Comercio","horasLlegada":4,"horasResolucion":24,"version":0}"""
    private val local = """{"id":"l","clienteId":"c","nombre":"Sucursal","direccion":"Prat 120","latitud":-36.82,"longitud":-73.05,"version":0}"""
    private val equipo = """{"id":"e","localId":"l","nombre":"Cámara","tipo":"Frío","ubicacion":"Patio","esExterior":true,"ultimaMantencion":"2026-01-01","version":0}"""
    private fun orden(estado: String = "ASIGNADA", version: Int = 0) =
        """{"id":"o","codigo":"OT-1","equipoId":"e","clienteId":"c","localId":"l","clienteNombre":"Comercio","localNombre":"Sucursal","equipoNombre":"Cámara","direccion":"Prat 120","descripcion":"Revisar equipo","fechaProgramada":"2026-12-28T13:30:00Z","tipo":"PREVENTIVA","prioridad":"MEDIA","estado":"$estado","tecnicoId":"persona","tecnicoNombre":"Prueba","version":$version}"""
    private fun pagina(contenido: String = "") = """{"contenido":[$contenido],"pagina":0,"tamano":20,"total":${if (contenido.isBlank()) 0 else 1}}"""
    private fun responder(servidor: MockWebServer, texto: String = "", codigo: Int = 200) {
        servidor.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(texto))
    }
    private fun respuesta(texto: String = "", codigo: Int = 200) = responder(ops, texto, codigo)
    private fun tokens(rol: String = "PLANIFICADOR") =
        """{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":${persona(rol)}}"""
    private fun <T : ViewModel> conservar(vm: T): T = vm.also { modelos.put("modelo-${numeroModelo++}", it) }
    private fun esperar(terminado: () -> Boolean) {
        val limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
        do {
            shadowOf(Looper.getMainLooper()).idle()
            if (terminado()) return
            Thread.sleep(5)
        } while (System.nanoTime() < limite)
        fail("El ViewModel no terminó la operación dentro del límite")
    }
    private fun esperar(vm: CuentasViewModel) = esperar { !vm.estado.value.cargando }
    private fun esperar(vm: ClientesViewModel) = esperar { !vm.estado.value.cargando }
    private fun esperar(vm: GestionViewModel) = esperar { !vm.estado.value.cargando }
    @Before fun preparar() {
        usuarios.start(); ops.start()
        cuentas = CuentasRepository(memoria, true, usuarios.url("/").toString())
    }
    @After fun cerrar() { modelos.clear(); usuarios.shutdown(); ops.shutdown() }
    private fun entrar(rol: String = "PLANIFICADOR"): Cuenta = runBlocking {
        responder(usuarios, tokens(rol))
        cuentas.login("p@example.test", "clave prueba")
    }
    private fun cuentaVm(): CuentasViewModel = conservar(CuentasViewModel(cuentas)).also { esperar(it) }
    private fun clientesVm(invalidado: () -> Unit = {}): ClientesViewModel {
        val cuenta = entrar()
        respuesta(pagina(cliente))
        return conservar(ClientesViewModel(ClientesRepository(cuentas, cuenta, cuentas.servidor, ops.url("/").toString(), true, cache), invalidado)).also { esperar(it) }
    }
    private fun gestionVm(rol: String = "PLANIFICADOR", invalidado: () -> Unit = {}): GestionViewModel {
        val cuenta = entrar(rol)
        respuesta(pagina(orden()))
        return conservar(GestionViewModel(GestionRepository(cuentas, cuenta, cuentas.servidor, ops.url("/").toString(), true), invalidado)).also { esperar(it) }
    }
    private fun referenciasOrden() { respuesta(pagina(cliente)); respuesta(pagina(local)); respuesta(pagina(equipo)); respuesta(pagina(persona("TECNICO"))) }

    @Test fun registroYRecuperacionValidanAntesDeEnviarYTerminanEnLogin() {
        val vm = cuentaVm()
        vm.navegar(PantallaCuenta.PERFIL)
        assertEquals(PantallaCuenta.LOGIN, vm.estado.value.pantalla)
        vm.registrar("", "incorrecto", "corta")
        assertEquals(setOf("nombre", "correo", "clave"), vm.estado.value.campos.keys)
        assertEquals(0, usuarios.requestCount)
        vm.limpiarCampo("nombre")
        assertFalse(vm.estado.value.campos.containsKey("nombre"))
        responder(usuarios, persona("CLIENTE"), 201)
        vm.registrar("Prueba", "p@example.test", "clave suficiente"); esperar(vm)
        assertNull(vm.estado.value.cuenta)
        assertTrue(vm.estado.value.mensaje.contains("Cuenta creada"))
        responder(usuarios, codigo = 202)
        vm.recuperar("p@example.test"); esperar(vm)
        assertEquals(PantallaCuenta.RESTABLECER, vm.estado.value.pantalla)
        vm.restablecer("", "corta")
        assertTrue(vm.estado.value.campos.containsKey("token"))
        responder(usuarios, codigo = 204)
        vm.restablecer("a".repeat(43), "clave suficiente"); esperar(vm)
        assertEquals(PantallaCuenta.LOGIN, vm.estado.value.pantalla)
        assertTrue(vm.estado.value.mensaje.contains("Clave actualizada"))
    }

    @Test fun loginPerfilYCierreFallidoRetiranLosModelosDeLaCuenta() {
        val vm = cuentaVm()
        vm.login("incorrecto", "")
        assertEquals(0, usuarios.requestCount)
        responder(usuarios, tokens("CLIENTE")); vm.login("p@example.test", "clave prueba"); esperar(vm)
        vm.navegar(PantallaCuenta.USUARIOS)
        assertEquals(PantallaCuenta.INICIO, vm.estado.value.pantalla)
        vm.navegar(PantallaCuenta.CLIENTES)
        assertEquals(PantallaCuenta.INICIO, vm.estado.value.pantalla)
        vm.navegar(PantallaCuenta.PERFIL)
        responder(usuarios, persona("CLIENTE", "Nombre actualizado", 1))
        vm.editar("Nombre actualizado"); esperar(vm)
        assertEquals("Nombre actualizado", vm.estado.value.cuenta?.nombre)
        val almacen = vm.modelosOperaciones.para("persona")
        almacen.put("formulario", object : ViewModel() {})
        responder(usuarios, codigo = 503); vm.cerrar(); esperar(vm)
        assertNull(vm.estado.value.cuenta)
        assertNull(memoria.sesion)
        assertNull(almacen.get("formulario"))
        assertTrue(vm.estado.value.mensaje.contains("No se pudo confirmar"))
    }

    @Test fun administradorActualizaOtroUsuarioYReautenticaAlCambiarSusPropiosPermisos() {
        val vm = cuentaVm()
        responder(usuarios, tokens("ADMINISTRADOR")); vm.login("p@example.test", "clave prueba"); esperar(vm)
        responder(usuarios, pagina(persona("ADMINISTRADOR")))
        vm.navegar(PantallaCuenta.USUARIOS); esperar(vm)
        val propia = requireNotNull(vm.estado.value.cuenta)
        val otra = propia.copy(id = "otra")
        responder(usuarios, persona("TECNICO")); vm.permisos(otra, RolCuenta.TECNICO, true); esperar(vm)
        assertNull(vm.estado.value.usuarios)
        assertNotNull(vm.estado.value.cuenta)
        responder(usuarios, persona("PLANIFICADOR")); responder(usuarios, codigo = 204)
        vm.permisos(propia, RolCuenta.PLANIFICADOR, true); esperar(vm)
        assertNull(vm.estado.value.cuenta)
        assertNull(memoria.sesion)
        assertTrue(vm.estado.value.mensaje.contains("Inicia sesión nuevamente"))
    }

    @Test fun cambioDeRolYRevocacionLimpianLasPantallasPrivadas() {
        val vm = cuentaVm()
        responder(usuarios, tokens("ADMINISTRADOR")); vm.login("p@example.test", "clave prueba"); esperar(vm)
        responder(usuarios, pagina()); vm.navegar(PantallaCuenta.USUARIOS); esperar(vm)
        val almacen = vm.modelosOperaciones.para("persona")
        almacen.put("formulario", object : ViewModel() {})
        responder(usuarios, persona("CLIENTE")); vm.actualizarPerfil(); esperar(vm)
        assertEquals(PantallaCuenta.INICIO, vm.estado.value.pantalla)
        assertNull(vm.estado.value.usuarios)
        assertNull(almacen.get("formulario"))
        responder(usuarios, codigo = 401); responder(usuarios, codigo = 401)
        vm.actualizarPerfil(); esperar(vm)
        assertNull(vm.estado.value.cuenta)
        assertEquals(PantallaCuenta.LOGIN, vm.estado.value.pantalla)
        assertTrue(vm.estado.value.error.isNotBlank())
    }

    @Test fun cambiarServidorDeUsuariosRetiraLaIdentidadYLosFormulariosAnteriores() {
        val vm = cuentaVm()
        responder(usuarios, tokens()); vm.login("p@example.test", "clave prueba"); esperar(vm)
        val almacen = vm.modelosOperaciones.para("persona")
        almacen.put("formulario", object : ViewModel() {})
        vm.configurar("https://nuevo.example.test"); esperar(vm)
        assertEquals("https://nuevo.example.test/", vm.estado.value.servidor)
        assertNull(memoria.sesion)
        assertNull(vm.estado.value.cuenta)
        assertNull(almacen.get("formulario"))
        assertEquals(PantallaCuenta.LOGIN, vm.estado.value.pantalla)
    }

    @Test fun clientesConservanFormularioTrasConflictoYNoRepitenUnaEscrituraConfirmada() {
        val vm = clientesVm()
        respuesta(cliente); vm.editar("c"); esperar(vm)
        vm.cambiar("nombre", "Nombre corregido")
        respuesta("""{"mensaje":"Actualiza la versión","campos":{}}""", 409)
        vm.guardar(); esperar(vm)
        assertTrue(vm.estado.value.mostrarFormulario)
        assertEquals("Nombre corregido", vm.estado.value.formulario.nombre)
        assertEquals("Actualiza la versión", vm.estado.value.error)
        respuesta(cliente); respuesta(codigo = 503)
        vm.guardar(); esperar(vm)
        assertFalse(vm.estado.value.mostrarFormulario)
        assertTrue(vm.estado.value.error.contains("El cambio se guardó"))
        val escrituras = ops.requestCount
        respuesta(pagina(cliente)); vm.listar(); esperar(vm)
        assertEquals(escrituras + 1, ops.requestCount)
        assertEquals("Comercio", vm.estado.value.lista?.contenido?.single()?.nombre)
        respuesta(codigo = 204); respuesta(pagina())
        vm.eliminar(requireNotNull(vm.estado.value.lista).contenido.single()); esperar(vm)
        assertEquals(0L, vm.estado.value.lista?.total)
    }

    @Test fun clientesValidanCamposYRetiranLaListaSiSeRevocaElAcceso() {
        var invalidado = false
        val vm = clientesVm { invalidado = true }
        vm.nuevo(); vm.guardar()
        assertTrue(vm.estado.value.campos.containsKey("nombre"))
        vm.cambiar("nombre", "Nuevo"); vm.cambiar("horasLlegada", "4"); vm.cambiar("horasResolucion", "24")
        respuesta(cliente, 201); respuesta(pagina(cliente)); vm.guardar(); esperar(vm)
        assertEquals("Cliente guardado.", vm.estado.value.mensaje)
        vm.nuevo(); vm.cancelar()
        assertFalse(vm.estado.value.mostrarFormulario)
        respuesta(codigo = 403); vm.listar(); esperar(vm)
        assertTrue(invalidado)
        assertNull(vm.estado.value.lista)
        assertFalse(vm.estado.value.mostrarFormulario)
        vm.configurar("https://operaciones.example.test"); esperar(vm)
        assertEquals("https://operaciones.example.test/", vm.estado.value.servidor)
    }

    @Test fun gestionDeLocalesYEquiposMantieneRelacionesYVersiones() {
        val vm = gestionVm()
        respuesta(pagina(cliente)); respuesta(pagina(local)); vm.seccion(SeccionGestion.LOCALES); esperar(vm)
        respuesta(pagina(cliente)); vm.nuevo(); esperar(vm)
        vm.guardar(); assertTrue(vm.estado.value.campos.isNotEmpty())
        vm.cambiar("padreId", "c"); vm.cambiar("nombre", "Sucursal")
        vm.cambiar("direccion", "Prat 120"); vm.cambiar("latitud", "-36.82"); vm.cambiar("longitud", "-73.05")
        respuesta(local, 201); respuesta(pagina(cliente)); respuesta(pagina(local)); vm.guardar(); esperar(vm)
        assertNull(vm.estado.value.formulario)
        assertEquals("l", vm.estado.value.locales.single().id)
        respuesta(pagina(cliente)); respuesta(local); vm.editar("l"); esperar(vm)
        assertEquals(0L, vm.estado.value.formulario?.version)
        assertEquals("-36.82", vm.estado.value.formulario?.latitud)
        vm.volver()
        respuesta(pagina(local)); respuesta(pagina(equipo)); vm.seccion(SeccionGestion.EQUIPOS); esperar(vm)
        respuesta(pagina(local)); respuesta(equipo); vm.editar("e"); esperar(vm)
        vm.cambiar("tipo", "Refrigeración"); vm.cambiar("ubicacion", "Sala"); vm.cambiar("ultimaMantencion", "")
        vm.cambiarFormulario { it.copy(exterior = false) }
        respuesta(equipo); respuesta(pagina(local)); respuesta(pagina(equipo)); vm.guardar(); esperar(vm)
        assertNull(vm.estado.value.formulario)
        assertEquals("e", vm.estado.value.equipos.single().id)
    }

    @Test fun planificadorCreaEditaAsignaYAsociaSinRepetirGuardados() {
        val vm = gestionVm()
        referenciasOrden(); vm.nuevo(); esperar(vm)
        vm.errorFecha(); assertTrue(vm.estado.value.campos.containsKey("fechaProgramada"))
        vm.cambiar("padreId", "e"); vm.cambiar("descripcion", "Revisar equipo"); vm.cambiar("tecnicoId", "persona")
        vm.cambiarFormulario { it.copy(fechaMillis = System.currentTimeMillis() + 86_400_000) }
        respuesta(orden(), 201); respuesta(pagina(orden())); vm.guardar(); esperar(vm)
        assertNull(vm.estado.value.formulario)
        referenciasOrden(); respuesta(orden()); vm.editar("o"); esperar(vm)
        assertEquals("e", vm.estado.value.formulario?.padreId)
        vm.volver()
        respuesta(orden()); respuesta(pagina(persona("TECNICO"))); vm.prepararAsignacion("o"); esperar(vm)
        assertNotNull(vm.estado.value.asignando)
        vm.cerrarSeleccion(); assertNull(vm.estado.value.asignando)
        respuesta(orden()); respuesta(pagina(persona("TECNICO"))); vm.prepararAsignacion("o"); esperar(vm)
        respuesta(orden()); respuesta(codigo = 503); vm.asignar(null); esperar(vm)
        assertNull(vm.estado.value.asignando)
        assertTrue(vm.estado.value.error.contains("El cambio se guardó"))
        respuesta(pagina(cliente)); vm.seccion(SeccionGestion.CUENTAS); esperar(vm)
        respuesta(cliente); respuesta(pagina(persona("CLIENTE"))); vm.prepararAsociacion("c"); esperar(vm)
        respuesta(cliente); respuesta(pagina(cliente)); vm.asociar("persona"); esperar(vm)
        assertNull(vm.estado.value.asociando)
        assertTrue(vm.estado.value.mensaje.contains("Cuenta del cliente actualizada"))
    }

    @Test fun tecnicoRecorreAceptacionVisitaInformeYRespuestaAObservacion() {
        val vm = gestionVm("TECNICO")
        vm.seccion(SeccionGestion.EQUIPOS)
        assertEquals(SeccionGestion.ORDENES, vm.estado.value.seccion)
        respuesta(orden()); vm.detalle("o"); esperar(vm)
        respuesta(orden("ACEPTADA", 1)); vm.responderTecnico(requireNotNull(vm.estado.value.detalle), true); esperar(vm)
        assertEquals(EstadoOt.ACEPTADA, vm.estado.value.detalle?.estado)
        respuesta(orden("ASIGNADA", 2)); vm.responderTecnico(requireNotNull(vm.estado.value.detalle), false, System.currentTimeMillis() + 86_400_000); esperar(vm)
        assertTrue(vm.estado.value.mensaje.contains("postergada"))
        respuesta(orden("EN_VISITA", 3)); vm.iniciarVisita(requireNotNull(vm.estado.value.detalle), null); esperar(vm)
        respuesta(orden("EN_VISITA", 4)); vm.guardarInforme(requireNotNull(vm.estado.value.detalle), "Filtro", "Limpieza", "", false); esperar(vm)
        assertTrue(vm.estado.value.mensaje.contains("Borrador"))
        respuesta(orden("PENDIENTE_CONFORMIDAD", 5)); vm.guardarInforme(requireNotNull(vm.estado.value.detalle), "Filtro", "Limpieza", "", true); esperar(vm)
        assertEquals(EstadoOt.PENDIENTE_CONFORMIDAD, vm.estado.value.ordenes.single().estado)
        respuesta(orden("OBSERVADA", 6)); vm.detalle("o"); esperar(vm)
        respuesta(orden("PENDIENTE_CONFORMIDAD", 7)); vm.responderSubsanacion(requireNotNull(vm.estado.value.detalle), "Se ajustó"); esperar(vm)
        assertEquals(7L, vm.estado.value.detalle?.version)
    }

    @Test fun revisionYRechazoReflejanElResultadoDelServidor() {
        val vm = gestionVm("CLIENTE")
        respuesta(orden("PENDIENTE_CONFORMIDAD", 4)); vm.detalle("o"); esperar(vm)
        respuesta(orden("OBSERVADA", 5)); vm.revisarCliente(requireNotNull(vm.estado.value.detalle), false, "Revisar ruido"); esperar(vm)
        assertEquals(EstadoOt.OBSERVADA, vm.estado.value.detalle?.estado)
        respuesta(orden("CERRADA", 6)); vm.revisarCliente(requireNotNull(vm.estado.value.detalle), true, null); esperar(vm)
        assertEquals(EstadoOt.CERRADA, vm.estado.value.ordenes.single().estado)
        vm.volver(); assertNull(vm.estado.value.detalle)
    }

    @Test fun errorDeAccesoRetiraLaOrdenYLosFormulariosYElRechazoRecargaLaLista() {
        var invalidado = false
        val vm = gestionVm("TECNICO") { invalidado = true }
        respuesta(orden()); vm.detalle("o"); esperar(vm)
        respuesta(codigo = 204); respuesta(pagina()); vm.rechazar(requireNotNull(vm.estado.value.detalle)); esperar(vm)
        assertTrue(vm.estado.value.ordenes.isEmpty())
        assertNull(vm.estado.value.detalle)
        respuesta(codigo = 403); vm.actualizar(); esperar(vm)
        assertTrue(invalidado)
        assertNull(vm.estado.value.formulario)
        assertTrue(vm.estado.value.error.isNotBlank())
    }

    @Test fun cancelarUnaConsultaLiberaLaCargaSinPublicarUnErrorNiRepetirPeticiones() {
        val vm = gestionVm()
        ops.enqueue(MockResponse().setHeader("Content-Type", "application/json")
            .setBody(orden()).setBodyDelay(1, TimeUnit.SECONDS))
        vm.detalle("o")
        esperar { ops.requestCount == 2 }
        assertTrue(vm.estado.value.cargando)
        // Una segunda pulsación durante la carga no crea otra petición.
        vm.detalle("o")
        modelos.clear()
        esperar(vm)
        assertEquals(2, ops.requestCount)
        assertTrue(vm.estado.value.error.isEmpty())
        assertNull(vm.estado.value.detalle)
    }

    @Test fun respuestaInvalidaPermiteReintentarSinPerderElFormulario() {
        val vm = gestionVm()
        referenciasOrden(); vm.nuevo(); esperar(vm)
        vm.cambiar("padreId", "e"); vm.cambiar("descripcion", "Revisar ruido")
        respuesta("respuesta no JSON")
        vm.guardar(); esperar(vm)
        assertEquals("Revisar ruido", vm.estado.value.formulario?.descripcion)
        assertTrue(vm.estado.value.error.isNotBlank())
        respuesta(orden(), 201); respuesta(pagina(orden()))
        vm.guardar(); esperar(vm)
        assertNull(vm.estado.value.formulario)
        assertEquals("Registro guardado en el servidor.", vm.estado.value.mensaje)
    }

    @Test fun guardarLaMismaDireccionConservaLaSesionPeroUnaDireccionInvalidaNoLaCambia() {
        val vm = cuentaVm()
        responder(usuarios, tokens()); vm.login("p@example.test", "clave prueba"); esperar(vm)
        vm.configurar(usuarios.url("/").toString()); esperar(vm)
        assertNotNull(vm.estado.value.cuenta)
        assertNotNull(memoria.sesion)
        vm.configurar("sin esquema ni servidor"); esperar(vm)
        assertNotNull(vm.estado.value.cuenta)
        assertEquals(usuarios.url("/").toString(), vm.estado.value.servidor)
        assertTrue(vm.estado.value.error.isNotBlank())
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun fotografiasLimpianTemporalesYSeRetiranDelEstadoAlEliminarlas() {
        val vm = gestionVm("TECNICO")
        respuesta(orden("EN_VISITA")); vm.detalle("o"); esperar(vm)
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val archivo = java.io.File.createTempFile("foto_vm_", ".jpg", context.cacheDir)
        val bitmap = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
        archivo.outputStream().use { assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it)) }
        bitmap.recycle()
        val uri = android.net.Uri.parse("content://fotos-prueba/imagen.jpg")
        shadowOf(context.contentResolver).registerInputStream(uri, archivo.inputStream())
        respuesta(orden("EN_VISITA", 1), 201)
        vm.agregarFoto(requireNotNull(vm.estado.value.detalle), context, uri, archivo); esperar(vm)
        assertFalse(archivo.exists())
        assertEquals(1L, vm.estado.value.detalle?.version)
        assertFalse(vm.estado.value.fotosCargadas)
        assertTrue(java.io.File(context.filesDir, "evidencias").listFiles().orEmpty().isEmpty())
        respuesta("""[{"id":"f","tipoContenido":"image/jpeg"}]""")
        ops.enqueue(MockResponse().setBody(okio.Buffer().write(byteArrayOf(1, 2))))
        vm.cargarFotos(requireNotNull(vm.estado.value.detalle)); esperar(vm)
        assertTrue(vm.estado.value.fotosCargadas)
        assertArrayEquals(byteArrayOf(1, 2), vm.estado.value.evidencias.single().contenido)
        respuesta(orden("EN_VISITA", 2))
        vm.eliminarFoto(requireNotNull(vm.estado.value.detalle), "f"); esperar(vm)
        assertTrue(vm.estado.value.evidencias.isEmpty())
        assertEquals(2L, vm.estado.value.detalle?.version)
        val incorrecta = android.net.Uri.parse("content://fotos-prueba/no-imagen.txt")
        shadowOf(context.contentResolver).registerInputStream(incorrecta, "No es una imagen".byteInputStream())
        val peticiones = ops.requestCount
        vm.agregarFoto(requireNotNull(vm.estado.value.detalle), context, incorrecta); esperar(vm)
        assertEquals(peticiones, ops.requestCount)
        assertTrue(vm.estado.value.error.contains("imagen válida"))
    }
}
