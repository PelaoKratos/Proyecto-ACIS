package com.example.proyecto_acis.data.local.operaciones

import android.content.Context
import androidx.room.*
import com.example.proyecto_acis.domain.model.operaciones.PaginaClientes
import com.google.gson.Gson

@Entity(tableName = "paginas_clientes", primaryKeys = ["espacio", "pagina"])
data class PaginaClienteEntidad(val espacio: String, val pagina: Int, val contenido: String)

@Dao
interface PaginasClientesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun guardar(fila: PaginaClienteEntidad)
    @Query("SELECT contenido FROM paginas_clientes WHERE espacio = :espacio AND pagina = :pagina") fun leer(espacio: String, pagina: Int): String?
    @Query("DELETE FROM paginas_clientes WHERE espacio = :espacio") fun borrar(espacio: String)
}

@Database(entities = [PaginaClienteEntidad::class], version = 1, exportSchema = true)
abstract class ClientesRemotosDb : RoomDatabase() { abstract fun paginas(): PaginasClientesDao }

class CacheClientesRoom(context: Context) : CacheClientes {
    private val db = Room.databaseBuilder(context.applicationContext, ClientesRemotosDb::class.java, "clientes_remotos.db").build()
    private val gson = Gson()
    override fun guardar(espacio: String, pagina: PaginaClientes) { db.paginas().guardar(PaginaClienteEntidad(espacio, pagina.pagina, gson.toJson(pagina))) }
    override fun leer(espacio: String, pagina: Int): PaginaClientes? = db.paginas().leer(espacio, pagina)?.let { gson.fromJson(it, PaginaClientes::class.java) }
    override fun borrar(espacio: String) { db.paginas().borrar(espacio) }
}
