package com.example.proyecto_acis.domain.model.cuenta

enum class RolCuenta(val etiqueta: String) {
    ADMINISTRADOR("Administrador"), PLANIFICADOR("Planificador"), TECNICO("Técnico"), CLIENTE("Cliente")
}

data class Cuenta(
    val id: String, val nombre: String, val correo: String,
    val rol: RolCuenta, val activo: Boolean, val version: Long
)

class FalloCuenta(
    override val message: String, val campos: Map<String, String> = emptyMap(), val estado: Int = 0
) : Exception(message)
