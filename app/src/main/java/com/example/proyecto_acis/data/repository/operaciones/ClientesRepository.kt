package com.example.proyecto_acis.data.repository.operaciones

import com.example.proyecto_acis.data.local.operaciones.*
import com.example.proyecto_acis.data.remote.cuenta.ClienteCuentas
import com.example.proyecto_acis.data.remote.operaciones.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.validation.ValidadorClienteRemoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/** Coordina CRUD remoto de clientes, validación y caché local ligada a cuenta/servidor. */
class ClientesRepository(
    private val cuentas: CuentasRepository,
    private val cuenta: Cuenta,
    private val origenUsuarios: String,
    direccion: String,
    private val permitirHttp: Boolean,
    private val cache: CacheClientes,
    private val guardarDireccion: (String) -> Unit = {},
    private val fabrica: (String) -> ServicioClientes = ClienteOperaciones::crear
) {
    var servidor = direccion
        private set
    private var servicio: ServicioClientes? = null
    private fun espacio() = EspacioClientes.de(origenUsuarios, servidor, cuenta.id)
    private fun api(): ServicioClientes = servicio ?: fabrica(ClienteCuentas.direccion(servidor, permitirHttp)).also { servicio = it }
    private suspend fun <T> autorizado(accion: suspend (String) -> T): T {
        if (cuenta.rol !in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR))
            throw FalloCuenta("Tu cuenta no tiene permiso para administrar clientes.", estado = 403)
        try { return cuentas.operar(cuenta.id, origenUsuarios, accion) }
        catch (error: FalloCuenta) {
            if (error.estado == 401 || error.estado == 403) invalidar()
            throw error
        }
    }
    private suspend fun invalidar() = withContext(Dispatchers.IO) {
        try { cache.borrar(espacio()) } catch (_: Exception) { }
    }
    suspend fun configurar(direccion: String) = withContext(Dispatchers.IO) {
        val normalizada = ClienteCuentas.direccion(direccion, permitirHttp)
        guardarDireccion(normalizada)
        if (normalizada != servidor) invalidar()
        servidor = normalizada
        servicio = null
    }
    suspend fun listar(pagina: Int): PaginaClientes {
        val lista = autorizado { api().listar(it, pagina) }
        withContext(Dispatchers.IO) { try { cache.guardar(espacio(), lista) } catch (_: Exception) { } }
        return lista
    }
    suspend fun buscar(id: String): ClienteRemoto = autorizado { api().buscar(it, id) }
    private fun validar(datos: DatosClienteRemoto) {
        val errores = ValidadorClienteRemoto.validar(datos)
        if (errores.isNotEmpty()) throw FalloCuenta("Revisa los campos indicados.", errores)
    }
    suspend fun crear(datos: DatosClienteRemoto): ClienteRemoto {
        validar(datos)
        val resultado = autorizado { api().crear(it, CrearClienteSolicitud(datos.nombre.trim(), datos.horasLlegada.trim().toIntOrNull(), datos.horasResolucion.trim().toIntOrNull())) }
        invalidar()
        return resultado
    }
    suspend fun editar(cliente: ClienteRemoto, datos: DatosClienteRemoto): ClienteRemoto {
        validar(datos)
        val resultado = autorizado { api().editar(it, cliente.id, EditarClienteSolicitud(datos.nombre.trim(), datos.horasLlegada.trim().toIntOrNull(), datos.horasResolucion.trim().toIntOrNull(), cliente.version)) }
        invalidar()
        return resultado
    }
    suspend fun eliminar(cliente: ClienteRemoto) {
        autorizado {
            val respuesta = api().eliminar(it, cliente.id, cliente.version)
            if (!respuesta.isSuccessful) throw HttpException(respuesta)
        }
        invalidar()
    }
}
