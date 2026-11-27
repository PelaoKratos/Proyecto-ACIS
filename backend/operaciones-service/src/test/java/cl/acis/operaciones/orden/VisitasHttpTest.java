package cl.acis.operaciones.orden;

import cl.acis.comun.modelo.Rol;
import cl.acis.operaciones.soporte.CatalogoApiTest;
import org.junit.jupiter.api.Test;
import java.util.Map;
import java.time.OffsetDateTime;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VisitasHttpTest extends CatalogoApiTest {
    @Test void tecnicoEnviaInformeYClientePideCorreccionAntesDeAprobar() throws Exception {
        var c = cliente("Cliente");
        put("clientes/" + c.path("id").asText() + "/cuenta", Map.of("usuarioId", cli, "version", 0), 200);
        String ruta = "ordenes/" + orden(equipo(local(c, "Local"), "Equipo"), tec).path("id").asText();
        put(ruta + "/respuesta", Map.of("aceptar", true, "version", 0), 403);
        actor(Rol.TECNICO, otroTec);
        put(ruta + "/respuesta", Map.of("aceptar", true, "version", 0), 404);
        actor(Rol.TECNICO, tec);
        put(ruta + "/visita", Map.of("version", 0), 409);
        put(ruta + "/respuesta", Map.of("version", 0), 400);
        put(ruta + "/respuesta", Map.of("aceptar", true, "version", 0), 200);
        put(ruta + "/visita", Map.of("latitud", -36.82, "version", 1), 400);
        var visita = put(ruta + "/visita", Map.of("latitud", -36.82, "longitud", -73.05, "version", 1), 200);
        assertEquals("-36.82, -73.05", visita.path("ubicacionCheckIn").asText());
        assertFalse(visita.path("checkIn").isNull());
        put(ruta + "/informe", Map.of("finalizar", true, "version", 2), 400);
        put(ruta + "/informe", Map.of("diagnostico", "Borrador privado", "finalizar", false, "version", 2), 200);
        actor(Rol.CLIENTE, cli);
        var borrador = cuerpo(http.perform(get("/api/v1/" + ruta).header("Authorization", auth())).andExpect(status().isOk()).andReturn());
        assertTrue(borrador.path("diagnostico").isNull());
        put(ruta + "/revision", Map.of("aprobar", true, "version", 3), 409);
        actor(Rol.TECNICO, tec);
        var informe = Map.of("diagnostico", "Filtro sucio", "actividad", "Limpieza", "finalizar", true, "version", 3);
        assertEquals("PENDIENTE_CONFORMIDAD", put(ruta + "/informe", informe, 200).path("estado").asText());
        put(ruta + "/informe", informe, 409);
        actor(Rol.CLIENTE, otroCli);
        put(ruta + "/revision", Map.of("aprobar", true, "version", 4), 404);
        actor(Rol.CLIENTE, cli);
        put(ruta + "/revision", Map.of("aprobar", false, "observacion", " ", "version", 4), 400);
        put(ruta + "/revision", Map.of("aprobar", false, "observacion", "Revisar ruido", "version", 4), 200);
        put(ruta + "/revision", Map.of("aprobar", true, "version", 5), 409);
        actor(Rol.TECNICO, tec);
        put(ruta + "/subsanacion", Map.of("respuesta", "Se ajustó la rejilla", "version", 5), 200);
        actor(Rol.CLIENTE, cli);
        var cerrada = put(ruta + "/revision", Map.of("aprobar", true, "version", 6), 200);
        assertEquals("CERRADA", cerrada.path("estado").asText());
        assertFalse(cerrada.path("fechaConformidad").isNull());
    }

    @Test void postergarRequiereFechaYRechazarDevuelveLaOrdenAlPlanificador() throws Exception {
        String ruta = "ordenes/" + orden(equipo(local(cliente("Cliente"), "Local"), "Equipo"), tec).path("id").asText();
        actor(Rol.TECNICO, tec);
        put(ruta + "/respuesta", Map.of("aceptar", false, "version", 0), 400);
        var fecha = OffsetDateTime.now().plusYears(1).withNano(0);
        var postergada = put(ruta + "/respuesta", Map.of("aceptar", false, "fechaProgramada", fecha.toString(), "version", 0), 200);
        assertEquals(fecha.toInstant(), OffsetDateTime.parse(postergada.path("fechaProgramada").asText()).toInstant());
        http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/" + ruta + "/rechazo")
            .header("Authorization", auth()).param("version", "1")).andExpect(status().isNoContent());
        http.perform(get("/api/v1/" + ruta).header("Authorization", auth())).andExpect(status().isNotFound());
        actor(Rol.PLANIFICADOR, plan);
        var libre = cuerpo(http.perform(get("/api/v1/" + ruta).header("Authorization", auth())).andExpect(status().isOk()).andReturn());
        assertEquals("CREADA", libre.path("estado").asText());
        assertTrue(libre.path("tecnicoId").isNull());
    }
}
