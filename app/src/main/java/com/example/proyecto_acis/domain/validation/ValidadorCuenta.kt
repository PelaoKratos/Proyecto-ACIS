package com.example.proyecto_acis.domain.validation

object ValidadorCuenta {
    fun nombre(valor: String): String? = when {
        valor.isBlank() -> "Ingresa tu nombre."
        valor.trim().length > 120 -> "Usa hasta 120 caracteres."
        else -> null
    }

    fun correo(valor: String): String? = if (valor.trim().length > 254 ||
        !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(valor.trim())) "Ingresa un correo válido." else null

    fun clave(valor: String): String? = when {
        valor.isBlank() || valor.length !in 8..64 -> "Usa entre 8 y 64 caracteres."
        valor.toByteArray(Charsets.UTF_8).size > 72 -> "Usa una clave de hasta 72 bytes; reduce los símbolos o su longitud."
        else -> null
    }

    fun codigo(valor: String): String? = if (Regex("[A-Za-z0-9_-]{43}").matches(valor.trim())) null
        else "Copia el código completo del correo."
}
