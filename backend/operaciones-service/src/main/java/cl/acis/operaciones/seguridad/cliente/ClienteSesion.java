package cl.acis.operaciones.seguridad.cliente;

import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.io.IOException;

@Component
public class ClienteSesion implements ConsultaSesion {
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final URI destino;
    private final ObjectMapper json;

    public ClienteSesion(@Value("${acis.usuarios.url}") String direccion, ObjectMapper json) {
        URI base = URI.create(direccion);
        if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme())) || base.getHost() == null ||
            base.getUserInfo() != null || base.getQuery() != null || base.getFragment() != null ||
            !(base.getPath().isEmpty() || base.getPath().equals("/")))
            throw new IllegalArgumentException("Configura la dirección del servicio de usuarios sin rutas ni credenciales.");
        this.destino = base.resolve("/api/v1/auth/sesion");
        this.json = json;
    }

    @Override
    public CuentaRemota consultar(String token) {
        try {
            var peticion = HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(3))
                .header("Authorization", "Bearer " + token).GET().build();
            var respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() == 401) throw new FalloApi(401, "SESION_INVALIDA", "Inicia sesión nuevamente.");
            if (respuesta.statusCode() != 200) throw noDisponible();
            CuentaRemota cuenta = json.readValue(respuesta.body(), CuentaRemota.class);
            if (cuenta == null || cuenta.id() == null || cuenta.rol() == null) throw noDisponible();
            if (!cuenta.activo()) throw new FalloApi(401, "SESION_INVALIDA", "Inicia sesión nuevamente.");
            return cuenta;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw noDisponible();
        } catch (IOException error) { throw noDisponible(); }
    }

    private FalloApi noDisponible() {
        return new FalloApi(503, "USUARIOS_NO_DISPONIBLE", "No se pudo verificar la sesión. Intenta nuevamente.");
    }
}
