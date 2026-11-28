package com.example.proyecto_acis.ui.viewmodel.operaciones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyecto_acis.data.repository.operaciones.ClientesRepository
import com.example.proyecto_acis.domain.model.cuenta.FalloCuenta
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.validation.ValidadorClienteRemoto
import com.example.proyecto_acis.ui.state.operaciones.EstadoClientesRemotos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Expone listado y formulario de clientes remotos como estado observable para Compose. */
class ClientesViewModel(private val repository: ClientesRepository, private val onAccesoInvalido: () -> Unit) : ViewModel() {
    private val mutable = MutableStateFlow(EstadoClientesRemotos(repository.servidor))
    val estado = mutable.asStateFlow()
    init { if (repository.servidor.isNotBlank()) listar() }

    private fun ejecutar(accion: suspend () -> Unit) {
        if (mutable.value.cargando) return
        mutable.update { it.copy(cargando = true, error = "", mensaje = "", campos = emptyMap()) }
        viewModelScope.launch {
            try { accion() }
            catch (error: CancellationException) { throw error }
            catch (error: FalloCuenta) {
                mutable.update { it.copy(error = error.message, campos = error.campos,
                    lista = if (error.estado in listOf(401, 403)) null else it.lista,
                    mostrarFormulario = if (error.estado in listOf(401, 403)) false else it.mostrarFormulario) }
                if (error.estado in listOf(401, 403)) onAccesoInvalido()
            } catch (_: Exception) { mutable.update { it.copy(error = "No se pudo completar la operación. Intenta nuevamente.") } }
            finally { mutable.update { it.copy(cargando = false) } }
        }
    }
    fun listar(pagina: Int = 0) = ejecutar {
        val lista = repository.listar(pagina)
        mutable.update { it.copy(lista = lista) }
    }
    fun configurar(direccion: String) = ejecutar {
        repository.configurar(direccion)
        mutable.update { EstadoClientesRemotos(repository.servidor, cargando = true, mensaje = "Conexión guardada. Pulsa actualizar para consultar clientes.") }
    }
    fun nuevo() {
        if (!mutable.value.cargando) mutable.update { it.copy(editando = null, formulario = DatosClienteRemoto(), mostrarFormulario = true, campos = emptyMap(), error = "", mensaje = "") }
    }
    fun cancelar() {
        if (!mutable.value.cargando) mutable.update { it.copy(mostrarFormulario = false, editando = null, campos = emptyMap(), error = "") }
    }
    fun editar(id: String) = ejecutar {
        val cliente = repository.buscar(id)
        mutable.update { it.copy(editando = cliente, formulario = DatosClienteRemoto(cliente.nombre,
            cliente.horasLlegada?.toString().orEmpty(), cliente.horasResolucion?.toString().orEmpty()), mostrarFormulario = true) }
    }
    fun cambiar(campo: String, valor: String) {
        if (mutable.value.cargando) return
        mutable.update {
            val datos = when (campo) {
                "nombre" -> it.formulario.copy(nombre = valor)
                "horasLlegada" -> it.formulario.copy(horasLlegada = valor)
                "horasResolucion" -> it.formulario.copy(horasResolucion = valor)
                else -> it.formulario
            }
            it.copy(formulario = datos, campos = it.campos - campo, error = "")
        }
    }
    fun guardar() {
        if (mutable.value.cargando) return
        val estado = mutable.value
        val errores = ValidadorClienteRemoto.validar(estado.formulario)
        if (errores.isNotEmpty()) { mutable.update { it.copy(campos = errores) }; return }
        ejecutar {
            if (estado.editando == null) repository.crear(estado.formulario) else repository.editar(estado.editando, estado.formulario)
            recargarTrasCambio("Cliente guardado.")
        }
    }
    fun eliminar(cliente: ClienteRemoto) = ejecutar {
        repository.eliminar(cliente)
        recargarTrasCambio("Cliente eliminado.")
    }
    private suspend fun recargarTrasCambio(mensaje: String) {
        mutable.update { it.copy(mostrarFormulario = false, editando = null, lista = null, mensaje = mensaje) }
        // El cambio ya se confirmó; un fallo al recargar no vuelve a enviarlo.
        try {
            val lista = repository.listar(0)
            mutable.update { it.copy(lista = lista) }
        } catch (error: FalloCuenta) {
            if (error.estado in listOf(401, 403)) throw error
            mutable.update { it.copy(error = "El cambio se guardó. No se pudo actualizar la lista; pulsa actualizar.") }
        }
    }
}
