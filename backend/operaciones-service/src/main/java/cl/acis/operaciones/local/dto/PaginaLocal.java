package cl.acis.operaciones.local.dto;
import cl.acis.operaciones.local.modelo.Local;
import java.util.List;
public record PaginaLocal(List<Local> contenido,int pagina,int tamano,long total) { }
