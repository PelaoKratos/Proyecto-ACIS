package com.example.proyecto_acis.data.di

import android.app.Application
import com.example.proyecto_acis.BuildConfig
import com.example.proyecto_acis.data.local.CacheClimaLocal
import com.example.proyecto_acis.data.local.cuenta.SesionCifrada
import com.example.proyecto_acis.data.local.operaciones.CacheClientesRoom
import com.example.proyecto_acis.data.local.operaciones.EspacioClientes
import com.example.proyecto_acis.data.preferences.PreferenciasRepository
import com.example.proyecto_acis.data.remote.OpenMeteo
import com.example.proyecto_acis.data.remote.operaciones.ClienteOperaciones
import com.example.proyecto_acis.data.repository.ClimaRepository
import com.example.proyecto_acis.data.repository.OrdenesRepository
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.ClientesRepository
import com.example.proyecto_acis.data.repository.operaciones.GestionRepository
import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.session.SesionDemo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Composition root: crea y comparte las dependencias de la aplicación. */
class AppContainer(application: Application) {
    private val contexto = application.applicationContext
    private val tareasAplicacion = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val cuentas: CuentasRepository by lazy {
        val ajustes = contexto.getSharedPreferences("servidor_cuentas", Application.MODE_PRIVATE)
        CuentasRepository(
            SesionCifrada(contexto), BuildConfig.DEBUG,
            ajustes.getString("direccion", if (BuildConfig.DEBUG) "http://10.0.2.2:8081/" else "").orEmpty(),
            guardarDireccion = { ajustes.edit().putString("direccion", it).apply() }
        )
    }

    private val cacheClientes by lazy { CacheClientesRoom(contexto) }

    /** Crea el repositorio remoto del catálogo y las órdenes para la cuenta autenticada. */
    fun gestionRemota(cuenta: Cuenta): GestionRepository {
        val origen = cuentas.servidor
        val ajustes = contexto.getSharedPreferences("servidor_operaciones", Application.MODE_PRIVATE)
        val clave = EspacioClientes.de(origen, "", "")
        return GestionRepository(
            cuentas, cuenta, origen,
            ajustes.getString(clave, ClienteOperaciones.sugerir(origen)).orEmpty(),
            BuildConfig.DEBUG,
            guardarDireccion = { ajustes.edit().putString(clave, it).apply() }
        )
    }

    /** Crea el repositorio del cliente remoto, con la caché local de clientes. */
    fun clientesRemotos(cuenta: Cuenta): ClientesRepository {
        val origen = cuentas.servidor
        val ajustes = contexto.getSharedPreferences("servidor_operaciones", Application.MODE_PRIVATE)
        val clave = EspacioClientes.de(origen, "", "")
        return ClientesRepository(
            cuentas, cuenta, origen,
            ajustes.getString(clave, ClienteOperaciones.sugerir(origen)).orEmpty(),
            BuildConfig.DEBUG, cacheClientes,
            guardarDireccion = { ajustes.edit().putString(clave, it).apply() }
        )
    }

    val repository: OrdenesRepository by lazy {
        OrdenesRepository(contexto).also { repo -> tareasAplicacion.launch { repo.inicializar() } }
    }
    val clima: ClimaRepository by lazy { ClimaRepository(OpenMeteo(), CacheClimaLocal(contexto)) }
    val sesion = SesionDemo()
    val preferencias: PreferenciasRepository by lazy { PreferenciasRepository.crear(contexto) }

    /** Ejecuta tareas de inicialización en el ámbito de aplicación y en IO. */
    fun tareaEnSegundoPlano(bloque: suspend () -> Unit) {
        tareasAplicacion.launch { bloque() }
    }

    internal fun cerrarTareas() = tareasAplicacion.cancel()
}
