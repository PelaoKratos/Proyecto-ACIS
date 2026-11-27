package com.example.proyecto_acis.ui.operaciones

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.proyecto_acis.data.local.cuenta.*
import com.example.proyecto_acis.data.local.operaciones.CacheClientes
import com.example.proyecto_acis.data.repository.cuenta.CuentasRepository
import com.example.proyecto_acis.data.repository.operaciones.ClientesRepository
import com.example.proyecto_acis.domain.model.cuenta.Cuenta
import com.example.proyecto_acis.domain.model.operaciones.PaginaClientes
import com.example.proyecto_acis.ui.screens.operaciones.ClientesRemotos
import com.example.proyecto_acis.ui.theme.ProyectoACISTheme
import com.example.proyecto_acis.ui.viewmodel.operaciones.ClientesViewModel
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClientesPantallaTest {
    @get:Rule val compose=createComposeRule()
    private val usuarios=MockWebServer()
    private val operaciones=MockWebServer()
    private lateinit var cuentas:CuentasRepository
    private lateinit var cuenta:Cuenta
    private lateinit var vm:ClientesViewModel
    private val cliente="""{"id":"cliente-1","nombre":"Cliente nuevo","horasLlegada":4,"horasResolucion":24,"version":0}"""
    private fun pagina(cliente:String?)="""{"contenido":[${cliente.orEmpty()}],"pagina":0,"tamano":20,"total":${if(cliente==null)0 else 1}}"""
    @Before fun preparar()=runBlocking {
        usuarios.start();operaciones.start()
        val almacen=object:AlmacenSesion{
            var dato:SesionGuardada?=null
            override fun leer()=dato
            override fun guardar(sesion:SesionGuardada){dato=sesion}
            override fun borrar(){dato=null}
        }
        cuentas=CuentasRepository(almacen,true,usuarios.url("/").toString())
        usuarios.enqueue(MockResponse().setHeader("Content-Type","application/json").setBody("""{"tokenAcceso":"acceso","tokenRenovacion":"renovar","venceEnSegundos":900,"usuario":{"id":"cuenta-1","nombre":"Prueba","correo":"p@example.test","rol":"PLANIFICADOR","activo":true,"version":0}}"""))
        cuenta=cuentas.login("p@example.test","clave prueba")
    }
    @After fun terminar(){usuarios.shutdown();operaciones.shutdown()}
    private fun respuesta(cuerpo:String,codigo:Int=200){operaciones.enqueue(MockResponse().setResponseCode(codigo).setHeader("Content-Type","application/json").setBody(cuerpo))}
    private fun montar(inicial:String){
        respuesta(inicial)
        val direccion=operaciones.url("/").toString()
        val cache=object:CacheClientes{
            override fun guardar(espacio:String,pagina:PaginaClientes){}
            override fun leer(espacio:String,pagina:Int):PaginaClientes?=null
            override fun borrar(espacio:String){}
        }
        compose.setContent { ProyectoACISTheme { Surface {
            vm=remember{ClientesViewModel(ClientesRepository(cuentas,cuenta,cuentas.servidor,direccion,true,cache)) {}}
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) { ClientesRemotos(vm) }
        } } }
        esperar()
    }
    private fun esperar(){compose.waitUntil(15_000){!vm.estado.value.cargando}}
    private fun click(texto:String){compose.onNodeWithText(texto).performScrollTo().performClick()}
    private fun escribir(campo:String,valor:String){compose.onNodeWithText(campo).performScrollTo().performTextReplacement(valor)}

    @Test fun crearEditarYEliminarClienteDesdeLaPantalla(){
        montar(pagina(null));click("Crear cliente");click("Guardar cliente")
        compose.onNodeWithText("Ingresa el nombre del cliente.").assertExists()
        escribir("Nombre del cliente","Cliente nuevo");escribir("Horas para llegar","4");escribir("Horas para resolver","24")
        respuesta(cliente,201);respuesta(pagina(cliente));click("Guardar cliente");esperar()
        compose.onNodeWithText("Cliente guardado.").assertExists()
        respuesta(cliente);click("Editar");esperar()
        escribir("Nombre del cliente","Cliente editado")
        val editado=cliente.replace("Cliente nuevo","Cliente editado").replace("\"version\":0","\"version\":1")
        respuesta(editado);respuesta(pagina(editado));click("Guardar cliente");esperar()
        compose.onNodeWithText("Cliente editado").assertExists()
        click("Eliminar");respuesta("",204);respuesta(pagina(null))
        compose.onNodeWithText("Eliminar cliente").performClick();esperar()
        compose.onNodeWithText("Cliente eliminado.").assertExists()
        compose.onNodeWithText("Cliente editado").assertDoesNotExist()
    }
    @Test fun conflictoConservaElFormularioHastaRecargar(){
        montar(pagina(cliente));respuesta(cliente);click("Editar");esperar()
        escribir("Nombre del cliente","Cambio local")
        respuesta("""{"mensaje":"El cliente cambió. Actualiza la lista.","campos":{}}""",409)
        click("Guardar cliente");esperar()
        compose.onNodeWithText("Cambio local").assertExists()
        respuesta(cliente.replace("Cliente nuevo","Otro dispositivo").replace("\"version\":0","\"version\":1"))
        click("Recargar datos del cliente");esperar()
        compose.onNodeWithText("Otro dispositivo").assertExists()
    }
}
