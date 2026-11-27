package com.example.proyecto_acis.data.remote.cuenta

import com.example.proyecto_acis.domain.model.cuenta.FalloCuenta
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ClienteCuentas {
    fun direccion(valor: String, permitirHttp: Boolean): String {
        val url = valor.trim().toHttpUrlOrNull()
        if (url == null || url.username.isNotEmpty() || url.password.isNotEmpty() ||
            url.encodedPath != "/" || url.query != null || url.fragment != null || (!permitirHttp && !url.isHttps)) {
            throw FalloCuenta("Ingresa la dirección del servidor, sin rutas ni credenciales.",
                mapOf("servidor" to if (permitirHttp) "Ejemplo: http://10.0.2.2:8081" else "Usa una dirección HTTPS."))
        }
        return url.toString()
    }

    fun crear(direccion: String): ServicioCuentas = Retrofit.Builder().baseUrl(direccion)
        .client(OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(ServicioCuentas::class.java)
}
