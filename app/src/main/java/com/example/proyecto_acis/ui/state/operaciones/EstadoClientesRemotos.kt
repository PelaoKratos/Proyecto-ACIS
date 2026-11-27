package com.example.proyecto_acis.ui.state.operaciones

import com.example.proyecto_acis.domain.model.operaciones.*

data class EstadoClientesRemotos(
    val servidor: String,
    val lista: PaginaClientes? = null,
    val editando: ClienteRemoto? = null,
    val formulario: DatosClienteRemoto = DatosClienteRemoto(),
    val mostrarFormulario: Boolean = false,
    val cargando: Boolean = false,
    val error: String = "",
    val mensaje: String = "",
    val campos: Map<String, String> = emptyMap()
)
