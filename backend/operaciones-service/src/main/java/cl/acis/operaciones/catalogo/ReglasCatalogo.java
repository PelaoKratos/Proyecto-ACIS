package cl.acis.operaciones.catalogo;

import cl.acis.comun.web.FalloApi;
import java.text.Normalizer;
import java.util.*;

public final class ReglasCatalogo {
    private ReglasCatalogo() { }
    public static String nombre(String valor) {
        String limpio=Normalizer.normalize(valor,Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+"," ");
        if(limpio.isBlank() || limpio.length()>120 || limpio.toLowerCase(Locale.ROOT).length()>240)
            throw new FalloApi(400,"DATOS_INVALIDOS","Revisa el nombre.",Map.of("nombre","Usa entre 1 y 120 caracteres."));
        return limpio;
    }
    public static String normalizado(String nombre) { return nombre.toLowerCase(Locale.ROOT); }
    public static void pagina(int pagina,int tamano) {
        if(pagina<0 || tamano<1 || tamano>100) throw new FalloApi(400,"PAGINA_INVALIDA","Revisa la página y su tamaño.");
    }
    public static long version(Long version) {
        if(version==null || version<0) throw new FalloApi(400,"VERSION_INVALIDA","Envía la versión conocida del registro.",Map.of("version","Debe ser cero o mayor."));
        return version;
    }
    public static FalloApi conflicto() { return new FalloApi(409,"VERSION_ANTIGUA","El registro cambió. Recarga sus datos antes de continuar."); }
    public static FalloApi relacionado() { return new FalloApi(409,"REGISTRO_RELACIONADO","El registro tiene datos asociados y no se puede eliminar."); }
}
