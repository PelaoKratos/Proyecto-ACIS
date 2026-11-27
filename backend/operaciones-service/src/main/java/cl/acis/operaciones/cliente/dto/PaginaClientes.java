package cl.acis.operaciones.cliente.dto;

import cl.acis.operaciones.cliente.modelo.Cliente;
import java.util.List;

public record PaginaClientes(List<Cliente> contenido, int pagina, int tamano, long total) { }
