package com.example.proyecto_acis.ui.state.operaciones

import com.example.proyecto_acis.domain.model.operaciones.*

data class EstadoGestion(
    val servidor: String, val gestor: Boolean, val seccion: SeccionGestion = SeccionGestion.ORDENES,
    val cargando: Boolean = false, val error: String = "", val mensaje: String = "", val campos: Map<String, String> = emptyMap(),
    val pagina: Int = 0, val total: Long = 0, val tamano: Int = 20,
    val ordenes: List<OrdenRemota> = emptyList(), val locales: List<LocalRemoto> = emptyList(), val equipos: List<EquipoRemoto> = emptyList(),
    val clientes: List<ClienteRemoto> = emptyList(), val localesReferencia: List<LocalRemoto> = emptyList(),
    val equiposReferencia: List<EquipoRemoto> = emptyList(), val tecnicos: List<ReferenciaCuenta> = emptyList(),
    val cuentas: List<ReferenciaCuenta> = emptyList(), val formulario: FormularioGestion? = null,
    val detalle: OrdenRemota? = null, val asociando: ClienteRemoto? = null, val asignando: OrdenRemota? = null,
    val evidencias: List<EvidenciaRemota> = emptyList(), val fotosCargadas: Boolean = false
)
