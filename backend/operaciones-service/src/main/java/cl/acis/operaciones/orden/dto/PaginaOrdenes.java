package cl.acis.operaciones.orden.dto;
import cl.acis.operaciones.orden.modelo.Orden;
import java.util.List;
public record PaginaOrdenes(List<Orden> contenido,int pagina,int tamano,long total) { }
