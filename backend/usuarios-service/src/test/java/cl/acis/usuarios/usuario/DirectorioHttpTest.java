package cl.acis.usuarios.usuario;

import cl.acis.comun.modelo.Rol;
import cl.acis.usuarios.soporte.ApiUsuariosTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

class DirectorioHttpTest extends ApiUsuariosTest {
    @ParameterizedTest @EnumSource(Rol.class)
    void soloGestoresConsultanElDirectorio(Rol rol) throws Exception {
        String token=acceso(cuentaConRol(rol,"actor@example.test"));
        mvc.perform(get("/api/v1/directorio?rol=TECNICO").header("Authorization",token))
            .andExpect(status().is(rol==Rol.ADMINISTRADOR || rol==Rol.PLANIFICADOR?200:403));
    }
    @Test void listaSoloCuentasActivasDelRolSolicitadoSinSecretos() throws Exception {
        String actor=acceso(cuentaConRol(Rol.PLANIFICADOR,"plan@example.test"));
        var activo=cuentaConRol(Rol.TECNICO,"activo@example.test").path("usuario");
        var inactivo=cuentaConRol(Rol.TECNICO,"inactivo@example.test").path("usuario");
        jdbc.update("UPDATE usuarios SET activo=false WHERE id=?",UUID.fromString(inactivo.path("id").asText()));
        registrar("cliente@example.test");
        var respuesta=mvc.perform(get("/api/v1/directorio?rol=TECNICO&tamano=1").header("Authorization",actor))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.contenido[0].id").value(activo.path("id").asText())).andReturn();
        String texto=respuesta.getResponse().getContentAsString();
        assertFalse(texto.contains("hashClave")); assertFalse(texto.contains("tokenAcceso")); assertFalse(texto.contains("password_hash"));
        mvc.perform(get("/api/v1/directorio/"+inactivo.path("id").asText()).header("Authorization",actor)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/usuarios").header("Authorization",actor)).andExpect(status().isForbidden());
    }
    @Test void noPermiteConsultarAdministradoresNiPaginasInvalidas() throws Exception {
        var sesion=cuentaConRol(Rol.ADMINISTRADOR,"admin@example.test"); String token=acceso(sesion);
        for(String ruta:new String[]{"/api/v1/directorio?rol=ADMINISTRADOR","/api/v1/directorio?rol=CLIENTE&pagina=-1","/api/v1/directorio?rol=CLIENTE&tamano=101","/api/v1/directorio"})
            mvc.perform(get(ruta).header("Authorization",token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/directorio/"+sesion.path("usuario").path("id").asText()).header("Authorization",token)).andExpect(status().isNotFound());
    }
}
