package com.example.proyecto_acis.ui.state.cuenta

import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.data.remote.cuenta.PaginaCuentas

enum class PantallaCuenta { LOGIN, REGISTRO, RECUPERAR, RESTABLECER, INICIO, PERFIL, USUARIOS, CLIENTES, OPERACIONES }

data class EstadoCuentas(
    val pantalla: PantallaCuenta = PantallaCuenta.LOGIN,
    val cuenta: Cuenta? = null,
    val servidor: String = "",
    val cargando: Boolean = true,
    val mensaje: String = "",
    val error: String = "",
    val campos: Map<String, String> = emptyMap(),
    val usuarios: PaginaCuentas? = null
)
