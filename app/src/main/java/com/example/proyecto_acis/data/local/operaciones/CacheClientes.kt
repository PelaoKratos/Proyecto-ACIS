package com.example.proyecto_acis.data.local.operaciones

import com.example.proyecto_acis.domain.model.operaciones.PaginaClientes
import java.security.MessageDigest

interface CacheClientes {
    fun guardar(espacio: String, pagina: PaginaClientes)
    fun leer(espacio: String, pagina: Int): PaginaClientes?
    fun borrar(espacio: String)
}

object EspacioClientes {
    fun de(usuarios: String, operaciones: String, cuenta: String): String = MessageDigest.getInstance("SHA-256")
        .digest("$usuarios|$operaciones|$cuenta".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
