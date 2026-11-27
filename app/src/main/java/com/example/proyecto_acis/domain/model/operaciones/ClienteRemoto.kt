package com.example.proyecto_acis.domain.model.operaciones

data class ClienteRemoto(val id: String, val nombre: String, val horasLlegada: Int?, val horasResolucion: Int?, val version: Long, val usuarioId: String? = null)
data class PaginaClientes(val contenido: List<ClienteRemoto>, val pagina: Int, val tamano: Int, val total: Long)
data class DatosClienteRemoto(val nombre: String = "", val horasLlegada: String = "", val horasResolucion: String = "")
