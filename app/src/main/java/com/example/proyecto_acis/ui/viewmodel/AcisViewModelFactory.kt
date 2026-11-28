package com.example.proyecto_acis.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyecto_acis.data.di.AppContainer
import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.ui.viewmodel.catalogo.CatastroViewModel
import com.example.proyecto_acis.ui.viewmodel.clima.ClimaViewModel
import com.example.proyecto_acis.ui.viewmodel.ordenes.OrdenesViewModel
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel
import com.example.proyecto_acis.ui.viewmodel.operaciones.ClientesViewModel
import com.example.proyecto_acis.ui.viewmodel.operaciones.GestionViewModel

/** Único punto de creación de ViewModels y paso explícito de sus dependencias. */
class AcisViewModelFactory(
    private val container: AppContainer,
    private val cuenta: Cuenta? = null,
    private val alInvalidarAcceso: () -> Unit = {},
) : ViewModelProvider.Factory {
    /** Devuelve una factoría asociada a la cuenta para los ViewModels remotos. */
    fun conCuenta(cuenta: Cuenta, alInvalidarAcceso: () -> Unit) =
        AcisViewModelFactory(container, cuenta, alInvalidarAcceso)

    @Suppress("UNCHECKED_CAST")
    /** Construye cada ViewModel con dependencias explícitas; rechaza tipos no registrados. */
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass == CuentasViewModel::class.java ->
            CuentasViewModel(container.cuentas)
        modelClass == OrdenesViewModel::class.java ->
            OrdenesViewModel(container.repository, container.sesion, container.preferencias, container::tareaEnSegundoPlano)
        modelClass == CatastroViewModel::class.java ->
            CatastroViewModel(container.repository, container.sesion)
        modelClass == ClimaViewModel::class.java ->
            ClimaViewModel(container.clima)
        modelClass == ClientesViewModel::class.java ->
            ClientesViewModel(container.clientesRemotos(requireNotNull(cuenta) { "Se necesita una cuenta autenticada." }), alInvalidarAcceso)
        modelClass == GestionViewModel::class.java ->
            GestionViewModel(container.gestionRemota(requireNotNull(cuenta) { "Se necesita una cuenta autenticada." }), alInvalidarAcceso)
        else -> error("ViewModel no registrado: ${modelClass.name}")
    } as T
}
