package com.example.proyecto_acis.data.remote.operaciones

import com.example.proyecto_acis.domain.model.*
import com.example.proyecto_acis.domain.model.operaciones.*
import retrofit2.Response
import retrofit2.http.*

data class LocalSolicitud(val clienteId: String, val nombre: String, val direccion: String, val latitud: Double?, val longitud: Double?, val version: Long?)
data class EquipoSolicitud(val localId: String, val nombre: String, val tipo: String, val ubicacion: String, val esExterior: Boolean, val ultimaMantencion: String?, val version: Long?)
data class CrearOrdenRemota(val equipoId: String, val descripcion: String, val fechaProgramada: String, val tipo: TipoOt, val prioridad: PrioridadOt, val tecnicoId: String?)
data class EditarOrdenRemota(val equipoId: String, val descripcion: String, val fechaProgramada: String, val tipo: TipoOt, val prioridad: PrioridadOt, val version: Long)
data class AsignarOrdenRemota(val tecnicoId: String?, val version: Long)
data class AsociarCuentaRemota(val usuarioId: String?, val version: Long)

data class RespuestaTecnicoRemota(val aceptar: Boolean, val fechaProgramada: String?, val version: Long)
data class VisitaRemota(val ubicacionCheckIn: String?, val latitud: Double?, val longitud: Double?, val version: Long)
data class InformeRemoto(val diagnostico: String?, val actividad: String?, val materiales: String?, val finalizar: Boolean, val version: Long)
data class RevisionClienteRemota(val aprobar: Boolean, val observacion: String?, val version: Long)
data class SubsanacionRemota(val respuesta: String, val version: Long)

/** Define los endpoints HTTP de catálogo y órdenes usados por Retrofit en el servicio remoto. */
interface ServicioGestion {
    @GET("api/v1/ordenes/{id}/evidencias") suspend fun evidencias(@Header("Authorization") token: String, @Path("id") id: String): List<ReferenciaEvidencia>
    @Streaming @GET("api/v1/ordenes/{id}/evidencias/{foto}") suspend fun foto(@Header("Authorization") token: String, @Path("id") id: String, @Path("foto") foto: String): okhttp3.ResponseBody
    @POST("api/v1/ordenes/{id}/evidencias") suspend fun agregarFoto(@Header("Authorization") token: String, @Path("id") id: String, @Query("version") version: Long, @Body foto: okhttp3.RequestBody): OrdenRemota
    @DELETE("api/v1/ordenes/{id}/evidencias/{foto}") suspend fun eliminarFoto(@Header("Authorization") token: String, @Path("id") id: String, @Path("foto") foto: String, @Query("version") version: Long): OrdenRemota
    @GET("api/v1/clientes") suspend fun clientes(@Header("Authorization") token: String, @Query("pagina") pagina: Int, @Query("tamano") tamano: Int = 100): PaginaRemota<ClienteRemoto>
    @GET("api/v1/clientes/{id}") suspend fun cliente(@Header("Authorization") token: String, @Path("id") id: String): ClienteRemoto
    @PUT("api/v1/clientes/{id}/cuenta") suspend fun asociar(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: AsociarCuentaRemota): ClienteRemoto
    @GET("api/v1/directorio") suspend fun directorio(@Header("Authorization") token: String, @Query("rol") rol: String, @Query("pagina") pagina: Int): PaginaRemota<ReferenciaCuenta>
    @GET("api/v1/locales") suspend fun locales(@Header("Authorization") token: String, @Query("pagina") pagina: Int, @Query("tamano") tamano: Int = 20): PaginaRemota<LocalRemoto>
    @GET("api/v1/locales/{id}") suspend fun local(@Header("Authorization") token: String, @Path("id") id: String): LocalRemoto
    @POST("api/v1/locales") suspend fun crearLocal(@Header("Authorization") token: String, @Body datos: LocalSolicitud): LocalRemoto
    @PUT("api/v1/locales/{id}") suspend fun editarLocal(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: LocalSolicitud): LocalRemoto
    @DELETE("api/v1/locales/{id}") suspend fun eliminarLocal(@Header("Authorization") token: String, @Path("id") id: String, @Query("version") version: Long): Response<Unit>
    @GET("api/v1/equipos") suspend fun equipos(@Header("Authorization") token: String, @Query("pagina") pagina: Int, @Query("tamano") tamano: Int = 20): PaginaRemota<EquipoRemoto>
    @GET("api/v1/equipos/{id}") suspend fun equipo(@Header("Authorization") token: String, @Path("id") id: String): EquipoRemoto
    @POST("api/v1/equipos") suspend fun crearEquipo(@Header("Authorization") token: String, @Body datos: EquipoSolicitud): EquipoRemoto
    @PUT("api/v1/equipos/{id}") suspend fun editarEquipo(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: EquipoSolicitud): EquipoRemoto
    @DELETE("api/v1/equipos/{id}") suspend fun eliminarEquipo(@Header("Authorization") token: String, @Path("id") id: String, @Query("version") version: Long): Response<Unit>
    @GET("api/v1/ordenes") suspend fun ordenes(@Header("Authorization") token: String, @Query("pagina") pagina: Int): PaginaRemota<OrdenRemota>
    @GET("api/v1/ordenes/{id}") suspend fun orden(@Header("Authorization") token: String, @Path("id") id: String): OrdenRemota
    @POST("api/v1/ordenes") suspend fun crearOrden(@Header("Authorization") token: String, @Body datos: CrearOrdenRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}") suspend fun editarOrden(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: EditarOrdenRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}/asignacion") suspend fun asignar(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: AsignarOrdenRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}/rechazo") suspend fun rechazar(@Header("Authorization") token: String, @Path("id") id: String, @Query("version") version: Long): Response<Unit>
    @PUT("api/v1/ordenes/{id}/respuesta") suspend fun responderTecnico(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: RespuestaTecnicoRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}/visita") suspend fun iniciarVisita(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: VisitaRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}/informe") suspend fun guardarInforme(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: InformeRemoto): OrdenRemota
    @PUT("api/v1/ordenes/{id}/revision") suspend fun revisarCliente(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: RevisionClienteRemota): OrdenRemota
    @PUT("api/v1/ordenes/{id}/subsanacion") suspend fun responderSubsanacion(@Header("Authorization") token: String, @Path("id") id: String, @Body datos: SubsanacionRemota): OrdenRemota
    @DELETE("api/v1/ordenes/{id}") suspend fun eliminarOrden(@Header("Authorization") token: String, @Path("id") id: String, @Query("version") version: Long): Response<Unit>
}
