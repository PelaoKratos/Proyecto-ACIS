package com.example.proyecto_acis.ui.viewmodel.cuenta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.validation.ValidadorCuenta
import com.example.proyecto_acis.ui.state.cuenta.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mantiene el estado de acceso, recuperación, perfil y administración de cuentas para Compose. */
class CuentasViewModel(private val repository: CuentasRepository) : ViewModel() {
    val modelosOperaciones = com.example.proyecto_acis.ui.viewmodel.operaciones.ModelosOperaciones()
    private val mutable = MutableStateFlow(EstadoCuentas(servidor = repository.servidor, cargando = false))
    val estado = mutable.asStateFlow()

    init { restaurar() }

    /** Centraliza carga y errores de las acciones de cuenta sin ocultar la cancelación de coroutines. */
    private fun ejecutar(accion: suspend () -> Unit) {
        if (mutable.value.cargando) return
        mutable.update { it.copy(cargando = true, error = "", mensaje = "", campos = emptyMap()) }
        viewModelScope.launch {
            try { accion() }
            catch (error: CancellationException) { throw error }
            catch (error: FalloCuenta) {
                if (error.estado == 401) modelosOperaciones.limpiar()
                mutable.update { anterior ->
                    if (error.estado == 401) anterior.copy(cuenta = null, usuarios = null, pantalla = PantallaCuenta.LOGIN,
                        error = error.message, campos = error.campos)
                    else anterior.copy(error = error.message, campos = error.campos)
                }
            } catch (_: Exception) {
                mutable.update { it.copy(error = "No se pudo completar la operación. Intenta nuevamente.") }
            } finally { mutable.update { it.copy(cargando = false) } }
        }
    }

    /** Valida la sesión cifrada guardada y carga el perfil autenticado al iniciar. */
    fun restaurar() {
        ejecutar { repository.restaurar()?.let { cuenta ->
            mutable.update { it.copy(cuenta = cuenta, pantalla = PantallaCuenta.INICIO) }
        } }
    }

