package cl.acis.operaciones.orden.servicio;

import cl.acis.comun.modelo.*;
import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.catalogo.ReglasCatalogo;
import cl.acis.operaciones.cliente.repositorio.ClienteRepository;
import cl.acis.operaciones.orden.modelo.*;
import cl.acis.operaciones.orden.dto.*;
import cl.acis.operaciones.orden.repositorio.OrdenRepository;
import cl.acis.operaciones.seguridad.cliente.DirectorioRemoto;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.*;
import java.time.OffsetDateTime;

/** Ejecuta reglas del ciclo de órdenes y aplica autorización por rol y asignación. */
@Service
public class OrdenService {
    private final OrdenRepository ordenes;
    private final ClienteRepository clientes;
    private final DirectorioRemoto directorio;

    public OrdenService(OrdenRepository ordenes, ClienteRepository clientes, DirectorioRemoto directorio) {
        this.ordenes = ordenes;
        this.clientes = clientes;
        this.directorio = directorio;
    }

    /** Lista solo las órdenes visibles para la identidad autenticada y pagina el resultado. */
    @Transactional(readOnly = true)
    public PaginaOrdenes listar(CuentaRemota actor, int pagina, int tamano) {
        ReglasCatalogo.pagina(pagina, tamano);
        var lista = ordenes.listar(actor, pagina, tamano).stream().map(orden -> visible(orden, actor)).toList();
        return new PaginaOrdenes(lista, pagina, tamano, ordenes.total(actor));
    }

    /** Obtiene una orden si está dentro del ámbito de acceso de la cuenta solicitante. */
    @Transactional(readOnly = true)
    public Orden buscar(UUID id, CuentaRemota actor) {
        return ordenes.buscar(id, actor).map(orden -> visible(orden, actor))
            .orElseThrow(() -> new FalloApi(404, "ORDEN_NO_DISPONIBLE", "La orden no está disponible para tu cuenta."));
    }

    /** Oculta el borrador técnico al cliente mientras la orden continúa en visita. */
    private Orden visible(Orden orden, CuentaRemota actor) {
        if (actor.rol() == Rol.CLIENTE && orden.estado() == EstadoOrden.EN_VISITA) return orden.sinBorrador();
        return orden;
    }

    /** Restringe altas y cambios del catálogo a administrador o planificador. */
    private void gestor(CuentaRemota actor) {
        if (actor.rol() != Rol.ADMINISTRADOR && actor.rol() != Rol.PLANIFICADOR) throw new FalloApi(403, "ACCESO_DENEGADO", "No puedes modificar esta orden.");
    }

    /** Comprueba que quien actúa sea el técnico asignado a la orden. */
    private void tecnicoOId(CuentaRemota actor, UUID tecnicoId) {
        if (actor.rol() != Rol.TECNICO || tecnicoId == null || !actor.id().equals(tecnicoId)) {
            throw new FalloApi(403, "ACCESO_DENEGADO", "Solo el técnico asignado puede realizar esta acción.");
        }
    }

    /** Limita la revisión del informe al rol cliente. */
    private void clienteOId(CuentaRemota actor) {
        if (actor.rol() != Rol.CLIENTE) {
            throw new FalloApi(403, "ACCESO_DENEGADO", "Solo el cliente de la orden puede realizar esta revisión.");
        }
    }

    /** Aplica control optimista de versión y bloquea cambios después del inicio de visita. */
    private void editable(Orden o, long version) {
        if (o.version() != version) throw ReglasCatalogo.conflicto();
        if (o.estado() != EstadoOrden.CREADA && o.estado() != EstadoOrden.ASIGNADA) throw new FalloApi(409, "ESTADO_INVALIDO", "La visita ya comenzó. No se permite editar, reasignar o eliminar la orden.");
    }

    private CuentaReferencia tecnico(UUID id, String token) {
        if (id == null) return null;
        var cuenta = directorio.buscar(token, id);
        if (cuenta.rol() != Rol.TECNICO || !cuenta.activo()) throw new FalloApi(400, "TECNICO_INVALIDO", "Selecciona un técnico activo.", Map.of("tecnicoId", "La cuenta debe tener rol Técnico."));
        return cuenta;
    }

