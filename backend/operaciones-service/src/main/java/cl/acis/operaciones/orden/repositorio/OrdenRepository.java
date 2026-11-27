package cl.acis.operaciones.orden.repositorio;

import cl.acis.comun.modelo.Rol;
import cl.acis.operaciones.seguridad.modelo.CuentaRemota;
import cl.acis.operaciones.orden.modelo.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.time.OffsetDateTime;

@Repository
public class OrdenRepository {
    private final JdbcTemplate jdbc;
    private final RowMapper<Orden> fila = (rs, n) -> new Orden(
        rs.getObject("id", UUID.class), "OT-" + rs.getLong("numero"),
        rs.getObject("equipo_id", UUID.class), rs.getObject("cliente_id", UUID.class), rs.getObject("local_id", UUID.class),
        rs.getString("cliente_nombre"), rs.getString("local_nombre"), rs.getString("equipo_nombre"), rs.getString("direccion"),
        rs.getObject("latitud", Double.class), rs.getObject("longitud", Double.class), rs.getString("descripcion"), rs.getObject("fecha_programada", OffsetDateTime.class),
        TipoTrabajo.valueOf(rs.getString("tipo")), Prioridad.valueOf(rs.getString("prioridad")), EstadoOrden.valueOf(rs.getString("estado")),
        rs.getObject("tecnico_id", UUID.class), rs.getString("tecnico_nombre"), rs.getObject("horas_llegada", Integer.class), rs.getObject("horas_resolucion", Integer.class),
        rs.getObject("check_in", OffsetDateTime.class), rs.getString("ubicacion_check_in"), rs.getObject("check_out", OffsetDateTime.class),
        rs.getString("diagnostico"), rs.getString("actividad"), rs.getString("materiales"),
        rs.getString("observacion_cliente"), rs.getString("respuesta_tecnico"), rs.getObject("fecha_conformidad", OffsetDateTime.class),
        rs.getString("foto_evidencia"),
        rs.getLong("version")
    );

    public OrdenRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private String filtro(CuentaRemota actor) {
        return actor.rol() == Rol.TECNICO ? " AND o.tecnico_id=?" : actor.rol() == Rol.CLIENTE ? " AND c.usuario_id=?" : "";
    }

    private List<Object> parametros(CuentaRemota actor) {
        var p = new ArrayList<Object>();
        if (actor.rol() == Rol.TECNICO || actor.rol() == Rol.CLIENTE) p.add(actor.id());
        return p;
    }

    public Optional<Orden> buscar(UUID id, CuentaRemota actor) {
        var p = new ArrayList<Object>(); p.add(id); p.addAll(parametros(actor));
        return jdbc.query("SELECT o.* FROM ordenes o JOIN clientes c ON c.id=o.cliente_id WHERE o.id=?" + filtro(actor), fila, p.toArray()).stream().findFirst();
    }

    public List<Orden> listar(CuentaRemota actor, int pagina, int tamano) {
        var p = parametros(actor); p.add(tamano); p.add((long) pagina * tamano);
        return jdbc.query("SELECT o.* FROM ordenes o JOIN clientes c ON c.id=o.cliente_id WHERE 1=1" + filtro(actor) + " ORDER BY o.creado_en DESC,o.numero DESC LIMIT ? OFFSET ?", fila, p.toArray());
    }

    public long total(CuentaRemota actor) {
        return jdbc.queryForObject("SELECT count(*) FROM ordenes o JOIN clientes c ON c.id=o.cliente_id WHERE 1=1" + filtro(actor), Long.class, parametros(actor).toArray());
    }

    public Optional<EquipoOrden> equipo(UUID id) {
        return jdbc.query("SELECT e.id equipo_id,l.id local_id,l.cliente_id,l.nombre local_nombre,e.nombre equipo_nombre,l.direccion,l.latitud,l.longitud FROM equipos e JOIN locales l ON l.id=e.local_id WHERE e.id=?",
            (rs, n) -> new EquipoOrden(rs.getObject("equipo_id", UUID.class), rs.getObject("local_id", UUID.class), rs.getObject("cliente_id", UUID.class), rs.getString("local_nombre"), rs.getString("equipo_nombre"), rs.getString("direccion"), rs.getObject("latitud", Double.class), rs.getObject("longitud", Double.class)), id).stream().findFirst();
    }

