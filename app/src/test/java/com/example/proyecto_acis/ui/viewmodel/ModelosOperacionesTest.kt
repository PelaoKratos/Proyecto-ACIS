package com.example.proyecto_acis.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.proyecto_acis.ui.viewmodel.operaciones.ModelosOperaciones
import org.junit.Assert.*
import org.junit.Test

class ModelosOperacionesTest {
    private class ModeloPrueba : ViewModel() {
        var cerrado = false
        override fun onCleared() { cerrado = true }
    }
    @Test fun mismaCuentaConservaElAlmacenHastaCerrarLaSesion() {
        val modelos = ModelosOperaciones()
        val primero = modelos.para("servidor|cuenta-a|PLANIFICADOR")
        val formulario = ModeloPrueba()
        primero.put("formulario", formulario)
        assertSame(primero, modelos.para("servidor|cuenta-a|PLANIFICADOR"))
        assertFalse(formulario.cerrado)
        modelos.limpiar()
        assertTrue(formulario.cerrado)
        assertNotSame(primero, modelos.para("servidor|cuenta-a|PLANIFICADOR"))
    }
    @Test fun otraCuentaORolNoReutilizaElFormularioAnterior() {
        val modelos = ModelosOperaciones()
        val primero = modelos.para("servidor|cuenta-a|PLANIFICADOR")
        val formulario = ModeloPrueba()
        primero.put("formulario", formulario)
        val segundo = modelos.para("servidor|cuenta-b|ADMINISTRADOR")
        assertTrue(formulario.cerrado)
        assertNull(segundo.get("formulario"))
    }
}
