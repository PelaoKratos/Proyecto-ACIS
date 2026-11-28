package com.example.proyecto_acis.ui.viewmodel.operaciones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyecto_acis.data.repository.operaciones.GestionRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.validation.*
import com.example.proyecto_acis.ui.state.operaciones.EstadoGestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive

/** Coordina el catálogo y el ciclo de órdenes remotas, exponiendo su estado observable a Compose. */
class GestionViewModel(private val repository: GestionRepository, private val accesoInvalido: () -> Unit) : ViewModel() {
    private val mutable = MutableStateFlow(EstadoGestion(repository.servidor, repository.gestor))
    val rol get() = repository.rol
    val estado = mutable.asStateFlow()

    init { if (repository.servidor.isNotBlank()) actualizar() }

    /** Ejecuta una acción remota, publica carga/errores y deriva sesiones vencidas al flujo de acceso. */
    private fun ejecutar(accion: suspend () -> Unit) {
        if (mutable.value.cargando) return
        mutable.update { it.copy(cargando = true, error = "", mensaje = "", campos = emptyMap()) }
        viewModelScope.launch {
            try { accion() }
            catch (error: CancellationException) { throw error }
            catch (error: FalloCuenta) {
                if (error.estado in listOf(401, 403)) {
                    mutable.update { EstadoGestion(repository.servidor, repository.gestor, cargando = true, error = error.message) }
                    accesoInvalido()
                } else mutable.update { it.copy(error = error.message, campos = error.campos) }
            } catch (error: com.example.proyecto_acis.data.local.ImagenNoValida) {
                mutable.update { it.copy(error = error.message.orEmpty()) }
            } catch (_: Exception) { mutable.update { it.copy(error = "No se pudo completar la operación. Intenta nuevamente.") } }
            finally { mutable.update { it.copy(cargando = false) } }
        }
    }

    /** Obtiene la página de la sección activa y actualiza las referencias necesarias del formulario. */
    private suspend fun cargar(pagina: Int = 0) {
        when (mutable.value.seccion) {
            SeccionGestion.ORDENES -> { val p = repository.ordenes(pagina); mutable.update { it.copy(ordenes = p.contenido, pagina = p.pagina, total = p.total, tamano = p.tamano) } }
            SeccionGestion.LOCALES -> {
                val referencias = repository.clientes(); val p = repository.locales(pagina)
                mutable.update { it.copy(clientes = referencias, locales = p.contenido, pagina = p.pagina, total = p.total, tamano = p.tamano) }
            }
            SeccionGestion.EQUIPOS -> {
                val referencias = repository.todosLocales(); val p = repository.equipos(pagina)
                mutable.update { it.copy(localesReferencia = referencias, equipos = p.contenido, pagina = p.pagina, total = p.total, tamano = p.tamano) }
            }
            SeccionGestion.CUENTAS -> { val clientes = repository.clientes(); mutable.update { it.copy(clientes = clientes, pagina = 0, total = clientes.size.toLong(), tamano = clientes.size.coerceAtLeast(1)) } }
        }
    }

    /** Recarga la sección seleccionada, conservando la página actual por defecto. */
    fun actualizar(pagina: Int = estado.value.pagina) = ejecutar { cargar(pagina) }

    /** Cambia de sección solo si el rol y el estado de carga permiten acceder a ella. */
    fun seccion(seccion: SeccionGestion) {
        if (mutable.value.cargando || (!repository.gestor && seccion != SeccionGestion.ORDENES)) return
        mutable.update { EstadoGestion(repository.servidor, repository.gestor, seccion) }
        actualizar(0)
    }

    fun configurar(direccion: String) = ejecutar {
        repository.configurar(direccion)
        mutable.update { EstadoGestion(repository.servidor, repository.gestor, cargando = true, mensaje = "Conexión guardada. Pulsa actualizar.") }
    }

    private suspend fun referencias() {
        when (mutable.value.seccion) {
            SeccionGestion.LOCALES -> { val c = repository.clientes(); mutable.update { it.copy(clientes = c) } }
            SeccionGestion.EQUIPOS -> { val l = repository.todosLocales(); mutable.update { it.copy(localesReferencia = l) } }
            SeccionGestion.ORDENES -> {
                val c = repository.clientes(); val l = repository.todosLocales(); val e = repository.todosEquipos(); val t = repository.directorio(RolCuenta.TECNICO)
                mutable.update { it.copy(clientes = c, localesReferencia = l, equiposReferencia = e, tecnicos = t) }
            }
            else -> Unit
        }
    }

