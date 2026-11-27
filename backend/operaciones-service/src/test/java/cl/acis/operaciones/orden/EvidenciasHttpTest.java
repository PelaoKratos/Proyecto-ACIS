package cl.acis.operaciones.orden;

import cl.acis.comun.modelo.Rol;
import cl.acis.operaciones.soporte.CatalogoApiTest;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EvidenciasHttpTest extends CatalogoApiTest {
    private String visita() throws Exception {
        var c = cliente("Cliente");
        put("clientes/" + c.path("id").asText() + "/cuenta", Map.of("usuarioId", cli, "version", 0), 200);
        String ruta = "/api/v1/ordenes/" + orden(equipo(local(c, "Local"), "Equipo"), tec).path("id").asText();
        actor(Rol.TECNICO, tec);
        put(ruta.substring(8) + "/respuesta", Map.of("aceptar", true, "version", 0), 200);
        put(ruta.substring(8) + "/visita", Map.of("version", 1), 200);
        return ruta;
    }
    private byte[] imagen(int ancho) throws Exception {
        var salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(ancho, 2, BufferedImage.TYPE_INT_RGB), "jpg", salida);
        return salida.toByteArray();
    }
    private void subir(String ruta, long version, byte[] datos, String tipo, int codigo) throws Exception {
        http.perform(post(ruta + "/evidencias").param("version", "" + version).header("Authorization", auth())
            .contentType(tipo).content(datos)).andExpect(status().is(codigo));
    }
    private long version(String ruta) throws Exception {
        return cuerpo(http.perform(get(ruta).header("Authorization", auth())).andExpect(status().isOk()).andReturn()).path("version").asLong();
    }

    @Test void fotosPrivadasSePublicanConElInformeYPermanecenAlCerrar() throws Exception {
        String ruta = visita(); byte[] foto = imagen(4);
        subir(ruta, 2, foto, "image/jpeg", 201);
        var lista = cuerpo(http.perform(get(ruta + "/evidencias").header("Authorization", auth())).andExpect(status().isOk()).andReturn());
        String descarga = ruta + "/evidencias/" + lista.get(0).path("id").asText();
        assertArrayEquals(foto, http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse().getContentAsByteArray());
        actor(Rol.CLIENTE, cli);
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isNotFound());
        actor(Rol.TECNICO, otroTec);
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isNotFound());
        actor(Rol.TECNICO, tec);
        put(ruta.substring(8) + "/informe", Map.of("diagnostico", "Revisión", "actividad", "Limpieza", "finalizar", true, "version", 3), 200);
        subir(ruta, 4, foto, "image/jpeg", 409);
        actor(Rol.CLIENTE, otroCli);
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isNotFound());
        actor(Rol.CLIENTE, cli);
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isOk());
        put(ruta.substring(8) + "/revision", Map.of("aprobar", true, "version", 4), 200);
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isOk());
        http.perform(get(descarga)).andExpect(status().isUnauthorized());
    }

    @Test void validarFormatoTamanoYVersionNoModificaElInforme() throws Exception {
        String ruta = visita(); byte[] foto = imagen(4);
        subir(ruta, 2, "no es foto".getBytes(), "image/jpeg", 400);
        subir(ruta, 2, foto, "image/png", 400);
        subir(ruta, 2, foto, "text/plain", 415);
        subir(ruta, 2, new byte[3145729], "image/jpeg", 413);
        subir(ruta, 2, imagen(2049), "image/jpeg", 400);
        assertEquals(2, version(ruta));
        subir(ruta, 2, foto, "image/jpeg", 201);
        subir(ruta, 2, foto, "image/jpeg", 409);
        assertEquals(3, version(ruta));
        actor(Rol.PLANIFICADOR, plan);
        subir(ruta, 3, foto, "image/jpeg", 403);
        actor(Rol.TECNICO, otroTec);
        subir(ruta, 3, foto, "image/jpeg", 404);
    }

    @Test void limiteYBorradoExigenVersionSinPerderOtrasFotografias() throws Exception {
        String ruta = visita(); byte[] foto = imagen(4);
        for (int i = 0; i < 6; i++) subir(ruta, 2 + i, foto, "image/jpeg", 201);
        subir(ruta, 8, foto, "image/jpeg", 409);
        assertEquals(8, version(ruta));
        var lista = cuerpo(http.perform(get(ruta + "/evidencias").header("Authorization", auth())).andReturn());
        String descarga = ruta + "/evidencias/" + lista.get(0).path("id").asText();
        http.perform(delete(descarga).param("version", "7").header("Authorization", auth())).andExpect(status().isConflict());
        http.perform(delete(ruta + "/evidencias/" + UUID.randomUUID()).param("version", "8").header("Authorization", auth())).andExpect(status().isNotFound());
        assertEquals(8, version(ruta));
        http.perform(delete(descarga).param("version", "8").header("Authorization", auth())).andExpect(status().isOk());
        http.perform(get(descarga).header("Authorization", auth())).andExpect(status().isNotFound());
        subir(ruta, 9, foto, "image/jpeg", 201);
    }
}
