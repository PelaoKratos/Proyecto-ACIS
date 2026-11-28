package cl.acis.operaciones.seguridad.configuracion;

import cl.acis.comun.web.RespuestaSeguridad;
import cl.acis.operaciones.seguridad.cliente.ConsultaSesion;
import cl.acis.operaciones.seguridad.filtro.FiltroSesionRemota;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** Restringe las rutas de operaciones y conecta la verificación con usuarios-service. */
@Configuration
public class SeguridadOperaciones {
    /** Desactiva sesiones de servidor y exige identidad/rol válidos para cada ruta protegida. */
    @Bean
    SecurityFilterChain filtrosOperaciones(HttpSecurity http, ConsultaSesion sesiones, ObjectMapper json) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(reglas -> reglas
                .requestMatchers(HttpMethod.GET, "/api/v1/estado", "/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/api/v1/clientes", "/api/v1/clientes/**").hasAnyRole("ADMINISTRADOR", "PLANIFICADOR")
                .requestMatchers("/api/v1/locales", "/api/v1/locales/**", "/api/v1/equipos", "/api/v1/equipos/**", "/api/v1/directorio").hasAnyRole("ADMINISTRADOR", "PLANIFICADOR")
                .requestMatchers(HttpMethod.GET, "/api/v1/ordenes", "/api/v1/ordenes/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/ordenes/*/evidencias").hasRole("TECNICO")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/ordenes/*/evidencias/*").hasRole("TECNICO")
                .requestMatchers(HttpMethod.PUT, "/api/v1/ordenes/*/rechazo", "/api/v1/ordenes/*/respuesta", "/api/v1/ordenes/*/visita", "/api/v1/ordenes/*/informe", "/api/v1/ordenes/*/subsanacion").hasRole("TECNICO")
                .requestMatchers(HttpMethod.PUT, "/api/v1/ordenes/*/revision").hasRole("CLIENTE")
                .requestMatchers("/api/v1/ordenes", "/api/v1/ordenes/**").hasAnyRole("ADMINISTRADOR", "PLANIFICADOR")
                .anyRequest().denyAll())
            .exceptionHandling(errores -> errores
                .authenticationEntryPoint((req, res, e) -> RespuestaSeguridad.escribir(json, req, res, 401, "SESION_REQUERIDA", "Inicia sesión para continuar."))
                .accessDeniedHandler((req, res, e) -> RespuestaSeguridad.escribir(json, req, res, 403, "ACCESO_DENEGADO", "No tienes permiso para esta acción.")))
            .addFilterBefore(new FiltroSesionRemota(sesiones, json), UsernamePasswordAuthenticationFilter.class).build();
    }
}
