package cl.acis.operaciones.cliente.modelo;

import java.util.UUID;

public record Cliente(UUID id, String nombre, Integer horasLlegada, Integer horasResolucion, long version, UUID usuarioId) { }