    /** Construye la orden con referencias vigentes de equipo, local y cliente. */
    private Orden datos(UUID id, UUID equipoId, String descripcion, OffsetDateTime fecha, TipoTrabajo tipo, Prioridad prioridad, Orden anterior, CuentaReferencia tecnico) {
        var equipo = ordenes.equipo(equipoId).orElseThrow(() -> new FalloApi(400, "EQUIPO_INVALIDO", "Selecciona un equipo disponible.", Map.of("equipoId", "Actualiza el catálogo.")));
        var cliente = clientes.bloquear(equipo.clienteId()).orElseThrow(() -> new FalloApi(409, "CLIENTE_CAMBIO", "El cliente ya no está disponible."));
        boolean mismo = anterior != null && anterior.equipoId().equals(equipoId);
        return new Orden(id, anterior == null ? "" : anterior.codigo(), equipoId, equipo.clienteId(), equipo.localId(), mismo ? anterior.clienteNombre() : cliente.nombre(),
            mismo ? anterior.localNombre() : equipo.localNombre(), mismo ? anterior.equipoNombre() : equipo.equipoNombre(), mismo ? anterior.direccion() : equipo.direccion(),
            mismo ? anterior.latitud() : equipo.latitud(), mismo ? anterior.longitud() : equipo.longitud(), descripcion.strip(), fecha, tipo, prioridad,
            anterior != null ? anterior.estado() : tecnico == null ? EstadoOrden.CREADA : EstadoOrden.ASIGNADA,
            anterior != null ? anterior.tecnicoId() : tecnico == null ? null : tecnico.id(), anterior != null ? anterior.tecnicoNombre() : tecnico == null ? null : tecnico.nombre(),
            mismo ? anterior.horasLlegada() : cliente.horasLlegada(), mismo ? anterior.horasResolucion() : cliente.horasResolucion(),
            anterior != null ? anterior.checkIn() : null, anterior != null ? anterior.ubicacionCheckIn() : null, anterior != null ? anterior.checkOut() : null,
            anterior != null ? anterior.diagnostico() : null, anterior != null ? anterior.actividad() : null, anterior != null ? anterior.materiales() : null,
            anterior != null ? anterior.observacionCliente() : null, anterior != null ? anterior.respuestaTecnico() : null, anterior != null ? anterior.fechaConformidad() : null, anterior != null ? anterior.fotoEvidencia() : null,
            anterior == null ? 0 : anterior.version());
    }

    /** Crea una orden para un gestor y valida que el técnico seleccionado siga activo. */
    @Transactional
    public Orden crear(CrearOrdenSolicitud d, CuentaRemota actor, String token) {
        gestor(actor); var tecnico = tecnico(d.tecnicoId(), token);
        UUID id = UUID.randomUUID(); var nueva = datos(id, d.equipoId(), d.descripcion(), d.fechaProgramada(), d.tipo(), d.prioridad(), null, tecnico);
        try { ordenes.crear(nueva); } catch (DataIntegrityViolationException error) { throw new FalloApi(409, "CATALOGO_CAMBIO", "El catálogo cambió. Actualiza e intenta nuevamente."); }
        return buscar(id, actor);
    }

    /** Modifica una orden aún editable y exige la versión que vio el cliente. */
    @Transactional
    public Orden editar(UUID id, EditarOrdenSolicitud d, CuentaRemota actor) {
        gestor(actor); var anterior = buscar(id, actor); editable(anterior, d.version());
        var nueva = datos(id, d.equipoId(), d.descripcion(), d.fechaProgramada(), d.tipo(), d.prioridad(), anterior, null);
        try { if (!ordenes.editar(nueva, d.version())) throw ReglasCatalogo.conflicto(); }
        catch (DataIntegrityViolationException error) { throw new FalloApi(409, "CATALOGO_CAMBIO", "El catálogo cambió. Actualiza e intenta nuevamente."); }
        return buscar(id, actor);
    }