    fun navegar(pantalla: PantallaCuenta) {
        if (mutable.value.cargando) return
        val publica = pantalla in listOf(PantallaCuenta.LOGIN, PantallaCuenta.REGISTRO, PantallaCuenta.RECUPERAR, PantallaCuenta.RESTABLECER)
        if (!publica && mutable.value.cuenta == null) return
        if (pantalla == PantallaCuenta.USUARIOS && mutable.value.cuenta?.rol != RolCuenta.ADMINISTRADOR) return
        if (pantalla == PantallaCuenta.CLIENTES && mutable.value.cuenta?.rol !in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR)) return
        mutable.update { it.copy(pantalla = pantalla, error = "", mensaje = "", campos = emptyMap()) }
        if (pantalla == PantallaCuenta.USUARIOS) usuarios(0)
    }

    private fun validar(vararg campos: Pair<String, String?>): Boolean {
        if (mutable.value.cargando) return false
        val errores = campos.mapNotNull { (campo, error) -> error?.let { campo to it } }.toMap()
        mutable.update { it.copy(campos = errores, error = "", mensaje = "") }
        return errores.isEmpty()
    }

    fun limpiarCampo(campo: String) {
        if (!mutable.value.cargando) mutable.update { it.copy(campos = it.campos - campo, error = "") }
    }

    fun configurar(servidor: String) = ejecutar {
        val anterior = repository.servidor
        repository.configurar(servidor)
        if (anterior != repository.servidor) {
            modelosOperaciones.limpiar()
            mutable.value = EstadoCuentas(servidor = repository.servidor, cargando = true,
                mensaje = "Dirección guardada. Inicia sesión nuevamente.")
        } else {
            mutable.update { it.copy(servidor = repository.servidor, mensaje = "Dirección guardada.") }
        }
    }

    /** Valida los campos e inicia sesión mediante el repositorio remoto. */
    fun login(correo: String, clave: String) {
        if (!validar("correo" to ValidadorCuenta.correo(correo), "clave" to if (clave.isBlank()) "Ingresa tu clave." else null)) return
        ejecutar {
            val cuenta = repository.login(correo, clave)
            modelosOperaciones.limpiar()
            mutable.update { it.copy(cuenta = cuenta, usuarios = null, pantalla = PantallaCuenta.INICIO) }
        }
    }

    /** Comprueba los datos del formulario y solicita crear una cuenta de cliente. */
    fun registrar(nombre: String, correo: String, clave: String) {
        if (!validar("nombre" to ValidadorCuenta.nombre(nombre), "correo" to ValidadorCuenta.correo(correo),
                "clave" to ValidadorCuenta.clave(clave))) return
        ejecutar {
            repository.registrar(nombre, correo, clave)
            mutable.update { it.copy(pantalla = PantallaCuenta.LOGIN, mensaje = "Cuenta creada. Inicia sesión con tu correo y clave.") }
        }
    }

    /** Solicita el código de recuperación y refleja el resultado en el estado de pantalla. */
    fun recuperar(correo: String) {
        if (!validar("correo" to ValidadorCuenta.correo(correo))) return
        ejecutar {
            repository.recuperar(correo)
            mutable.update { it.copy(pantalla = PantallaCuenta.RESTABLECER,
                mensaje = "Si la cuenta está registrada y activa, recibirás un código. Revisa tu correo.") }
        }
    }

    /** Valida el código y la nueva contraseña antes de enviarlos al servidor. */
    fun restablecer(codigo: String, clave: String) {
        if (!validar("token" to ValidadorCuenta.codigo(codigo), "clave" to ValidadorCuenta.clave(clave))) return
        ejecutar {
            repository.restablecer(codigo, clave)
            mutable.update { it.copy(pantalla = PantallaCuenta.LOGIN, mensaje = "Clave actualizada. Inicia sesión nuevamente.") }
        }
    }

    fun actualizarPerfil() = ejecutar {
        val cuenta = repository.perfil()
        if (cuenta.rol != mutable.value.cuenta?.rol) modelosOperaciones.limpiar()
        mutable.update { it.copy(cuenta = cuenta, usuarios = if (cuenta.rol == RolCuenta.ADMINISTRADOR) it.usuarios else null,
            pantalla = when {
                it.pantalla == PantallaCuenta.USUARIOS && cuenta.rol != RolCuenta.ADMINISTRADOR -> PantallaCuenta.INICIO
                it.pantalla == PantallaCuenta.CLIENTES && cuenta.rol !in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR) -> PantallaCuenta.INICIO
                else -> it.pantalla
            }) }
    }

    fun editar(nombre: String) {
        val cuenta = mutable.value.cuenta ?: return
        if (!validar("nombre" to ValidadorCuenta.nombre(nombre))) return
        ejecutar {
            val actualizada = repository.editar(nombre, cuenta.version)
            mutable.update { it.copy(cuenta = actualizada, mensaje = "Nombre actualizado.") }
        }
    }

    fun usuarios(pagina: Int) = ejecutar {
        val lista = repository.usuarios(pagina)
        mutable.update { it.copy(usuarios = lista) }
    }

    /** Cambia rol/estado y fuerza nuevo acceso si el cambio afecta a la cuenta actual. */
    fun permisos(cuenta: Cuenta, rol: RolCuenta, activo: Boolean) = ejecutar {
        repository.permisos(cuenta, rol, activo)
        if (cuenta.id == mutable.value.cuenta?.id) {
            repository.cerrar()
            modelosOperaciones.limpiar()
            mutable.update { EstadoCuentas(servidor = repository.servidor, cargando = true,
                mensaje = "Permisos actualizados. Inicia sesión nuevamente.") }
        } else {
            // El cambio ya se guardó; la lista se recarga por separado.
            mutable.update { it.copy(usuarios = null, mensaje = "Permisos actualizados. Pulsa actualizar para ver la lista.") }
        }
    }

    /** Limpia el acceso local y solicita al servidor revocar la sesión. */
    fun cerrar() = ejecutar {
        val remoto = repository.cerrar()
        modelosOperaciones.limpiar()
        mutable.value = EstadoCuentas(servidor = repository.servidor, cargando = true,
            mensaje = if (remoto) "Sesión cerrada." else "Acceso local cerrado. No se pudo confirmar el cierre en el servidor.")
    }

    override fun onCleared() {
        modelosOperaciones.limpiar()
        super.onCleared()
    }
}