    fun nuevo() = ejecutar { referencias(); mutable.update { it.copy(formulario = FormularioGestion(), detalle = null) } }

    fun editar(id: String) = ejecutar {
        referencias()
        val f = when (mutable.value.seccion) {
            SeccionGestion.LOCALES -> repository.local(id).let { FormularioGestion(it.id, it.clienteId, it.nombre, it.direccion, it.latitud?.toString().orEmpty(), it.longitud?.toString().orEmpty(), version = it.version) }
            SeccionGestion.EQUIPOS -> repository.equipo(id).let { FormularioGestion(id = it.id, padreId = it.localId, nombre = it.nombre, tipoEquipo = it.tipo, ubicacion = it.ubicacion, exterior = it.esExterior, ultimaMantencion = it.ultimaMantencion, version = it.version) }
            SeccionGestion.ORDENES -> repository.orden(id).let { FormularioGestion(id = it.id, padreId = it.equipoId, descripcion = it.descripcion, fechaMillis = FechaRemota.millis(it.fechaProgramada), tipo = it.tipo, prioridad = it.prioridad, tecnicoId = it.tecnicoId, version = it.version) }
            else -> return@ejecutar
        }
        mutable.update { it.copy(formulario = f, detalle = null) }
    }

    fun volver() { if (!mutable.value.cargando) mutable.update { it.copy(formulario = null, detalle = null, evidencias = emptyList(), fotosCargadas = false, error = "", campos = emptyMap()) } }

    fun cambiar(campo: String, valor: String) {
        if (mutable.value.cargando) return
        mutable.update { e ->
            val f = e.formulario ?: return@update e
            val nuevo = when (campo) {
                "padreId" -> f.copy(padreId = valor); "nombre" -> f.copy(nombre = valor); "direccion" -> f.copy(direccion = valor)
                "latitud" -> f.copy(latitud = valor); "longitud" -> f.copy(longitud = valor); "tipo" -> f.copy(tipoEquipo = valor)
                "ubicacion" -> f.copy(ubicacion = valor); "descripcion" -> f.copy(descripcion = valor)
                "tecnicoId" -> f.copy(tecnicoId = valor.ifBlank { null }); "ultimaMantencion" -> f.copy(ultimaMantencion = valor.ifBlank { null })
                else -> f
            }
            e.copy(formulario = nuevo, error = "", campos = e.campos - campo)
        }
    }

    fun cambiarFormulario(transformar: (FormularioGestion) -> FormularioGestion) {
        if (!mutable.value.cargando) mutable.update { it.copy(formulario = it.formulario?.let(transformar), campos = emptyMap()) }
    }

    fun errorFecha() { mutable.update { it.copy(campos = it.campos + ("fechaProgramada" to "La hora no existe para esa fecha en Chile. Elige otra.")) } }

    private suspend fun guardado(mensaje: String) {
        mutable.update { it.copy(formulario = null, detalle = null, asignando = null, asociando = null, mensaje = mensaje,
            ordenes = emptyList(), locales = emptyList(), equipos = emptyList(), clientes = emptyList()) }
        try { cargar(0) }
        catch (error: FalloCuenta) {
            if (error.estado in listOf(401, 403)) throw error
            mutable.update { it.copy(error = "El cambio se guardó. No se pudo recargar el listado; pulsa actualizar.") }
        }
    }

    /** Valida el formulario y delega el alta o modificación a la operación correspondiente. */
    fun guardar() {
        if (mutable.value.cargando) return
        val f = mutable.value.formulario ?: return
        val errores = ValidadorGestion.validar(mutable.value.seccion, f)
        if (errores.isNotEmpty()) { mutable.update { it.copy(campos = errores) }; return }
        ejecutar {
            when (mutable.value.seccion) {
                SeccionGestion.LOCALES -> repository.guardarLocal(f)
                SeccionGestion.EQUIPOS -> repository.guardarEquipo(f)
                SeccionGestion.ORDENES -> repository.guardarOrden(f)
                else -> return@ejecutar
            }
            guardado("Registro guardado en el servidor.")
        }
    }

