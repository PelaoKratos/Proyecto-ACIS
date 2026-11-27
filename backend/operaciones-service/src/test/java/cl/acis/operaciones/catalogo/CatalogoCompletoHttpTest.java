package cl.acis.operaciones.catalogo;

import cl.acis.operaciones.soporte.CatalogoApiTest;
import cl.acis.comun.modelo.Rol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

class CatalogoCompletoHttpTest extends CatalogoApiTest {
    @ParameterizedTest @EnumSource(Rol.class)
    void catalogoYDirectorioSonSoloParaGestores(Rol rol)throws Exception{
        actor(rol,plan);
        for(String ruta:List.of("locales","equipos")) http.perform(get("/api/v1/"+ruta).header("Authorization",auth()))
            .andExpect(status().is(rol==Rol.ADMINISTRADOR||rol==Rol.PLANIFICADOR?200:403));
    }
    @Test void crudLocalesYEquiposConVersionYFiltros()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");var e=equipo(l,"Equipo");
        http.perform(get("/api/v1/locales?clienteId="+c.path("id").asText()).header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        http.perform(get("/api/v1/equipos?localId="+UUID.randomUUID()).header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        var editado=put("equipos/"+e.path("id").asText(),Map.of("localId",l.path("id").asText(),"nombre","Equipo editado","tipo","Aire","version",0),200);
        assertEquals(1,editado.path("version").asInt());
        put("locales/"+l.path("id").asText(),Map.of("clienteId",c.path("id").asText(),"nombre","Local editado","version",0),200);
        http.perform(delete("/api/v1/equipos/"+e.path("id").asText()+"?version=1").header("Authorization",auth())).andExpect(status().isNoContent());
        http.perform(delete("/api/v1/locales/"+l.path("id").asText()+"?version=1").header("Authorization",auth())).andExpect(status().isNoContent());
    }
    @Test void relacionesImpidenBorradosEnCascada()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");var e=equipo(l,"Equipo");orden(e,tec);
        for(String ruta:List.of("clientes/"+c.path("id").asText(),"locales/"+l.path("id").asText(),"equipos/"+e.path("id").asText()))
            http.perform(delete("/api/v1/"+ruta+"?version=0").header("Authorization",auth())).andExpect(status().isConflict());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM ordenes",Integer.class));
    }
    @Test void validaReferenciasCoordenadasYDuplicados()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");
        for(Map<String,Object> datos:List.of(Map.<String,Object>of("clienteId",UUID.randomUUID().toString(),"nombre","Otro"),
            Map.<String,Object>of("clienteId",c.path("id").asText(),"nombre","Otro","latitud",-36.0),
            Map.<String,Object>of("clienteId",c.path("id").asText(),"nombre","Otro","latitud",91,"longitud",0)))
            http.perform(post("/api/v1/locales").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(datos))).andExpect(status().isBadRequest());
        http.perform(post("/api/v1/locales").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(Map.of("clienteId",c.path("id").asText(),"nombre"," local ")))).andExpect(status().isConflict());
        var e=equipo(l,"Equipo");
        put("equipos/"+e.path("id").asText(),Map.of("localId",UUID.randomUUID().toString(),"nombre","Movido","tipo","Otro","version",0),400);
        http.perform(delete("/api/v1/equipos/"+e.path("id").asText()+"?version=9").header("Authorization",auth())).andExpect(status().isConflict());
    }
    @Test void versionesRequeridasYReferenciasNoSePuedenSuplantar()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");
        put("locales/"+l.path("id").asText(),Map.of("clienteId",c.path("id").asText(),"nombre","Sin version"),400);
        http.perform(post("/api/v1/equipos").header("Authorization",auth()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("localId",l.path("id").asText(),"nombre","Equipo","tipo","Tipo","clienteId",c.path("id").asText())))).andExpect(status().isBadRequest());
    }
}
