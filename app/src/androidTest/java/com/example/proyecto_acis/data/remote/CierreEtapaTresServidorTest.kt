package com.example.proyecto_acis.data.remote

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.local.operaciones.CacheClientesRoom
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.model.cuenta.FalloCuenta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CierreEtapaTresServidorTest {
    private class Memoria : AlmacenSesion {
        var s: SesionGuardada? = null
        override fun leer() = s
        override fun guardar(sesion: SesionGuardada) { s = sesion }
        override fun borrar() { s = null }
    }
    @Test fun catalogoCuentaClienteYOrdenCompartidaConTecnico() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val usuarios = args.getString("acisServidor"); val ops = args.getString("acisOperaciones")
        val correo = args.getString("acisCorreo"); val clave = args.getString("acisClave")
        val tecnicoId = args.getString("acisTecnicoId"); val tecnicoCorreo = args.getString("acisTecnicoCorreo"); val tecnicoClave = args.getString("acisTecnicoClave")
        val prueba = args.getString("acisPrueba")
        assumeTrue("Necesita los servicios y cuentas de comprobación.", listOf(usuarios, ops, correo, clave, tecnicoId, tecnicoCorreo, tecnicoClave, prueba).all { it != null })
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (Build.VERSION.SDK_INT >= 37) InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, "android.permission.ACCESS_LOCAL_NETWORK")
        val cuentas = CuentasRepository(Memoria(), true, usuarios!!)
        val plan = cuentas.login(correo!!, clave!!)
        val gestion = GestionRepository(cuentas, plan, cuentas.servidor, ops!!, true)
        val clientes = ClientesRepository(cuentas, plan, cuentas.servidor, ops, true, CacheClientesRoom(context))
        val clienteCuentas = CuentasRepository(Memoria(), true, usuarios)
        val tecnicoCuentas = CuentasRepository(Memoria(), true, usuarios)
        var cliente: ClienteRemoto? = null; var local: LocalRemoto? = null; var equipo: EquipoRemoto? = null; var orden: OrdenRemota? = null
        try {
            val correoCliente = "android-etapa3-${UUID.fromString(prueba)}@example.test"
            val claveCliente = UUID.randomUUID().toString()
            val nuevaCuenta = clienteCuentas.registrar("Cliente Android etapa 3", correoCliente, claveCliente)
            cliente = clientes.crear(DatosClienteRemoto("Android etapa 3 $prueba", "4", "24"))
            cliente = gestion.asociar(cliente, nuevaCuenta.id)
            local = gestion.guardarLocal(FormularioGestion(padreId = cliente.id, nombre = "Local Android", direccion = "Av. Prat 120", latitud = "-36.82", longitud = "-73.05"))
            equipo = gestion.guardarEquipo(FormularioGestion(padreId = local.id, nombre = "Equipo Android", tipoEquipo = "Refrigeración", exterior = true))
            orden = gestion.guardarOrden(FormularioGestion(padreId = equipo.id, descripcion = "Revisar enfriamiento desde Android", tecnicoId = tecnicoId))
            assertEquals("ASIGNADA", orden.estado.name)
            assertEquals(-36.82, orden.latitud!!, 0.0)
            val cuentaCliente = clienteCuentas.login(correoCliente, claveCliente)
            val serviciosCliente = GestionRepository(clienteCuentas, cuentaCliente, usuarios, ops, true)
            assertTrue(serviciosCliente.ordenes(0).contenido.any { it.id == orden.id })
            assertEquals(orden.id, serviciosCliente.orden(orden.id).id)
            val cuentaTecnico = tecnicoCuentas.login(tecnicoCorreo!!, tecnicoClave!!)
            val trabajoTecnico = GestionRepository(tecnicoCuentas, cuentaTecnico, usuarios, ops, true)
            assertEquals(orden.id, trabajoTecnico.orden(orden.id).id)
            orden = gestion.guardarOrden(FormularioGestion(id = orden.id, padreId = equipo.id, descripcion = "Trabajo actualizado", version = orden.version))
            assertEquals("Trabajo actualizado", serviciosCliente.orden(orden.id).descripcion)
            orden = gestion.asignar(orden, null)
            try { trabajoTecnico.orden(orden.id); fail("El técnico ya no tiene la asignación") } catch (error: FalloCuenta) { assertEquals(404, error.estado) }
            assertEquals("CREADA", serviciosCliente.orden(orden.id).estado.name)
            gestion.eliminar(SeccionGestion.ORDENES, orden.id, orden.version); orden = null
            gestion.eliminar(SeccionGestion.EQUIPOS, equipo.id, equipo.version); equipo = null
            gestion.eliminar(SeccionGestion.LOCALES, local.id, local.version); local = null
            clientes.eliminar(cliente); cliente = null
        } finally {
            orden?.let { gestion.eliminar(SeccionGestion.ORDENES, it.id, gestion.orden(it.id).version) }
            equipo?.let { gestion.eliminar(SeccionGestion.EQUIPOS, it.id, gestion.equipo(it.id).version) }
            local?.let { gestion.eliminar(SeccionGestion.LOCALES, it.id, gestion.local(it.id).version) }
            cliente?.let { clientes.eliminar(gestion.cliente(it.id)) }
            clienteCuentas.cerrar(); tecnicoCuentas.cerrar(); cuentas.cerrar()
        }
    }
}
