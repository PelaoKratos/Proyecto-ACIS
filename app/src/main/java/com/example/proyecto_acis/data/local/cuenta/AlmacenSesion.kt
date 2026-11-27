package com.example.proyecto_acis.data.local.cuenta

class SesionGuardada(val servidor: String, val acceso: String, val renovacion: String)

interface AlmacenSesion {
    fun leer(): SesionGuardada?
    fun guardar(sesion: SesionGuardada)
    fun borrar()
}
