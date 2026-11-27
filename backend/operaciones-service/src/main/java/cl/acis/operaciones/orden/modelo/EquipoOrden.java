package cl.acis.operaciones.orden.modelo;
import java.util.UUID;
public record EquipoOrden(UUID equipoId,UUID localId,UUID clienteId,String localNombre,String equipoNombre,
    String direccion,Double latitud,Double longitud) { }
