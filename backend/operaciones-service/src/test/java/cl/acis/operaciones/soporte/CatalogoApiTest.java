package cl.acis.operaciones.soporte;

import cl.acis.comun.modelo.*;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.seguridad.cliente.*;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
public abstract class CatalogoApiTest {
    @Autowired protected MockMvc http;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @MockitoBean protected ConsultaSesion sesiones;
    @MockitoBean protected DirectorioRemoto directorio;
    protected final UUID plan=UUID.randomUUID(),tec=UUID.randomUUID(),otroTec=UUID.randomUUID(),cli=UUID.randomUUID(),otroCli=UUID.randomUUID();
    protected final String token="p".repeat(43);
    protected String auth(){return "Bearer "+token;}
    protected void actor(Rol rol,UUID id){when(sesiones.consultar(token)).thenReturn(new CuentaRemota(id,"Actor","actor@example.test",rol,true,0));}
    @BeforeEach void prepararCatalogo(){
        limpiarCatalogo(); reset(sesiones,directorio);actor(Rol.PLANIFICADOR,plan);
        when(directorio.buscar(eq(token),any(UUID.class))).thenAnswer(inv -> {
            UUID id=inv.getArgument(1); Rol rol=(id.equals(tec)||id.equals(otroTec))?Rol.TECNICO:(id.equals(cli)||id.equals(otroCli))?Rol.CLIENTE:null;
            if(rol==null)throw new FalloApi(400,"CUENTA_NO_DISPONIBLE","La cuenta no está disponible.");
            return new CuentaReferencia(id,"Cuenta de prueba","prueba@example.test",rol,true);
        });
    }
    @AfterEach void limpiarCatalogo(){for(String tabla:List.of("ordenes","equipos","locales","clientes"))jdbc.update("DELETE FROM "+tabla);}
    protected JsonNode cuerpo(MvcResult r)throws Exception{return json.readTree(r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));}
    protected JsonNode crear(String ruta,Object datos)throws Exception{return cuerpo(http.perform(post("/api/v1/"+ruta).header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(datos))).andExpect(status().isCreated()).andReturn());}
    protected JsonNode put(String ruta,Object datos,int codigo)throws Exception{return cuerpo(http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/"+ruta).header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(datos))).andExpect(status().is(codigo)).andReturn());}
    protected JsonNode cliente(String nombre)throws Exception{return crear("clientes",Map.of("nombre",nombre,"horasLlegada",4,"horasResolucion",24));}
    protected JsonNode local(JsonNode cliente,String nombre)throws Exception{return crear("locales",Map.of("clienteId",cliente.path("id").asText(),"nombre",nombre,"direccion","Av. Prat 120","latitud",-36.82,"longitud",-73.05));}
    protected JsonNode equipo(JsonNode local,String nombre)throws Exception{return crear("equipos",Map.of("localId",local.path("id").asText(),"nombre",nombre,"tipo","Refrigeración","esExterior",true));}
    protected Map<String,Object> datosOrden(JsonNode equipo,UUID tecnico){
        Map<String,Object> datos=new HashMap<>(Map.of("equipoId",equipo.path("id").asText(),"descripcion","Revisar funcionamiento","fechaProgramada","2026-11-28T10:30:00-03:00","tipo","PREVENTIVA","prioridad","MEDIA"));
        if(tecnico!=null)datos.put("tecnicoId",tecnico.toString());return datos;
    }
    protected JsonNode orden(JsonNode equipo,UUID tecnico)throws Exception{return crear("ordenes",datosOrden(equipo,tecnico));}
}
