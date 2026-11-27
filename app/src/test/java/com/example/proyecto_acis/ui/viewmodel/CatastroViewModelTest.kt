package com.example.proyecto_acis.ui.viewmodel

import androidx.lifecycle.ViewModelStore
import com.example.proyecto_acis.AcisApplication
import com.example.proyecto_acis.ui.viewmodel.catalogo.CatastroViewModel
import com.example.proyecto_acis.domain.model.Perfil
import com.example.proyecto_acis.domain.validation.ValidadorCatastro
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = AcisApplication::class)
class CatastroViewModelTest {
    private lateinit var app: AcisApplication
    private lateinit var vm: CatastroViewModel
    private val modelos = ViewModelStore()
    @Before fun preparar() = runBlocking {
        app = RuntimeEnvironment.getApplication() as AcisApplication
        app.container.repository.inicializar()
        vm = CatastroViewModel(app.container.repository, app.container.sesion)
        modelos.put("catastro", vm)
    }
    @After fun cerrar() { modelos.clear(); app.container.cerrarTareas() }

    @Test fun creaYEditaElCatalogoConValidacionesYUbicacionOpcional() = runBlocking {
        assertTrue(vm.prepararCliente())
        assertFalse(vm.guardarCliente())
        assertNotNull(vm.errorCliente)
        vm.cambiarNombreCliente("Comercio nuevo")
        vm.cambiarHorasLlegada("4"); vm.cambiarHorasResolucion("24")
        assertFalse(vm.erroresCliente.hayErrores)
        assertTrue(vm.guardarCliente())
        assertEquals("Cliente guardado.", vm.mensajeCliente)
        val cliente = vm.catastro.value.clientes.single { it.nombre == "Comercio nuevo" }
        assertTrue(vm.prepararCliente(cliente.id))
        assertEquals("4", vm.datosCliente.horasLlegada)
        vm.cambiarNombreCliente("Comercio editado")
        assertTrue(vm.guardarCliente())
        assertEquals("Comercio editado", vm.catastro.value.clientes.single { it.id == cliente.id }.nombre)

        assertTrue(vm.prepararLocal())
        assertFalse(vm.guardarLocal())
        assertTrue(vm.erroresLocal.hayErrores)
        vm.cambiarClienteLocal(cliente.id); vm.cambiarNombreLocal("Sucursal nueva"); vm.cambiarDireccionLocal("Prat 120")
        vm.registrarUbicacion("ubicación no disponible")
        assertNull(vm.datosLocal.latitud)
        assertTrue(vm.mensajeUbicacion.contains("Puedes continuar sin ella"))
        vm.registrarUbicacion("-36.82, -73.05")
        assertEquals(-36.82, vm.datosLocal.latitud!!, 0.0)
        assertTrue(vm.guardarLocal())
        assertEquals("Local guardado.", vm.mensajeLocal)
        val local = vm.catastro.value.locales.single { it.nombre == "Sucursal nueva" }
        assertTrue(vm.prepararLocal(local.id))
        assertEquals("Prat 120", vm.datosLocal.direccion)
        vm.informarUbicacion("Permiso denegado")
        assertEquals("Permiso denegado", vm.mensajeUbicacion)
        vm.quitarUbicacion(); assertTrue(vm.guardarLocal())
        assertNull(vm.catastro.value.locales.single { it.id == local.id }.latitud)

        assertTrue(vm.prepararEquipo())
        assertFalse(vm.guardarEquipo())
        assertTrue(vm.erroresEquipo.hayErrores)
        vm.cambiarLocalEquipo(local.id); vm.cambiarNombreEquipo("Refrigerador nuevo")
        vm.cambiarTipoEquipo("Refrigeración"); vm.cambiarUbicacionEquipo("Patio"); vm.cambiarExteriorEquipo(true)
        assertTrue(vm.guardarEquipo())
        assertTrue(vm.mensajeEquipo.contains("Equipo guardado"))
        val equipo = vm.catastro.value.equipos.single { it.nombre == "Refrigerador nuevo" }
        assertTrue(vm.prepararEquipo(equipo.id))
        assertEquals(local.id, vm.datosEquipo.localId)
        vm.cambiarExteriorEquipo(false); assertTrue(vm.guardarEquipo())
        assertFalse(vm.catastro.value.equipos.single { it.id == equipo.id }.esExterior)
    }

    @Test fun referenciasInexistentesYRolesSinPermisoNoAlteranElCatalogo() = runBlocking {
        assertFalse(vm.prepararCliente(ValidadorCatastro.CLIENTE_PENDIENTE))
        assertFalse(vm.prepararCliente("inexistente"))
        assertFalse(vm.prepararLocal("inexistente"))
        assertFalse(vm.prepararEquipo("inexistente"))
        val original = vm.catastro.value
        app.container.sesion.perfil = Perfil.CLIENTE
        assertFalse(vm.prepararCliente()); assertFalse(vm.prepararLocal()); assertFalse(vm.prepararEquipo())
        assertFalse(vm.guardarCliente()); assertFalse(vm.guardarLocal()); assertFalse(vm.guardarEquipo())
        assertEquals(original, vm.catastro.value)
    }
}
