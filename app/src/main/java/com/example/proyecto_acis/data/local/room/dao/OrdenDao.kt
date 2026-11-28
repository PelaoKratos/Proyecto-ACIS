package com.example.proyecto_acis.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.proyecto_acis.data.local.room.entity.OrdenEntidad

/** Consultas Room para crear, leer, actualizar y eliminar órdenes locales. */
@Dao
interface OrdenDao {
    /** Devuelve todas las órdenes locales en un orden estable para mostrarlas. */
    @Query("SELECT * FROM ordenes ORDER BY id ASC")
    fun leer(): List<OrdenEntidad>

    /** Busca una orden local por su identificador. */
    @Query("SELECT * FROM ordenes WHERE id = :id")
    fun buscar(id: String): OrdenEntidad?

    /** Inserta una nueva orden. */
    @Insert fun insertar(orden: OrdenEntidad)
    /** Actualiza una orden existente y devuelve el número de filas afectadas. */
    @Update fun actualizar(orden: OrdenEntidad): Int

    /** Elimina solo si la orden conserva el estado esperado por la operación. */
    @Query("DELETE FROM ordenes WHERE id = :id AND estado = :estado")
    fun eliminar(id: String, estado: String): Int

    /** Lista equipos que tienen órdenes asociadas para proteger referencias usadas. */
    @Query("SELECT DISTINCT equipoId FROM ordenes WHERE equipoId IS NOT NULL")
    fun equiposConOrdenes(): List<String>
}
