package com.example.proyecto_acis.data.remote.operaciones

import com.example.proyecto_acis.domain.model.operaciones.*
import retrofit2.Response
import retrofit2.http.*

data class CrearClienteSolicitud(val nombre: String, val horasLlegada: Int?, val horasResolucion: Int?)
data class EditarClienteSolicitud(val nombre: String, val horasLlegada: Int?, val horasResolucion: Int?, val version: Long)

interface ServicioClientes {
    @GET("api/v1/clientes") suspend fun listar(@Header("Authorization") acceso: String, @Query("pagina") pagina: Int,
        @Query("tamano") tamano: Int = 20): PaginaClientes
    @GET("api/v1/clientes/{id}") suspend fun buscar(@Header("Authorization") acceso: String, @Path("id") id: String): ClienteRemoto
    @POST("api/v1/clientes") suspend fun crear(@Header("Authorization") acceso: String, @Body datos: CrearClienteSolicitud): ClienteRemoto
    @PUT("api/v1/clientes/{id}") suspend fun editar(@Header("Authorization") acceso: String, @Path("id") id: String,
        @Body datos: EditarClienteSolicitud): ClienteRemoto
    @DELETE("api/v1/clientes/{id}") suspend fun eliminar(@Header("Authorization") acceso: String, @Path("id") id: String,
        @Query("version") version: Long): Response<Unit>
}
