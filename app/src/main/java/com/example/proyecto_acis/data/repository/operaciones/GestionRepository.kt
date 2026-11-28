package com.example.proyecto_acis.data.repository.operaciones

import com.example.proyecto_acis.data.remote.cuenta.ClienteCuentas
import com.example.proyecto_acis.data.remote.operaciones.*
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.domain.model.cuenta.*
import com.example.proyecto_acis.domain.model.operaciones.*
import com.example.proyecto_acis.domain.validation.*
import retrofit2.HttpException
import retrofit2.Response
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/** Conecta la gestión remota con Retrofit y comprueba la sesión y el rol antes de escribir. */
class GestionRepository(private val cuentas: CuentasRepository, private val cuenta: Cuenta, private val origen: String,
    direccion: String, private val permitirHttp: Boolean, private val guardarDireccion: (String) -> Unit = {}) {
    var servidor = direccion
        private set
    private var servicio: ServicioGestion? = null
    val rol get() = cuenta.rol
    val gestor get() = cuenta.rol in listOf(RolCuenta.ADMINISTRADOR, RolCuenta.PLANIFICADOR)
    private fun api(): ServicioGestion = servicio ?: ClienteOperaciones.gestion(ClienteCuentas.direccion(servidor, permitirHttp)).also { servicio = it }
    /** Ejecuta una petición autenticada y bloquea modificaciones para roles sin permiso de gestión. */
    private suspend fun <T> llamar(escritura: Boolean = false, accion: suspend (ServicioGestion, String) -> T): T {
        if (escritura && !gestor) throw FalloCuenta("No tienes permiso para administrar el catálogo.", estado = 403)
        return cuentas.operar(cuenta.id, origen) { accion(api(), it) }
    }
    suspend fun configurar(valor: String) = withContext(Dispatchers.IO) {
        val url = ClienteCuentas.direccion(valor, permitirHttp)
        guardarDireccion(url); servidor = url; servicio = null
    }
    private suspend fun <T> todas(consultar: suspend (Int) -> PaginaRemota<T>): List<T> {
        val resultado = mutableListOf<T>(); var pagina = 0; var limite = 1L
        while (pagina.toLong() < limite) {
            val datos = consultar(pagina)
            if (datos.pagina != pagina || datos.tamano <= 0 || datos.contenido.size > datos.tamano || datos.total < 0) throw FalloCuenta("La respuesta del catálogo no es válida.")
            if (pagina == 0) limite = (datos.total + datos.tamano - 1) / datos.tamano
            resultado.addAll(datos.contenido); pagina++
        }
        return resultado
    }
    suspend fun clientes() = todas { p -> llamar(true) { a, t -> a.clientes(t, p) } }
    suspend fun todosLocales() = todas { p -> llamar(true) { a, t -> a.locales(t, p, 100) } }
    suspend fun todosEquipos() = todas { p -> llamar(true) { a, t -> a.equipos(t, p, 100) } }
    suspend fun directorio(rol: RolCuenta) = todas { p -> llamar(true) { a, t -> a.directorio(t, rol.name, p) } }
    suspend fun locales(pagina: Int) = llamar(true) { a, t -> a.locales(t, pagina) }
    suspend fun equipos(pagina: Int) = llamar(true) { a, t -> a.equipos(t, pagina) }
    suspend fun ordenes(pagina: Int) = llamar { a, t -> a.ordenes(t, pagina) }
    suspend fun local(id: String) = llamar(true) { a, t -> a.local(t, id) }
    suspend fun equipo(id: String) = llamar(true) { a, t -> a.equipo(t, id) }
    suspend fun orden(id: String) = llamar { a, t -> a.orden(t, id) }
    suspend fun evidencias(id: String): List<EvidenciaRemota> = withContext(Dispatchers.IO) {
        val referencias = llamar { a, t -> a.evidencias(t, id) }
        if (referencias.size > 6) throw FalloCuenta("La lista de fotografías no es válida.")
        referencias.map { foto ->
            val contenido = llamar { a, t -> a.foto(t, id, foto.id).use { respuesta ->
                respuesta.byteStream().use { entrada ->
                    val salida = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val leidos = entrada.read(buffer)
                        if (leidos < 0) break
                        if (salida.size() + leidos > 3 * 1024 * 1024) throw FalloCuenta("La fotografía supera el tamaño permitido.")
                        salida.write(buffer, 0, leidos)
                    }
                    salida.toByteArray()
                }
            } }
            EvidenciaRemota(foto.id, contenido)
        }
    }
    suspend fun agregarFoto(orden: OrdenRemota, contenido: ByteArray): OrdenRemota {
        if (contenido.isEmpty() || contenido.size > 3 * 1024 * 1024) throw FalloCuenta("La foto debe tener hasta 3 MB.")
        return llamar { a, t -> a.agregarFoto(t, orden.id, orden.version, contenido.toRequestBody("image/jpeg".toMediaType())) }
    }
    suspend fun eliminarFoto(orden: OrdenRemota, fotoId: String) = llamar { a, t -> a.eliminarFoto(t, orden.id, fotoId, orden.version) }
    suspend fun cliente(id: String) = llamar(true) { a, t -> a.cliente(t, id) }
    suspend fun asociar(cliente: ClienteRemoto, usuario: String?) = llamar(true) { a, t -> a.asociar(t, cliente.id, AsociarCuentaRemota(usuario, cliente.version)) }
    private fun validar(seccion: SeccionGestion, datos: FormularioGestion) {
        val errores = ValidadorGestion.validar(seccion, datos)
        if (errores.isNotEmpty()) throw FalloCuenta("Revisa los campos indicados.", errores)
    }
    suspend fun guardarLocal(f: FormularioGestion): LocalRemoto {
        validar(SeccionGestion.LOCALES, f)
        val d = LocalSolicitud(f.padreId, f.nombre.trim(), f.direccion.trim(), f.latitud.toDoubleOrNull(), f.longitud.toDoubleOrNull(), f.version)
        return llamar(true) { a, t -> if (f.id == null) a.crearLocal(t, d) else a.editarLocal(t, f.id, d) }
    }
    suspend fun guardarEquipo(f: FormularioGestion): EquipoRemoto {
        validar(SeccionGestion.EQUIPOS, f)
        val d = EquipoSolicitud(f.padreId, f.nombre.trim(), f.tipoEquipo.trim(), f.ubicacion.trim(), f.exterior, f.ultimaMantencion, f.version)
        return llamar(true) { a, t -> if (f.id == null) a.crearEquipo(t, d) else a.editarEquipo(t, f.id, d) }
    }
    suspend fun guardarOrden(f: FormularioGestion): OrdenRemota {
        validar(SeccionGestion.ORDENES, f)
        val fecha = FechaRemota.iso(f.fechaMillis)
        return llamar(true) { a, t -> if (f.id == null) a.crearOrden(t, CrearOrdenRemota(f.padreId, f.descripcion.trim(), fecha, f.tipo, f.prioridad, f.tecnicoId))
            else a.editarOrden(t, f.id, EditarOrdenRemota(f.padreId, f.descripcion.trim(), fecha, f.tipo, f.prioridad, requireNotNull(f.version))) }
    }
    suspend fun asignar(orden: OrdenRemota, tecnico: String?) = llamar(true) { a, t -> a.asignar(t, orden.id, AsignarOrdenRemota(tecnico, orden.version)) }
    suspend fun rechazar(orden: OrdenRemota) = llamar { a, t -> comprobar(a.rechazar(t, orden.id, orden.version)) }

    suspend fun responderTecnico(orden: OrdenRemota, aceptar: Boolean, fechaMillis: Long?) = llamar(false) { a, t ->
        a.responderTecnico(t, orden.id, RespuestaTecnicoRemota(aceptar, fechaMillis?.let { FechaRemota.iso(it) }, orden.version))
    }
    suspend fun iniciarVisita(orden: OrdenRemota, ubicacion: String?, lat: Double?, lng: Double?) = llamar(false) { a, t ->
        a.iniciarVisita(t, orden.id, VisitaRemota(ubicacion, lat, lng, orden.version))
    }
    suspend fun guardarInforme(orden: OrdenRemota, diagnostico: String, actividad: String, materiales: String, finalizar: Boolean) = llamar(false) { a, t ->
        a.guardarInforme(t, orden.id, InformeRemoto(diagnostico, actividad, materiales, finalizar, orden.version))
    }
    suspend fun revisarCliente(orden: OrdenRemota, aprobar: Boolean, observacion: String?) = llamar(false) { a, t ->
        a.revisarCliente(t, orden.id, RevisionClienteRemota(aprobar, observacion, orden.version))
    }
    suspend fun responderSubsanacion(orden: OrdenRemota, respuesta: String) = llamar(false) { a, t ->
        a.responderSubsanacion(t, orden.id, SubsanacionRemota(respuesta, orden.version))
    }
    private fun comprobar(r: Response<Unit>) { if (!r.isSuccessful) throw HttpException(r) }
    suspend fun eliminar(seccion: SeccionGestion, id: String, version: Long) = llamar(true) { a, t ->
        comprobar(when (seccion) { SeccionGestion.LOCALES -> a.eliminarLocal(t, id, version)
            SeccionGestion.EQUIPOS -> a.eliminarEquipo(t, id, version)
            SeccionGestion.ORDENES -> a.eliminarOrden(t, id, version)
            else -> throw FalloCuenta("Acción no disponible.") })
    }
}
