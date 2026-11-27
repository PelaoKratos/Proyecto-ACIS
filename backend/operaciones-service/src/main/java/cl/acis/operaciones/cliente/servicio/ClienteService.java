package cl.acis.operaciones.cliente.servicio;

import cl.acis.comun.web.FalloApi;
import cl.acis.operaciones.cliente.dto.*;
import cl.acis.operaciones.cliente.modelo.Cliente;
import cl.acis.operaciones.cliente.repositorio.ClienteRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.text.Normalizer;
import java.util.*;

@Service
public class ClienteService {
    private final ClienteRepository clientes;
    public ClienteService(ClienteRepository clientes) { this.clientes = clientes; }
    @Transactional(readOnly = true)
    public Cliente buscar(UUID id) { return clientes.buscar(id).orElseThrow(() -> new FalloApi(404, "CLIENTE_NO_EXISTE", "El cliente ya no está disponible.")); }
    @Transactional(readOnly = true)
    public PaginaClientes listar(int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > 100) throw new FalloApi(400, "PAGINA_INVALIDA", "Usa una página desde cero y un tamaño entre 1 y 100.");
        return new PaginaClientes(clientes.listar(pagina, tamano), pagina, tamano, clientes.total());
    }
    @Transactional
    public Cliente crear(ClienteSolicitud datos) {
        validar(datos.horasLlegada(), datos.horasResolucion());
        String nombre = limpiar(datos.nombre());
        UUID id = UUID.randomUUID();
        try { clientes.crear(id, nombre, nombre.toLowerCase(Locale.ROOT), datos.horasLlegada(), datos.horasResolucion()); }
        catch (DuplicateKeyException error) { throw duplicado(); }
        return buscar(id);
    }
    @Transactional
    public Cliente editar(UUID id, EditarClienteSolicitud datos) {
        validar(datos.horasLlegada(), datos.horasResolucion());
        String nombre = limpiar(datos.nombre());
        try {
            if (!clientes.editar(id, nombre, nombre.toLowerCase(Locale.ROOT), datos.horasLlegada(), datos.horasResolucion(), datos.version())) conflicto(id);
        } catch (DuplicateKeyException error) { throw duplicado(); }
        return buscar(id);
    }
    @Transactional
    public void eliminar(UUID id, long version) {
        if (version < 0) throw new FalloApi(400, "VERSION_INVALIDA", "La versión debe ser cero o mayor.");
        try { if (!clientes.eliminar(id, version)) conflicto(id); }
        catch (DataIntegrityViolationException error) { throw new FalloApi(409, "CLIENTE_CON_RELACIONES", "El cliente tiene registros asociados y no se puede eliminar."); }
    }
    private void conflicto(UUID id) {
        buscar(id);
        throw new FalloApi(409, "VERSION_ANTIGUA", "El cliente cambió. Actualiza la lista antes de volver a editar o eliminar.");
    }
    private FalloApi duplicado() {
        return new FalloApi(409, "CLIENTE_DUPLICADO", "Ya existe un cliente con ese nombre.", Map.of("nombre", "Usa otro nombre o edita el cliente existente."));
    }
    private String limpiar(String nombre) {
        String limpio = Normalizer.normalize(nombre, Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+", " ");
        if (limpio.isBlank() || limpio.length() > 120) throw new FalloApi(400, "DATOS_INVALIDOS", "Revisa el nombre.", Map.of("nombre", "Usa entre 1 y 120 caracteres."));
        return limpio;
    }
    private void validar(Integer llegada, Integer resolucion) {
        if (llegada == null && resolucion == null) return;
        Map<String, String> errores = new HashMap<>();
        if (llegada == null || llegada < 1 || llegada > 720) errores.put("horasLlegada", "Ingresa entre 1 y 720 horas.");
        if (resolucion == null || resolucion < 1 || resolucion > 720) errores.put("horasResolucion", "Ingresa entre 1 y 720 horas.");
        if (errores.isEmpty() && resolucion < llegada) errores.put("horasResolucion", "Debe ser igual o mayor al plazo de llegada.");
        if (!errores.isEmpty()) throw new FalloApi(400, "SLA_INVALIDO", "Completa ambos plazos o deja ambos vacíos.", errores);
    }
}
