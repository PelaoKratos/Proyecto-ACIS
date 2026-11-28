package cl.acis.usuarios.autenticacion.controlador;

import cl.acis.usuarios.autenticacion.dto.*;
import cl.acis.usuarios.autenticacion.servicio.AutenticacionService;
import cl.acis.usuarios.autenticacion.servicio.RecuperacionService;
import cl.acis.usuarios.seguridad.modelo.Identidad;
import cl.acis.usuarios.usuario.dto.UsuarioRespuesta;
import cl.acis.usuarios.usuario.servicio.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Expone los endpoints de registro, acceso, sesión y recuperación de contraseña. */
@RestController
@RequestMapping("/api/v1/auth")
public class AutenticacionController {
    private final AutenticacionService acceso;
    private final RecuperacionService recuperacion;
    private final UsuarioService usuarios;
    public AutenticacionController(AutenticacionService acceso, RecuperacionService recuperacion, UsuarioService usuarios) {
        this.acceso = acceso; this.recuperacion = recuperacion; this.usuarios = usuarios;
    }
    /** Registra una cuenta con el rol público inicial de cliente. */
    @PostMapping("/registro")
    public ResponseEntity<UsuarioRespuesta> registrar(@Valid @RequestBody RegistroSolicitud datos) {
        return ResponseEntity.status(201).body(acceso.registrar(datos));
    }
    /** Valida credenciales y devuelve tokens de acceso y renovación. */
    @PostMapping("/login")
    public TokensRespuesta login(@Valid @RequestBody LoginSolicitud datos) { return acceso.login(datos); }
    /** Renueva la sesión utilizando el token de renovación recibido. */
    @PostMapping("/renovar")
    public TokensRespuesta renovar(@Valid @RequestBody RenovacionSolicitud datos) { return acceso.renovar(datos.tokenRenovacion()); }
    /** Revoca la sesión que el filtro ya autenticó. */
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrar(@AuthenticationPrincipal Identidad identidad) {
        acceso.cerrar(identidad.sesionId());
        return ResponseEntity.noContent().build();
    }
    /** Devuelve el perfil asociado a la identidad autenticada. */
    @GetMapping("/sesion")
    public UsuarioRespuesta sesion(@AuthenticationPrincipal Identidad identidad) { return usuarios.perfil(identidad.usuarioId()); }
    /** Solicita el código de recuperación sin revelar si el correo existe. */
    @PostMapping("/recuperacion")
    public MensajeRespuesta recuperar(@Valid @RequestBody RecuperacionSolicitud datos) {
        recuperacion.solicitar(datos.correo());
        return new MensajeRespuesta("Si la cuenta está registrada y activa, recibirás un código de recuperación.");
    }
    /** Consume el código recibido y establece la nueva contraseña. */
    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(@Valid @RequestBody RestablecerSolicitud datos) {
        recuperacion.restablecer(datos.token(), datos.clave());
        return ResponseEntity.noContent().build();
    }
}
