package cl.acis.operaciones.equipo.dto;
import cl.acis.operaciones.equipo.modelo.Equipo;
import java.util.List;
public record PaginaEquipo(List<Equipo> contenido,int pagina,int tamano,long total) { }
