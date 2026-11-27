package cl.acis.operaciones.cliente;

import cl.acis.comun.modelo.Rol;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.seguridad.cliente.ConsultaSesion;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClientesHttpTest {
    @Autowired MockMvc http;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @MockitoBean ConsultaSesion sesiones;
    private final String token = "t".repeat(43);
    private final UUID actor = UUID.randomUUID();
    private String autorizacion() { return "Bearer " + token; }
    private void rol(Rol rol) { when(sesiones.consultar(token)).thenReturn(new CuentaRemota(actor,"Prueba","prueba@example.test",rol,true,0)); }
    @BeforeEach void preparar() { jdbc.update("DELETE FROM clientes"); reset(sesiones); rol(Rol.PLANIFICADOR); }
    @AfterEach void limpiar() { jdbc.update("DELETE FROM clientes"); }
    private String crear(String nombre) throws Exception {
        return json.readTree(http.perform(post("/api/v1/clientes").header("Authorization",autorizacion()).contentType("application/json")
            .content(json.writeValueAsString(Map.of("nombre",nombre)))).andExpect(status().isCreated())
            .andExpect(header().exists("Location")).andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    @ParameterizedTest @EnumSource(Rol.class)
    void permisosSeCompruebanEnElServidor(Rol rol) throws Exception {
        rol(rol);
        http.perform(get("/api/v1/clientes").header("Authorization",autorizacion()))
            .andExpect(status().is(rol == Rol.ADMINISTRADOR || rol == Rol.PLANIFICADOR ? 200 : 403));
    }
    @Test void sinSesionNiCabeceraValidaNoSeConsultaUsuarios() throws Exception {
        http.perform(get("/api/v1/clientes")).andExpect(status().isUnauthorized());
        http.perform(get("/api/v1/clientes").header("Authorization","Bearer corto")).andExpect(status().isUnauthorized());
        verifyNoInteractions(sesiones);
    }
    @Test void dependenciaCaidaNoConcedePermisos() throws Exception {
        when(sesiones.consultar(token)).thenThrow(new FalloApi(503,"USUARIOS_NO_DISPONIBLE","No se pudo verificar la sesión."));
        http.perform(post("/api/v1/clientes").header("Authorization",autorizacion()).contentType("application/json").content("{\"nombre\":\"Nuevo\"}"))
            .andExpect(status().isServiceUnavailable());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM clientes",Integer.class));
    }
    @Test void tokenRevocadoSeRechazaSinUsarUnRolAnterior() throws Exception {
        http.perform(get("/api/v1/clientes").header("Authorization",autorizacion())).andExpect(status().isOk());
        when(sesiones.consultar(token)).thenThrow(new FalloApi(401,"SESION_INVALIDA","Inicia sesión nuevamente."));
        http.perform(get("/api/v1/clientes").header("Authorization",autorizacion())).andExpect(status().isUnauthorized());
        verify(sesiones,times(2)).consultar(token);
    }
    @Test void recorridoCrearConsultarEditarEliminar() throws Exception {
        String id=crear("  Cliente   remoto  ");
        http.perform(get("/api/v1/clientes/"+id).header("Authorization",autorizacion()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Cliente remoto")).andExpect(jsonPath("$.version").value(0));
        http.perform(put("/api/v1/clientes/"+id).header("Authorization",autorizacion()).contentType("application/json")
            .content("{\"nombre\":\"Cliente actualizado\",\"horasLlegada\":4,\"horasResolucion\":24,\"version\":0}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        http.perform(delete("/api/v1/clientes/"+id).param("version","1").header("Authorization",autorizacion())).andExpect(status().isNoContent());
        http.perform(get("/api/v1/clientes/"+id).header("Authorization",autorizacion())).andExpect(status().isNotFound());
    }
    @Test void nombreDuplicadoSeNormalizaSinDistinguirMayusculas() throws Exception {
        crear("Cliente UNO");
        http.perform(post("/api/v1/clientes").header("Authorization",autorizacion()).contentType("application/json").content("{\"nombre\":\" cliente  uno \"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.campos.nombre").exists());
    }
    @Test void validaNombreSlaYCamposNoPermitidos() throws Exception {
        for(String cuerpo: List.of("{\"nombre\":\" \"}","{\"nombre\":\"Cliente\",\"horasLlegada\":4}",
            "{\"nombre\":\"Cliente\",\"horasLlegada\":24,\"horasResolucion\":4}",
            "{\"nombre\":\"Cliente\",\"horasLlegada\":0,\"horasResolucion\":721}","{\"nombre\":\"Cliente\",\"usuarioId\":\"otro\"}")) {
            http.perform(post("/api/v1/clientes").header("Authorization",autorizacion()).contentType("application/json").content(cuerpo)).andExpect(status().isBadRequest());
        }
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM clientes",Integer.class));
    }
    @Test void versionAntiguaNoSobrescribeNiBorra() throws Exception {
        String id=crear("Cliente");
        jdbc.update("UPDATE clientes SET version=1 WHERE id=?",UUID.fromString(id));
        http.perform(put("/api/v1/clientes/"+id).header("Authorization",autorizacion()).contentType("application/json")
            .content("{\"nombre\":\"Antiguo\",\"version\":0}")).andExpect(status().isConflict());
        http.perform(delete("/api/v1/clientes/"+id).param("version","0").header("Authorization",autorizacion())).andExpect(status().isConflict());
        assertEquals("Cliente",jdbc.queryForObject("SELECT nombre FROM clientes WHERE id=?",String.class,UUID.fromString(id)));
    }
    @Test void parametrosInvalidosYVersionAusenteDevuelven400() throws Exception {
        String id=crear("Cliente");
        for(String ruta:List.of("/api/v1/clientes?pagina=-1","/api/v1/clientes?tamano=101","/api/v1/clientes/no-es-uuid"))
            http.perform(get(ruta).header("Authorization",autorizacion())).andExpect(status().isBadRequest());
        http.perform(delete("/api/v1/clientes/"+id).header("Authorization",autorizacion())).andExpect(status().isBadRequest());
        http.perform(delete("/api/v1/clientes/"+id).param("version","-1").header("Authorization",autorizacion())).andExpect(status().isBadRequest());
    }
    @Test void listadoTienePaginacionYOrdenEstable() throws Exception {
        crear("Antiguo"); String nuevo=crear("Nuevo");
        http.perform(get("/api/v1/clientes?pagina=0&tamano=1").header("Authorization",autorizacion()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.contenido[0].id").value(nuevo));
    }
    @Test void dosEdicionesDeLaMismaVersionNoSePisan() throws Exception {
        String id=crear("Cliente");
        ExecutorService hilos=Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> editar=() -> http.perform(put("/api/v1/clientes/"+id).header("Authorization",autorizacion()).contentType("application/json")
                .content("{\"nombre\":\"Editado\",\"version\":0}")).andReturn().getResponse().getStatus();
            var resultados=hilos.invokeAll(List.of(editar,editar)).stream().map(f -> { try {return f.get();} catch(Exception e){throw new RuntimeException(e);} }).sorted().toList();
            assertEquals(List.of(200,409),resultados);
        } finally { hilos.shutdownNow(); }
    }
}
