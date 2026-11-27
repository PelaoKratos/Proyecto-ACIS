package cl.acis.operaciones.seguridad;

import cl.acis.comun.modelo.Rol;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.seguridad.cliente.ClienteSesion;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class ClienteSesionTest {
    HttpServer servidor;
    ClienteSesion cliente;
    int estado=200;
    String cuerpo;
    AtomicReference<String> cabecera=new AtomicReference<>();
    @BeforeEach void preparar() throws Exception {
        cuerpo="{\"id\":\""+UUID.randomUUID()+"\",\"nombre\":\"Prueba\",\"correo\":\"p@example.test\",\"rol\":\"PLANIFICADOR\",\"activo\":true,\"version\":0}";
        servidor=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        servidor.createContext("/api/v1/auth/sesion", intercambio -> {
            cabecera.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            byte[] datos=cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado,datos.length);
            try(var salida=intercambio.getResponseBody()){salida.write(datos);}
        });
        servidor.start();
        cliente=new ClienteSesion("http://127.0.0.1:"+servidor.getAddress().getPort(),new ObjectMapper());
    }
    @AfterEach void terminar(){servidor.stop(0);}
    @Test void consultaIdentidadConBearerSinEnviarElRolDelCelular(){
        assertEquals(Rol.PLANIFICADOR,cliente.consultar("t".repeat(43)).rol());
        assertEquals("Bearer "+"t".repeat(43),cabecera.get());
    }
    @Test void sesionRechazadaDevuelve401(){estado=401; assertEquals(401,assertThrows(FalloApi.class,()->cliente.consultar("token")).estado());}
    @Test void errorDelServidorYRedireccionNoOtorganAcceso(){
        for(int codigo:new int[]{302,403,500,503}){estado=codigo; assertEquals(503,assertThrows(FalloApi.class,()->cliente.consultar("token")).estado());}
    }
    @Test void respuestaInvalidaNoOtorgaAcceso(){
        for(String datos:new String[]{"no es json","null","{}",cuerpo.replace("PLANIFICADOR","OTRO")}){
            cuerpo=datos; assertEquals(503,assertThrows(FalloApi.class,()->cliente.consultar("token")).estado());
        }
    }
    @Test void cuentaDesactivadaNoOtorgaAcceso(){cuerpo=cuerpo.replace("true","false");assertEquals(401,assertThrows(FalloApi.class,()->cliente.consultar("token")).estado());}
}
