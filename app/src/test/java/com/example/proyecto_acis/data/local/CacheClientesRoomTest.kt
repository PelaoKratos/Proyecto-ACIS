package com.example.proyecto_acis.data.local

import androidx.room.Room
import org.robolectric.RuntimeEnvironment
import com.example.proyecto_acis.data.local.operaciones.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class CacheClientesRoomTest {
    private lateinit var db: ClientesRemotosDb
    @Before fun preparar() { db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),ClientesRemotosDb::class.java).allowMainThreadQueries().build() }
    @After fun cerrar() { db.close() }
    @Test fun consultaYBorradoNoCruzanCuentas() {
        val dao=db.paginas()
        dao.guardar(PaginaClienteEntidad("cuenta-a",0,"datos-a"))
        dao.guardar(PaginaClienteEntidad("cuenta-b",0,"datos-b"))
        assertEquals("datos-a",dao.leer("cuenta-a",0)); assertNull(dao.leer("cuenta-c",0))
        dao.borrar("cuenta-a")
        assertNull(dao.leer("cuenta-a",0)); assertEquals("datos-b",dao.leer("cuenta-b",0))
    }
    @Test fun paginaActualizadaReemplazaSoloSuInstantanea() {
        val dao=db.paginas()
        dao.guardar(PaginaClienteEntidad("cuenta-a",0,"anterior")); dao.guardar(PaginaClienteEntidad("cuenta-a",1,"pagina-1"))
        dao.guardar(PaginaClienteEntidad("cuenta-a",0,"actual"))
        assertEquals("actual",dao.leer("cuenta-a",0)); assertEquals("pagina-1",dao.leer("cuenta-a",1))
    }
}
