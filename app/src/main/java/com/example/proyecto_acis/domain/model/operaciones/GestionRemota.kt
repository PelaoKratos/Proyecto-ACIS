package com.example.proyecto_acis.domain.model.operaciones

import com.example.proyecto_acis.domain.model.*
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta

data class PaginaRemota<T>(val contenido: List<T>, val pagina: Int, val tamano: Int, val total: Long)
data class ReferenciaCuenta(val id: String, val nombre: String, val correo: String, val rol: RolCuenta, val activo: Boolean)
data class ReferenciaEvidencia(val id: String, val tipoContenido: String)
data class EvidenciaRemota(val id: String, val contenido: ByteArray)
data class LocalRemoto(val id: String, val clienteId: String, val nombre: String, val direccion: String,
    val latitud: Double?, val longitud: Double?, val version: Long)
data class EquipoRemoto(val id: String, val localId: String, val nombre: String, val tipo: String,
    val ubicacion: String, val esExterior: Boolean, val ultimaMantencion: String?, val version: Long)
data class OrdenRemota(
    val id: String, val codigo: String, val equipoId: String, val clienteId: String, val localId: String,
    val clienteNombre: String, val localNombre: String, val equipoNombre: String, val direccion: String,
    val latitud: Double?, val longitud: Double?, val descripcion: String, val fechaProgramada: String,
    val tipo: TipoOt, val prioridad: PrioridadOt, val estado: EstadoOt, val tecnicoId: String?, val tecnicoNombre: String?,
    val horasLlegada: Int?, val horasResolucion: Int?,
    val checkIn: String? = null, val ubicacionCheckIn: String? = null, val checkOut: String? = null,
    val diagnostico: String? = null, val actividad: String? = null, val materiales: String? = null,
    val observacionCliente: String? = null, val respuestaTecnico: String? = null, val fechaConformidad: String? = null, val fotoEvidencia: String? = null,
    val version: Long
)

enum class SeccionGestion(val etiqueta: String) { ORDENES("Órdenes"), LOCALES("Locales"), EQUIPOS("Equipos"), CUENTAS("Cuentas de clientes") }
data class FormularioGestion(
    val id: String? = null, val padreId: String = "", val nombre: String = "", val direccion: String = "",
    val latitud: String = "", val longitud: String = "", val tipoEquipo: String = "", val ubicacion: String = "",
    val exterior: Boolean = false, val ultimaMantencion: String? = null,
    val descripcion: String = "", val fechaMillis: Long = System.currentTimeMillis(),
    val tipo: TipoOt = TipoOt.PREVENTIVA, val prioridad: PrioridadOt = PrioridadOt.MEDIA,
    val tecnicoId: String? = null, val version: Long? = null
)
