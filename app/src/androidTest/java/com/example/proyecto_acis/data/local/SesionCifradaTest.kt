package com.example.proyecto_acis.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyecto_acis.data.local.cuenta.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SesionCifradaTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val almacen = SesionCifrada(context)
    @Before fun preparar() { almacen.borrar() }
    @After fun limpiar() { almacen.borrar() }

    @Test fun tokensSeCifranYSeRecuperanSinGuardarLaClaveDeUsuario() {
        almacen.guardar(SesionGuardada("https://acis.example.test/", "acceso-reservado", "renovacion-reservada"))
        val texto = context.getSharedPreferences("cuenta_cifrada", Context.MODE_PRIVATE).getString("sesion", "").orEmpty()
        assertFalse(texto.contains("acceso-reservado")); assertFalse(texto.contains("renovacion-reservada"))
        assertEquals("acceso-reservado", SesionCifrada(context).leer()?.acceso)
        almacen.borrar(); assertNull(almacen.leer())
    }

    @Test fun contenidoAlteradoSeDescartaSinDarAcceso() {
        almacen.guardar(SesionGuardada("https://acis.example.test/", "acceso", "renovacion"))
        context.getSharedPreferences("cuenta_cifrada", Context.MODE_PRIVATE).edit().putString("sesion", "datos-alterados").commit()
        assertNull(almacen.leer())
        assertNull(context.getSharedPreferences("cuenta_cifrada", Context.MODE_PRIVATE).getString("sesion", null))
    }
}
