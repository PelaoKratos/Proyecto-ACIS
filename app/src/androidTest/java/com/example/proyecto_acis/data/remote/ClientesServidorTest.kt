package com.example.proyecto_acis.data.remote

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.proyecto_acis.data.local.cuenta.SesionCifrada
import com.example.proyecto_acis.data.local.operaciones.CacheClientesRoom
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.ClientesRepository
import com.example.proyecto_acis.domain.model.operaciones.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ClientesServidorTest {
    @Test fun crudConDosMicroserviciosYPostgres()=runBlocking {
        val args=InstrumentationRegistry.getArguments()
        val usuarios=args.getString("acisServidor")
        val operaciones=args.getString("acisOperaciones")
        val correo=args.getString("acisCorreo")
        val clave=args.getString("acisClave")
        assumeTrue("Necesita los dos servicios y una cuenta de prueba autorizada.", usuarios!=null&&operaciones!=null&&correo!=null&&clave!=null)
        val contexto=ApplicationProvider.getApplicationContext<Context>()
        if(Build.VERSION.SDK_INT>=37) InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(contexto.packageName,"android.permission.ACCESS_LOCAL_NETWORK")
        val almacen=SesionCifrada(contexto)
        almacen.borrar()
        val cuentas=CuentasRepository(almacen,true,usuarios!!)
        val cuenta=cuentas.login(correo!!,clave!!)
        val repo=ClientesRepository(cuentas,cuenta,cuentas.servidor,operaciones!!,true,CacheClientesRoom(contexto))
        var creado:ClienteRemoto?=null
        try {
            creado=repo.crear(DatosClienteRemoto("Android clientes ${UUID.randomUUID()}","4","24"))
            assertTrue(repo.listar(0).contenido.any{it.id==creado.id})
            assertEquals(creado,repo.buscar(creado.id))
            val editado=repo.editar(creado,DatosClienteRemoto(creado.nombre+" editado","6","48"))
            creado=editado
            assertEquals(1,editado.version)
            assertEquals(48,repo.buscar(editado.id).horasResolucion)
            repo.eliminar(editado);creado=null
            assertFalse(repo.listar(0).contenido.any{it.id==editado.id})
        } finally {
            creado?.let{repo.eliminar(it)}
            cuentas.cerrar()
        }
    }
}
