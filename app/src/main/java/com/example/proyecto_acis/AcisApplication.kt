package com.example.proyecto_acis

import android.app.Application
import com.example.proyecto_acis.data.di.AppContainer

/** Punto de composición Android. La UI recibe dependencias desde [container]. */
class AcisApplication : Application() {
    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { AppContainer(this) }
}
