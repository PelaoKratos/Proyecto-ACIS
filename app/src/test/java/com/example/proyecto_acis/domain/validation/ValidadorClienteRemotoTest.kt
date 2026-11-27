package com.example.proyecto_acis.domain.validation

import com.example.proyecto_acis.domain.model.operaciones.DatosClienteRemoto
import com.example.proyecto_acis.data.local.operaciones.EspacioClientes
import org.junit.Assert.*
import org.junit.Test

class ValidadorClienteRemotoTest {
    @Test fun plazosSonOpcionalesPeroDebenEstarCompletos() {
        assertTrue(ValidadorClienteRemoto.validar(DatosClienteRemoto("Cliente")).isEmpty())
        assertTrue(ValidadorClienteRemoto.validar(DatosClienteRemoto("Cliente","4","24")).isEmpty())
        assertTrue(ValidadorClienteRemoto.validar(DatosClienteRemoto("Cliente","4","")).containsKey("horasResolucion"))
    }
    @Test fun numerosFueraDeRangoNoRompenElFormulario() {
        listOf("0","721","999999999999999999999","abc","-1").forEach {
            assertTrue(ValidadorClienteRemoto.validar(DatosClienteRemoto("Cliente",it,"24")).containsKey("horasLlegada"))
        }
        assertTrue(ValidadorClienteRemoto.validar(DatosClienteRemoto("Cliente","24","4")).containsKey("horasResolucion"))
    }
    @Test fun cacheSeSeparaPorCuentaYPorAmbosServidores() {
        val base=EspacioClientes.de("usuarios-a","operaciones-a","cuenta-a")
        assertEquals(64,base.length)
        assertNotEquals(base,EspacioClientes.de("usuarios-a","operaciones-a","cuenta-b"))
        assertNotEquals(base,EspacioClientes.de("usuarios-b","operaciones-a","cuenta-a"))
        assertNotEquals(base,EspacioClientes.de("usuarios-a","operaciones-b","cuenta-a"))
    }
}
