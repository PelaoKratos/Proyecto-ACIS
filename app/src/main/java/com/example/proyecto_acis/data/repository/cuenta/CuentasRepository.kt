package com.example.proyecto_acis.data.repository.cuenta

import com.example.proyecto_acis.data.local.cuenta.AlmacenSesion
import com.example.proyecto_acis.data.local.cuenta.SesionGuardada
import com.example.proyecto_acis.data.remote.cuenta.*
import com.example.proyecto_acis.domain.model.cuenta.*
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Coordina autenticación remota, sesión local cifrada, perfil y administración de cuentas. */
class CuentasRepository(
    private val almacen: AlmacenSesion,
    private val permitirHttp: Boolean,
    direccionInicial: String,
    private val guardarDireccion: (String) -> Unit = {},
    private val fabrica: (String) -> ServicioCuentas = ClienteCuentas::crear
) {
    var servidor: String = direccionInicial
        private set
    private var sesion: SesionGuardada? = null
    private var cuentaId: String? = null
    private var servicio: ServicioCuentas? = null
    private val bloqueo = Mutex()

    private fun api(): ServicioCuentas = servicio ?: fabrica(ClienteCuentas.direccion(servidor, permitirHttp)).also { servicio = it }

    private suspend fun <T> ejecutar(accion: suspend () -> T): T = withContext(Dispatchers.IO) {
        bloqueo.withLock {
            try { accion() }
            catch (error: CancellationException) { throw error }
            catch (error: HttpException) { throw convertir(error) }
            catch (_: IOException) { throw FalloCuenta("No se pudo conectar. Revisa la dirección del servidor y tu conexión.") }
        }
    }

    suspend fun configurar(direccion: String) = ejecutar {
        val normalizada = ClienteCuentas.direccion(direccion, permitirHttp)
        guardarDireccion(normalizada)
        if (servidor != normalizada) { almacen.borrar(); sesion = null; cuentaId = null }
        servidor = normalizada
        servicio = null
    }

    /** Recupera la sesión cifrada al abrir la app y valida su estado con el servidor. */
    suspend fun restaurar(): Cuenta? = ejecutar {
        val anterior = almacen.leer() ?: return@ejecutar null
        if (ClienteCuentas.direccion(anterior.servidor, permitirHttp) != ClienteCuentas.direccion(servidor, permitirHttp)) {
            almacen.borrar()
            return@ejecutar null
        }
        sesion = anterior
        autenticado { api().perfil(it) }.also { cuentaId = it.id }
    }

    /** Inicia sesión, conserva de forma cifrada los tokens y devuelve el perfil autenticado. */
    suspend fun login(correo: String, clave: String): Cuenta = ejecutar {
        val tokens = api().login(LoginSolicitud(correo.trim(), clave))
        guardar(tokens)
        tokens.usuario
    }

    /** Registra una cuenta nueva en el servicio de usuarios. */
    suspend fun registrar(nombre: String, correo: String, clave: String): Cuenta = ejecutar {
        api().registrar(RegistroSolicitud(nombre.trim(), correo.trim(), clave))
    }

    /** Solicita al servicio el envío de un código temporal al correo registrado. */
    suspend fun recuperar(correo: String) = ejecutar {
        comprobar(api().recuperar(RecuperacionSolicitud(correo.trim())))
    }

    /** Envía el código y la nueva contraseña para completar la recuperación. */
    suspend fun restablecer(codigo: String, clave: String) = ejecutar {
        comprobar(api().restablecer(RestablecerSolicitud(codigo.trim(), clave)))
    }

    suspend fun perfil(): Cuenta = ejecutar { autenticado { api().perfil(it) } }
    suspend fun editar(nombre: String, version: Long): Cuenta = ejecutar {
        autenticado { api().editar(it, PerfilSolicitud(nombre.trim(), version)) }
    }
    suspend fun usuarios(pagina: Int): PaginaCuentas = ejecutar { autenticado { api().usuarios(it, pagina) } }
    /** Solicita al servidor cambiar el rol o estado de la cuenta con control de versión. */
    suspend fun permisos(cuenta: Cuenta, rol: RolCuenta, activo: Boolean): Cuenta = ejecutar {
        autenticado { api().permisos(it, cuenta.id, PermisosSolicitud(rol, activo, cuenta.version)) }
    }

    internal suspend fun <T> operar(id: String, origen: String, accion: suspend (String) -> T): T = ejecutar {
        if (cuentaId != id || servidor != origen) throw FalloCuenta("La cuenta cambió. Inicia sesión nuevamente.", estado = 401)
        autenticado(accion)
    }

    /** Revoca la sesión remota cuando hay conexión y siempre limpia el acceso local. */
    suspend fun cerrar(): Boolean = ejecutar {
        var confirmado = false
        try {
            if (sesion != null) {
                autenticado { comprobar(api().cerrar(it)) }
                confirmado = true
            }
        } catch (error: CancellationException) { throw error }
        catch (_: IOException) { /* Se cierra el acceso local aunque no haya conexión. */ }
        catch (_: HttpException) { }
        catch (_: FalloCuenta) { }
        finally {
            sesion = null
            cuentaId = null
            almacen.borrar()
        }
        confirmado
    }

    /** Obtiene un token válido, renueva la sesión si corresponde y ejecuta la llamada protegida. */
    private suspend fun <T> autenticado(accion: suspend (String) -> T): T {
        val actual = sesion ?: throw FalloCuenta("Inicia sesión para continuar.", estado = 401)
        try { return accion("Bearer ${actual.acceso}") }
        catch (error: HttpException) {
            if (error.code() != 401) throw error
        }
        val tokens = try { api().renovar(RenovacionSolicitud(actual.renovacion)) }
        catch (error: HttpException) {
            if (error.code() == 401) { sesion = null; almacen.borrar() }
            throw error
        }
        guardar(tokens)
        try { return accion("Bearer ${tokens.tokenAcceso}") }
        catch (error: HttpException) {
            if (error.code() == 401) { sesion = null; almacen.borrar() }
            throw error
        }
    }

    private suspend fun guardar(tokens: TokensRespuesta) {
        val nueva = SesionGuardada(ClienteCuentas.direccion(servidor, permitirHttp), tokens.tokenAcceso, tokens.tokenRenovacion)
        try { almacen.guardar(nueva) }
        catch (error: Exception) {
            sesion = null
            try { api().cerrar("Bearer ${tokens.tokenAcceso}") } catch (_: Exception) { }
            almacen.borrar()
            throw FalloCuenta("No se pudo guardar la sesión en este dispositivo. Inicia sesión nuevamente.", estado = 401)
        }
        sesion = nueva
        cuentaId = tokens.usuario.id
    }

    private fun comprobar(respuesta: Response<Unit>) {
        if (!respuesta.isSuccessful) throw HttpException(respuesta)
    }

    private class ErrorRemoto(val mensaje: String?, val campos: Map<String, String>?)
    private fun convertir(error: HttpException): FalloCuenta {
        if (error.code() >= 500) return FalloCuenta("El servidor no está disponible. Intenta nuevamente.", estado = error.code())
        val datos = try { Gson().fromJson(error.response()?.errorBody()?.string(), ErrorRemoto::class.java) } catch (_: Exception) { null }
        val mensaje = when (error.code()) {
            401 -> "La sesión o las credenciales no son válidas. Inicia sesión nuevamente."
            403 -> "Tu cuenta no tiene permiso para esta acción."
            409 -> datos?.mensaje ?: "Los datos cambiaron. Actualiza e intenta nuevamente."
            else -> datos?.mensaje ?: "No se pudo completar la solicitud."
        }
        return FalloCuenta(mensaje, datos?.campos.orEmpty(), error.code())
    }
}
