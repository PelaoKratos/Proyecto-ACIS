package com.example.proyecto_acis.data.remote.cuenta

import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.domain.model.cuenta.RolCuenta
import retrofit2.http.*

class RegistroSolicitud(val nombre: String, val correo: String, val clave: String)
class LoginSolicitud(val correo: String, val clave: String)
class RenovacionSolicitud(val tokenRenovacion: String)
class RecuperacionSolicitud(val correo: String)
class RestablecerSolicitud(val token: String, val clave: String)
data class PerfilSolicitud(val nombre: String, val version: Long)
data class PermisosSolicitud(val rol: RolCuenta, val activo: Boolean, val version: Long)
class TokensRespuesta(val tokenAcceso: String, val tokenRenovacion: String, val venceEnSegundos: Long, val usuario: Cuenta)
data class PaginaCuentas(val contenido: List<Cuenta>, val pagina: Int, val tamano: Int, val total: Long)

interface ServicioCuentas {
    @POST("api/v1/auth/registro") suspend fun registrar(@Body datos: RegistroSolicitud): Cuenta
    @POST("api/v1/auth/login") suspend fun login(@Body datos: LoginSolicitud): TokensRespuesta
    @POST("api/v1/auth/renovar") suspend fun renovar(@Body datos: RenovacionSolicitud): TokensRespuesta
    @POST("api/v1/auth/logout") suspend fun cerrar(@Header("Authorization") acceso: String): retrofit2.Response<Unit>
    @GET("api/v1/mi-perfil") suspend fun perfil(@Header("Authorization") acceso: String): Cuenta
    @PUT("api/v1/mi-perfil") suspend fun editar(@Header("Authorization") acceso: String, @Body datos: PerfilSolicitud): Cuenta
    @POST("api/v1/auth/recuperacion") suspend fun recuperar(@Body datos: RecuperacionSolicitud): retrofit2.Response<Unit>
    @POST("api/v1/auth/restablecer") suspend fun restablecer(@Body datos: RestablecerSolicitud): retrofit2.Response<Unit>
    @GET("api/v1/usuarios") suspend fun usuarios(@Header("Authorization") acceso: String,
        @Query("pagina") pagina: Int, @Query("tamano") tamano: Int = 20): PaginaCuentas
    @PUT("api/v1/usuarios/{id}/permisos") suspend fun permisos(@Header("Authorization") acceso: String,
        @Path("id") id: String, @Body datos: PermisosSolicitud): Cuenta
}
