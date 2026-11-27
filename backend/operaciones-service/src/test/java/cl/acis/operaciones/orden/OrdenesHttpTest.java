package cl.acis.operaciones.orden;

import cl.acis.operaciones.soporte.CatalogoApiTest;
import cl.acis.comun.modelo.*;
import cl.acis.comun.web.FalloApi;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

class OrdenesHttpTest extends CatalogoApiTest {
    @Test void creaAsignaReasignaYQuitaAsignacion()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");var e=equipo(l,"Equipo");var o=orden(e,null);String id=o.path("id").asText();
        assertEquals("CREADA",o.path("estado").asText());assertTrue(o.path("codigo").asText().startsWith("OT-"));
        var asignada=put("ordenes/"+id+"/asignacion",Map.of("tecnicoId",tec.toString(),"version",0),200);assertEquals("ASIGNADA",asignada.path("estado").asText());
        put("ordenes/"+id+"/asignacion",Map.of("tecnicoId",otroTec.toString(),"version",1),200);
        var libre=put("ordenes/"+id+"/asignacion",Map.of("version",2),200);assertEquals("CREADA",libre.path("estado").asText());assertTrue(libre.path("tecnicoId").isNull());
    }
    @Test void flujoCompletoEtapaCuatroVisitaInformeRevisionYConformidad()throws Exception{
        var c=cliente("Cliente Etapa 4");put("clientes/"+c.path("id").asText()+"/cuenta",Map.of("usuarioId",cli.toString(),"version",0),200);
        var l=local(c,"Local Etapa 4");var e=equipo(l,"Equipo Etapa 4");var o=orden(e,tec);String id=o.path("id").asText();
        assertEquals("ASIGNADA",o.path("estado").asText());

        // 1. Técnico acepta la orden
        actor(Rol.TECNICO,tec);
        var aceptada=put("ordenes/"+id+"/respuesta",Map.of("aceptar",true,"version",0),200);
        assertEquals("ACEPTADA",aceptada.path("estado").asText());

        // 2. Técnico inicia visita (Check-in)
        var enVisita=put("ordenes/"+id+"/visita",Map.of("version",1),200);
        assertEquals("EN_VISITA",enVisita.path("estado").asText());
        assertFalse(enVisita.path("checkIn").isNull());
        assertTrue(enVisita.path("ubicacionCheckIn").isNull());

        // 3. Técnico finaliza informe
        var informe=put("ordenes/"+id+"/informe",Map.of("diagnostico","Fallo en el compresor","actividad","Se reemplaza el relé","materiales","1x Relé 220V","finalizar",true,"version",2),200);
        assertEquals("PENDIENTE_CONFORMIDAD",informe.path("estado").asText());
        assertEquals("Fallo en el compresor",informe.path("diagnostico").asText());

        // 4. Cliente observa la orden
        actor(Rol.CLIENTE,cli);
        var observada=put("ordenes/"+id+"/revision",Map.of("aprobar",false,"observacion","Falta probar la presión","version",3),200);
        assertEquals("OBSERVADA",observada.path("estado").asText());
        assertEquals("Falta probar la presión",observada.path("observacionCliente").asText());

        // 5. Técnico subsana la observación
        actor(Rol.TECNICO,tec);
        var subsanada=put("ordenes/"+id+"/subsanacion",Map.of("respuesta","Se probó la presión a 150 PSI correctamente","version",4),200);
        assertEquals("PENDIENTE_CONFORMIDAD",subsanada.path("estado").asText());

        // 6. Cliente aprueba la orden
        actor(Rol.CLIENTE,cli);
        var cerrada=put("ordenes/"+id+"/revision",Map.of("aprobar",true,"version",5),200);
        assertEquals("CERRADA",cerrada.path("estado").asText());
        assertFalse(cerrada.path("fechaConformidad").isNull());
    }
    @Test void tecnicoYClienteSoloVenSusOrdenesYNoLasPuedenModificar()throws Exception{
        var c=cliente("Propio");put("clientes/"+c.path("id").asText()+"/cuenta",Map.of("usuarioId",cli.toString(),"version",0),200);
        var l=local(c,"Local");var e=equipo(l,"Equipo");var propia=orden(e,tec);
        var c2=cliente("Ajeno");put("clientes/"+c2.path("id").asText()+"/cuenta",Map.of("usuarioId",otroCli.toString(),"version",0),200);
        var ajena=orden(equipo(local(c2,"Otro local"),"Otro equipo"),otroTec);
        for(Rol rol:List.of(Rol.TECNICO,Rol.CLIENTE)){
            actor(rol,rol==Rol.TECNICO?tec:cli);
            http.perform(get("/api/v1/ordenes").header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.contenido[0].id").value(propia.path("id").asText()));
            http.perform(get("/api/v1/ordenes/"+ajena.path("id").asText()).header("Authorization",auth())).andExpect(status().isNotFound());
            http.perform(delete("/api/v1/ordenes/"+propia.path("id").asText()+"?version=0").header("Authorization",auth())).andExpect(status().isForbidden());
        }
    }
    @Test void noAsignaCuentasDeClienteNiTecnicosNoDisponibles()throws Exception{
        var e=equipo(local(cliente("Cliente"),"Local"),"Equipo");
        for(UUID id:List.of(cli,UUID.randomUUID())) http.perform(post("/api/v1/ordenes").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(datosOrden(e,id)))).andExpect(status().isBadRequest());
        when(directorio.buscar(token,tec)).thenThrow(new FalloApi(503,"NO_DISPONIBLE","Directorio no disponible."));
        http.perform(post("/api/v1/ordenes").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(datosOrden(e,tec)))).andExpect(status().isServiceUnavailable());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM ordenes",Integer.class));
    }
    @Test void conservaSlaYUbicacionSinReescribirElAcuerdoAlEditarDescripcion()throws Exception{
        var c=cliente("Cliente");var l=local(c,"Local");var e=equipo(l,"Equipo");var o=orden(e,tec);
        jdbc.update("UPDATE clientes SET horas_llegada=12,horas_resolucion=48 WHERE id=?",UUID.fromString(c.path("id").asText()));
        var datos=datosOrden(e,null);datos.put("version",0);
        var editada=put("ordenes/"+o.path("id").asText(),datos,200);
        assertEquals(4,editada.path("horasLlegada").asInt());assertEquals(24,editada.path("horasResolucion").asInt());
        assertEquals(-36.82,editada.path("latitud").asDouble());assertEquals("Av. Prat 120",editada.path("direccion").asText());
        assertEquals(12,orden(e,null).path("horasLlegada").asInt());
    }
    @Test void clienteConHistorialNoSeTransfiereAOtraCuenta()throws Exception{
        var c=cliente("Cliente");var e=equipo(local(c,"Local"),"Equipo");orden(e,tec);
        var vinculada=put("clientes/"+c.path("id").asText()+"/cuenta",Map.of("usuarioId",cli.toString(),"version",0),200);
        put("clientes/"+c.path("id").asText()+"/cuenta",Map.of("usuarioId",otroCli.toString(),"version",vinculada.path("version").asLong()),409);
        put("clientes/"+c.path("id").asText()+"/cuenta",Map.of("version",vinculada.path("version").asLong()),409);
        actor(Rol.CLIENTE,cli);http.perform(get("/api/v1/ordenes").header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
    }
    @Test void cuentaDeClienteNoPuedeVincularseADosClientes()throws Exception{
        var a=cliente("Uno");var b=cliente("Dos");
        put("clientes/"+a.path("id").asText()+"/cuenta",Map.of("usuarioId",cli.toString(),"version",0),200);
        put("clientes/"+b.path("id").asText()+"/cuenta",Map.of("usuarioId",cli.toString(),"version",0),409);
        put("clientes/"+b.path("id").asText()+"/cuenta",Map.of("usuarioId",tec.toString(),"version",0),400);
    }
    @Test void estadosIniciadosYVersionesAntiguasBloqueanEdicionYBorrado()throws Exception{
        var e=equipo(local(cliente("Cliente"),"Local"),"Equipo");var o=orden(e,tec);String id=o.path("id").asText();
        jdbc.update("UPDATE ordenes SET estado='ACEPTADA',version=1 WHERE id=?",UUID.fromString(id));
        var d=datosOrden(e,null);d.put("version",1);
        put("ordenes/"+id,d,409);put("ordenes/"+id+"/asignacion",Map.of("tecnicoId",otroTec.toString(),"version",1),409);
        http.perform(delete("/api/v1/ordenes/"+id+"?version=1").header("Authorization",auth())).andExpect(status().isConflict());
    }
    @Test void fechasCamposYEnumInvalidosNoCreanOrdenes()throws Exception{
        var e=equipo(local(cliente("Cliente"),"Local"),"Equipo");
        for(String campo:List.of("equipoId","descripcion","fechaProgramada","tipo","prioridad")){
            var d=datosOrden(e,null);d.remove(campo);
            http.perform(post("/api/v1/ordenes").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(d))).andExpect(status().isBadRequest());
        }
        var d=datosOrden(e,null);d.put("clienteId",UUID.randomUUID().toString());
        http.perform(post("/api/v1/ordenes").header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(d))).andExpect(status().isBadRequest());
    }
    @Test void dosEdicionesNoPisanLaMismaVersion()throws Exception{
        var e=equipo(local(cliente("Cliente"),"Local"),"Equipo");var o=orden(e,null);var d=datosOrden(e,null);d.put("version",0);
        var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> cambiar=()->http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/ordenes/"+o.path("id").asText()).header("Authorization",auth()).contentType("application/json").content(json.writeValueAsBytes(d))).andReturn().getResponse().getStatus();
            var resultados=pool.invokeAll(List.of(cambiar,cambiar)).stream().map(f->{try{return f.get();}catch(Exception ex){throw new RuntimeException(ex);}}).sorted().toList();
            assertEquals(List.of(200,409),resultados);
        } finally {pool.shutdownNow();}
    }
}
