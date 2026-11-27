package cl.acis.operaciones.seguridad.cliente;

import cl.acis.comun.modelo.*;
import cl.acis.comun.web.FalloApi;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.io.IOException;
import java.util.UUID;

@Component
public class ClienteDirectorio implements DirectorioRemoto {
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final URI base;
    private final ObjectMapper json;
    public ClienteDirectorio(@Value("${acis.usuarios.url}") String base,ObjectMapper json) { this.base=URI.create(base);this.json=json; }
    private <T> T consultar(String token,String ruta,Class<T> tipo) {
        try {
            var respuesta=http.send(HttpRequest.newBuilder(base.resolve(ruta)).timeout(Duration.ofSeconds(3)).header("Authorization","Bearer "+token).GET().build(),HttpResponse.BodyHandlers.ofString());
            if(respuesta.statusCode()==401) throw new FalloApi(401,"SESION_INVALIDA","Inicia sesión nuevamente.");
            if(respuesta.statusCode()==404) throw new FalloApi(400,"CUENTA_NO_DISPONIBLE","La cuenta elegida ya no está disponible.");
            if(respuesta.statusCode()==403) throw new FalloApi(403,"ACCESO_DENEGADO","No tienes permiso para consultar el directorio.");
            if(respuesta.statusCode()!=200) throw noDisponible();
            T valor=json.readValue(respuesta.body(),tipo);
            if(valor==null) throw noDisponible();
            return valor;
        } catch(InterruptedException error) { Thread.currentThread().interrupt(); throw noDisponible(); }
        catch(IOException error) { throw noDisponible(); }
    }
    public CuentaReferencia buscar(String token,UUID id) {
        var cuenta=consultar(token,"/api/v1/directorio/"+id,CuentaReferencia.class);
        if(!id.equals(cuenta.id()) || !cuenta.activo() || cuenta.rol()==null) throw noDisponible();
        return cuenta;
    }
    public PaginaDirectorio listar(String token,Rol rol,int pagina) {
        if(rol!=Rol.CLIENTE && rol!=Rol.TECNICO || pagina<0) throw new FalloApi(400,"DIRECTORIO_INVALIDO","Revisa el rol y la página.");
        var resultado=consultar(token,"/api/v1/directorio?rol="+rol.name()+"&pagina="+pagina+"&tamano=100",PaginaDirectorio.class);
        if(resultado.contenido()==null || resultado.contenido().stream().anyMatch(c -> c==null || c.id()==null || !c.activo() || c.rol()!=rol)) throw noDisponible();
        return resultado;
    }
    private FalloApi noDisponible() { return new FalloApi(503,"DIRECTORIO_NO_DISPONIBLE","No se pudieron comprobar las cuentas. Intenta nuevamente."); }
}