    fun detalle(id: String) = ejecutar {
        val orden = repository.orden(id)
        mutable.update { it.copy(detalle = orden, evidencias = emptyList(), fotosCargadas = false) }
    }
    fun cargarFotos(orden: OrdenRemota) = ejecutar {
        val fotos = repository.evidencias(orden.id)
        mutable.update { it.copy(evidencias = fotos, fotosCargadas = true) }
    }
    /** Importa la imagen seleccionada, limita su tamaño y la envía como evidencia autorizada. */
    fun agregarFoto(orden: OrdenRemota, context: android.content.Context, uri: android.net.Uri, archivoCamara: java.io.File? = null) = ejecutar {
        val bytes = withContext(Dispatchers.IO) {
            val archivo = try { com.example.proyecto_acis.data.local.AlmacenEvidencias(context.applicationContext)
                .importar(uri, orden.id, "Otra") { coroutineContext.ensureActive() }
            } finally { archivoCamara?.delete() }
            try {
                if (archivo.length() > 3 * 1024 * 1024) throw FalloCuenta("La foto debe tener hasta 3 MB. Elige una más pequeña.")
                archivo.readBytes()
            } finally { archivo.delete() }
        }
        val actualizada = repository.agregarFoto(orden, bytes)
        mostrarCambio(actualizada, "Fotografía guardada en el servidor.")
        mutable.update { it.copy(evidencias = emptyList(), fotosCargadas = false) }
    }
    fun eliminarFoto(orden: OrdenRemota, fotoId: String) = ejecutar {
        val actualizada = repository.eliminarFoto(orden, fotoId)
        mostrarCambio(actualizada, "Fotografía eliminada.")
        mutable.update { it.copy(evidencias = it.evidencias.filterNot { foto -> foto.id == fotoId }) }
    }
    fun eliminar(id: String, version: Long) = ejecutar { repository.eliminar(mutable.value.seccion, id, version); guardado("Registro eliminado.") }

    fun rechazar(orden: OrdenRemota) = ejecutar {
        repository.rechazar(orden)
        guardado("Orden rechazada. El planificador puede asignarla nuevamente.")
    }

    fun responderTecnico(orden: OrdenRemota, aceptar: Boolean, fechaMillis: Long? = null) = ejecutar {
        val actualizada = repository.responderTecnico(orden, aceptar, fechaMillis)
        mostrarCambio(actualizada, if (aceptar) "Orden aceptada." else "Orden postergada.")
    }

    fun iniciarVisita(orden: OrdenRemota, ubicacion: String?, lat: Double? = null, lng: Double? = null) = ejecutar {
        val actualizada = repository.iniciarVisita(orden, ubicacion, lat, lng)
        mostrarCambio(actualizada, "Llegada registrada.")
    }

    /** Guarda el borrador del técnico o envía el informe para la revisión del cliente. */
    fun guardarInforme(orden: OrdenRemota, diagnostico: String, actividad: String, materiales: String, finalizar: Boolean) = ejecutar {
        val actualizada = repository.guardarInforme(orden, diagnostico, actividad, materiales, finalizar)
        mostrarCambio(actualizada, if (finalizar) "Informe enviado al cliente." else "Borrador guardado.")
    }

    /** Registra la aprobación final del cliente o devuelve la orden con observaciones. */
    fun revisarCliente(orden: OrdenRemota, aprobar: Boolean, observacion: String?) = ejecutar {
        val actualizada = repository.revisarCliente(orden, aprobar, observacion)
        mostrarCambio(actualizada, if (aprobar) "Orden aprobada y cerrada." else "Observación enviada al técnico.")
    }

    fun responderSubsanacion(orden: OrdenRemota, respuesta: String) = ejecutar {
        val actualizada = repository.responderSubsanacion(orden, respuesta)
        mostrarCambio(actualizada, "Respuesta enviada al cliente.")
    }

    private fun mostrarCambio(orden: OrdenRemota, mensaje: String) {
        mutable.update { estado -> estado.copy(detalle = orden, mensaje = mensaje,
            ordenes = estado.ordenes.map { if (it.id == orden.id) orden else it }) }
    }

    fun prepararAsignacion(id: String) = ejecutar {
        val orden = repository.orden(id); val tecnicos = repository.directorio(RolCuenta.TECNICO)
        mutable.update { it.copy(asignando = orden, tecnicos = tecnicos) }
    }

    fun prepararAsociacion(id: String) = ejecutar {
        val cliente = repository.cliente(id); val cuentas = repository.directorio(RolCuenta.CLIENTE)
        mutable.update { it.copy(asociando = cliente, cuentas = cuentas) }
    }

    fun cerrarSeleccion() { if (!mutable.value.cargando) mutable.update { it.copy(asignando = null, asociando = null) } }
    fun asignar(tecnico: String?) {
        val orden = mutable.value.asignando ?: return
        ejecutar { repository.asignar(orden, tecnico); guardado("Asignación actualizada.") }
    }
    fun asociar(usuario: String?) {
        val cliente = mutable.value.asociando ?: return
        ejecutar { repository.asociar(cliente, usuario); guardado("Cuenta del cliente actualizada.") }
    }
}
