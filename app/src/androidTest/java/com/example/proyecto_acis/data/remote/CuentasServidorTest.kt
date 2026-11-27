package com.example.proyecto_acis.data.remote

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.Context
import com.example.proyecto_acis.data.local.cuenta.SesionCifrada
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CuentasServidorTest {
    @Test fun registroSesionPerfilYPersistenciaContraSpringBoot() = runBlocking {
        val argumentos = InstrumentationRegistry.getArguments()
        val servidor = argumentos.getString("acisServidor")
        val identificador = argumentos.getString("acisPrueba")
        assumeTrue("Esta prueba necesita Spring Boot y PostgreSQL encendidos.", servidor != null && identificador != null)
        val uuid = UUID.fromString(identificador)
        val correo = "prueba-android-$uuid@example.test"
        val clave = UUID.randomUUID().toString()
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (android.os.Build.VERSION.SDK_INT >= 37) InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(context.packageName, "android.permission.ACCESS_LOCAL_NETWORK")
        val almacen = SesionCifrada(context)
        almacen.borrar()
        val repo = CuentasRepository(almacen, true, servidor!!)
        try {
            val creada = repo.registrar("Android de comprobacion", correo, clave)
            assertEquals(RolCuenta.CLIENTE, creada.rol)
            assertEquals(creada.id, repo.login(correo, clave).id)
            val nuevaInstancia = CuentasRepository(SesionCifrada(context), true, servidor)
            val restaurada = nuevaInstancia.restaurar()!!
            assertEquals(creada.id, restaurada.id)
            val actualizada = nuevaInstancia.editar("Android actualizado", restaurada.version)
            assertEquals("Android actualizado", actualizada.nombre)
            assertEquals(restaurada.version + 1, actualizada.version)
            assertEquals("Android actualizado", nuevaInstancia.perfil().nombre)
            assertTrue(nuevaInstancia.cerrar())
            assertNull(almacen.leer())
        } finally { almacen.borrar() }
    }
}
