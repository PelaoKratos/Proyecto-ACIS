package cl.acis.comun.modelo;

import java.util.List;

public record PaginaDirectorio(List<CuentaReferencia> contenido, int pagina, int tamano, long total) { }
