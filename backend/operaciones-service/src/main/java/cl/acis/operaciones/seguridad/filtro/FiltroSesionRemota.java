package cl.acis.operaciones.seguridad.filtro;

import cl.acis.comun.web.FalloApi;
import cl.acis.comun.web.RespuestaSeguridad;
import cl.acis.operaciones.seguridad.cliente.ConsultaSesion;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

/** Consulta la sesión en usuarios-service y establece el principal autenticado para la API. */
public class FiltroSesionRemota extends OncePerRequestFilter {
    private final ConsultaSesion sesiones;
    private final ObjectMapper json;
    public FiltroSesionRemota(ConsultaSesion sesiones, ObjectMapper json) { this.sesiones = sesiones; this.json = json; }

    /** Rechaza tokens mal formados y asigna al contexto el usuario y rol verificados. */
    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain cadena) throws ServletException, IOException {
        String cabecera = req.getHeader("Authorization");
        if (cabecera != null) {
            if (!cabecera.matches("Bearer [A-Za-z0-9_-]{43}")) {
                RespuestaSeguridad.escribir(json, req, res, 401, "SESION_INVALIDA", "Inicia sesión nuevamente.");
                return;
            }
            try {
                var cuenta = sesiones.consultar(cabecera.substring(7));
                var contexto = SecurityContextHolder.createEmptyContext();
                contexto.setAuthentication(new UsernamePasswordAuthenticationToken(cuenta, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + cuenta.rol().name()))));
                SecurityContextHolder.setContext(contexto);
            } catch (FalloApi error) {
                RespuestaSeguridad.escribir(json, req, res, error.estado(), error.codigo(), error.getMessage());
                return;
            }
        }
        cadena.doFilter(req, res);
    }
}
