package com.example.proyecto_acis.data.remote.operaciones

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ClienteOperaciones {
    fun sugerir(usuarios: String): String {
        val url = usuarios.toHttpUrlOrNull() ?: return ""
        return if (url.port == 8081) url.newBuilder().port(8082).build().toString() else ""
    }
    private fun retrofit(servidor: String): Retrofit = Retrofit.Builder().baseUrl(servidor)
        .client(OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build())
        .addConverterFactory(GsonConverterFactory.create()).build()
    fun crear(servidor: String): ServicioClientes = retrofit(servidor).create(ServicioClientes::class.java)
    fun gestion(servidor: String): ServicioGestion = retrofit(servidor).create(ServicioGestion::class.java)
}