    public void crear(Orden o) {
        jdbc.update("INSERT INTO ordenes (id,equipo_id,cliente_id,local_id,cliente_nombre,local_nombre,equipo_nombre,direccion,latitud,longitud,descripcion,fecha_programada,tipo,prioridad,estado,tecnico_id,tecnico_nombre,horas_llegada,horas_resolucion) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            o.id(), o.equipoId(), o.clienteId(), o.localId(), o.clienteNombre(), o.localNombre(), o.equipoNombre(), o.direccion(), o.latitud(), o.longitud(), o.descripcion(), o.fechaProgramada(), o.tipo().name(), o.prioridad().name(), o.estado().name(), o.tecnicoId(), o.tecnicoNombre(), o.horasLlegada(), o.horasResolucion());
    }

    public boolean editar(Orden o, long version) {
        return jdbc.update("UPDATE ordenes SET equipo_id=?,cliente_id=?,local_id=?,cliente_nombre=?,local_nombre=?,equipo_nombre=?,direccion=?,latitud=?,longitud=?,descripcion=?,fecha_programada=?,tipo=?,prioridad=?,horas_llegada=?,horas_resolucion=?,version=version+1 WHERE id=? AND version=? AND estado IN ('CREADA','ASIGNADA')",
            o.equipoId(), o.clienteId(), o.localId(), o.clienteNombre(), o.localNombre(), o.equipoNombre(), o.direccion(), o.latitud(), o.longitud(), o.descripcion(), o.fechaProgramada(), o.tipo().name(), o.prioridad().name(), o.horasLlegada(), o.horasResolucion(), o.id(), version) == 1;
    }

    public boolean asignar(UUID id, UUID tecnico, String nombre, long version) {
        return jdbc.update("UPDATE ordenes SET tecnico_id=?,tecnico_nombre=?,estado=?,version=version+1 WHERE id=? AND version=? AND estado IN ('CREADA','ASIGNADA')",
            tecnico, nombre, tecnico == null ? "CREADA" : "ASIGNADA", id, version) == 1;
    }

    public boolean responderTecnico(UUID id, boolean aceptar, OffsetDateTime fecha, long version) {
        if (aceptar) {
            return jdbc.update("UPDATE ordenes SET estado='ACEPTADA', version=version+1 WHERE id=? AND version=? AND estado='ASIGNADA'", id, version) == 1;
        } else {
            return jdbc.update("UPDATE ordenes SET estado='ASIGNADA', fecha_programada=?, version=version+1 WHERE id=? AND version=? AND estado IN ('ASIGNADA','ACEPTADA')", fecha, id, version) == 1;
        }
    }

    public boolean rechazar(UUID id, UUID tecnico, long version) {
        return jdbc.update("UPDATE ordenes SET estado='CREADA', tecnico_id=NULL, tecnico_nombre=NULL, version=version+1 "
            + "WHERE id=? AND tecnico_id=? AND version=? AND estado='ASIGNADA'", id, tecnico, version) == 1;
    }

    public boolean iniciarVisita(UUID id, OffsetDateTime checkIn, String ubicacion, long version) {
        return jdbc.update("UPDATE ordenes SET estado='EN_VISITA', check_in=?, ubicacion_check_in=?, version=version+1 WHERE id=? AND version=? AND estado='ACEPTADA'",
            checkIn, ubicacion, id, version) == 1;
    }

    public boolean guardarInforme(UUID id, String diagnostico, String actividad, String materiales, String fotoEvidencia, OffsetDateTime checkOut, boolean finalizar, long version) {
        if (finalizar) {
            return jdbc.update("UPDATE ordenes SET estado='PENDIENTE_CONFORMIDAD', diagnostico=?, actividad=?, materiales=?, foto_evidencia=?, check_out=?, version=version+1 WHERE id=? AND version=? AND estado='EN_VISITA'",
                diagnostico, actividad, materiales, fotoEvidencia, checkOut, id, version) == 1;
        } else {
            return jdbc.update("UPDATE ordenes SET diagnostico=?, actividad=?, materiales=?, foto_evidencia=?, version=version+1 WHERE id=? AND version=? AND estado='EN_VISITA'",
                diagnostico, actividad, materiales, fotoEvidencia, id, version) == 1;
        }
    }

    public boolean revisarCliente(UUID id, boolean aprobar, String observacion, OffsetDateTime fechaConformidad, long version) {
        if (aprobar) {
            return jdbc.update("UPDATE ordenes SET estado='CERRADA', fecha_conformidad=?, version=version+1 WHERE id=? AND version=? AND estado='PENDIENTE_CONFORMIDAD'",
                fechaConformidad, id, version) == 1;
        } else {
            return jdbc.update("UPDATE ordenes SET estado='OBSERVADA', observacion_cliente=?, respuesta_tecnico=NULL, version=version+1 WHERE id=? AND version=? AND estado='PENDIENTE_CONFORMIDAD'",
                observacion, id, version) == 1;
        }
    }

    public boolean subsanacionTecnico(UUID id, String respuesta, long version) {
        return jdbc.update("UPDATE ordenes SET estado='PENDIENTE_CONFORMIDAD', respuesta_tecnico=?, version=version+1 WHERE id=? AND version=? AND estado='OBSERVADA'",
            respuesta, id, version) == 1;
    }

    public boolean eliminar(UUID id, long version) {
        return jdbc.update("DELETE FROM ordenes WHERE id=? AND version=? AND estado IN ('CREADA','ASIGNADA')", id, version) == 1;
    }
}