    /** Asigna o reasigna la orden, verificando rol, estado y versión actual. */
    @Transactional
    public Orden asignar(UUID id, AsignacionSolicitud d, CuentaRemota actor, String token) {
        gestor(actor); var anterior = buscar(id, actor); editable(anterior, d.version());
        var tecnico = tecnico(d.tecnicoId(), token);
        if (Objects.equals(anterior.tecnicoId(), d.tecnicoId())) return anterior;
        if (!ordenes.asignar(id, d.tecnicoId(), tecnico == null ? null : tecnico.nombre(), d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    /** Registra la aceptación o postergación solicitada por el técnico asignado. */
    @Transactional
    public Orden responderTecnico(UUID id, RespuestaTecnicoSolicitud d, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        tecnicoOId(actor, anterior.tecnicoId());
        if (d.aceptar() && d.fechaProgramada() != null) {
            throw new FalloApi(400, "FECHA_NO_PERMITIDA", "Usa Postergar para cambiar la fecha.");
        }
        if (!d.aceptar() && (d.fechaProgramada() == null || !d.fechaProgramada().isAfter(anterior.fechaProgramada())
            || !d.fechaProgramada().isAfter(OffsetDateTime.now()))) {
            throw new FalloApi(400, "FECHA_INVALIDA", "Elige una fecha futura posterior a la programada.",
                Map.of("fechaProgramada", "Selecciona una fecha posterior."));
        }
        if (!ordenes.responderTecnico(id, d.aceptar(), d.fechaProgramada(), d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    @Transactional
    public void rechazar(UUID id, long version, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        tecnicoOId(actor, anterior.tecnicoId());
        if (!ordenes.rechazar(id, actor.id(), version)) throw ReglasCatalogo.conflicto();
    }

    /** Registra la llegada del técnico y el comienzo de la visita. */
    @Transactional
    public Orden iniciarVisita(UUID id, VisitaSolicitud d, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        tecnicoOId(actor, anterior.tecnicoId());
        OffsetDateTime checkIn = OffsetDateTime.now();
        if (!ordenes.iniciarVisita(id, checkIn, ubicacion(d), d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    private String ubicacion(VisitaSolicitud datos) {
        Double lat = datos.latitud();
        Double lon = datos.longitud();
        if (lat == null && lon == null && (datos.ubicacionCheckIn() == null || datos.ubicacionCheckIn().isBlank())) return null;
        if (lat == null && lon == null) {
            String[] partes = datos.ubicacionCheckIn().split(",", -1);
            if (partes.length == 2) {
                try { lat = Double.valueOf(partes[0].strip()); lon = Double.valueOf(partes[1].strip()); }
                catch (NumberFormatException error) { lat = null; }
            }
        }
        if (lat == null || lon == null || !Double.isFinite(lat) || !Double.isFinite(lon)
            || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
            throw new FalloApi(400, "UBICACION_INVALIDA", "Usa coordenadas válidas o registra la llegada sin ubicación.");
        }
        return lat + ", " + lon;
    }

    private boolean vacio(String valor) { return valor == null || valor.isBlank(); }

    /** Guarda un borrador o finaliza el informe según el estado de la solicitud. */
    @Transactional
    public Orden guardarInforme(UUID id, InformeSolicitud d, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        tecnicoOId(actor, anterior.tecnicoId());
        if (d.finalizar() && (vacio(d.diagnostico()) || vacio(d.actividad()))) {
            Map<String, String> campos = new HashMap<>();
            if (vacio(d.diagnostico())) campos.put("diagnostico", "Ingresa el diagnóstico.");
            if (vacio(d.actividad())) campos.put("actividad", "Describe la actividad realizada.");
            throw new FalloApi(400, "INFORME_INCOMPLETO", "Completa el informe antes de enviarlo.", campos);
        }
        if (!vacio(d.fotoEvidencia())) {
            throw new FalloApi(400, "EVIDENCIA_NO_ADMITIDA", "Adjunta las fotografías desde la sección de fotografías de la visita.");
        }
        OffsetDateTime checkOut = d.finalizar() ? OffsetDateTime.now() : null;
        if (!ordenes.guardarInforme(id, d.diagnostico(), d.actividad(), d.materiales(), anterior.fotoEvidencia(), checkOut, d.finalizar(), d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    /** Aprueba y cierra la orden, o la devuelve al técnico con una observación. */
    @Transactional
    public Orden revisarCliente(UUID id, RevisionClienteSolicitud d, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        clienteOId(actor);
        if (!d.aprobar() && vacio(d.observacion())) {
            throw new FalloApi(400, "OBSERVACION_REQUERIDA", "Escribe una observación para el técnico.",
                Map.of("observacion", "Explica qué necesita revisión."));
        }
        OffsetDateTime fechaConformidad = d.aprobar() ? OffsetDateTime.now() : null;
        if (!ordenes.revisarCliente(id, d.aprobar(), d.observacion() == null ? null : d.observacion().strip(), fechaConformidad, d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    @Transactional
    public Orden subsanacionTecnico(UUID id, SubsanacionSolicitud d, CuentaRemota actor) {
        var anterior = buscar(id, actor);
        tecnicoOId(actor, anterior.tecnicoId());
        if (!ordenes.subsanacionTecnico(id, d.respuesta(), d.version())) throw ReglasCatalogo.conflicto();
        return buscar(id, actor);
    }

    @Transactional
    public void eliminar(UUID id, long version, CuentaRemota actor) {
        gestor(actor); ReglasCatalogo.version(version); editable(buscar(id, actor), version);
        if (!ordenes.eliminar(id, version)) throw ReglasCatalogo.conflicto();
    }
}
