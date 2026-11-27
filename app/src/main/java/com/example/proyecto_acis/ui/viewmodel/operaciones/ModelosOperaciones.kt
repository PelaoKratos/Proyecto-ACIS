package com.example.proyecto_acis.ui.viewmodel.operaciones

import androidx.lifecycle.ViewModelStore

class ModelosOperaciones {
    private var clave: String? = null
    private var almacen = ViewModelStore()

    fun para(cuenta: String): ViewModelStore {
        if (clave != cuenta) { limpiar(); clave = cuenta }
        return almacen
    }

    fun limpiar() {
        almacen.clear()
        almacen = ViewModelStore()
        clave = null
    }
}
