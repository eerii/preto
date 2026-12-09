package gal.preto.comun;

import java.util.*;

public final class CatalogoErros {

    private CatalogoErros() {
    }

    public record Info(String title, int status) {
    }

    private static final Map<String, Info> CATALOGO = Map.ofEntries(
        e("/erros/non-atopado", "Recurso non atopado", 404),
        e("/erros/sen-permiso", "Sen permiso", 403),
        e("/erros/autenticacion-requirida", "Autenticación requirida", 401),
        e("/erros/datos-invalidos", "Datos inválidos", 422),
        e("/erros/peticion-invalida", "Petición inválida", 400),
        e("/erros/tipo-non-admitido", "Tipo non admitido", 415),
        e("/erros/corpo-malformado", "Corpo malformado", 400),
        e("/erros/coeficiente-fora-de-rango", "Coeficiente fóra de rango", 422),
        e("/erros/coeficientes-non-suman-unidade", "Coeficientes non suman unidade", 422),
        e("/erros/serie-horaria-incompleta", "Serie horaria incompleta", 422),
        e("/erros/acordo-incompleto", "Acordo incompleto", 409),
        e("/erros/activacion-retroactiva", "Activación retroactiva", 409),
        e("/erros/ficheiro-incompleto", "Ficheiro incompleto", 422),
        e("/erros/invariante-enerxia", "Invariante de enerxía", 409),
        e("/erros/liquidacion-pechada", "Liquidación pechada", 409),
        e("/erros/serie-pechada", "Serie pechada", 409),
        e("/erros/transicion-invalida", "Transición inválida", 409),
        e("/erros/reparto-non-calculado", "Reparto non calculado", 409),
        e("/erros/idempotencia-conflicto", "Idempotencia en conflicto", 409),
        e("/erros/importacion-duplicada", "Importación duplicada", 409),
        e("/erros/proximidade-non-cumprida", "Proximidade non cumprida", 409),
        e("/erros/version-api-descoñecida", "Versión da API descoñecida", 400),
        e("/erros/limite-excedido", "Límite excedido", 429),
        e("/erros/nif-duplicado", "NIF duplicado", 409),
        e("/erros/comunidade-con-elementos", "Comunidade con elementos", 409),
        e("/erros/comunidade-arquivada", "Comunidade arquivada", 409),
        e("/erros/cups-duplicado", "CUPS duplicado", 409),
        e("/erros/punto-con-historia", "Punto con historia", 409),
        e("/erros/acordo-vixente", "Acordo vixente", 409),
        e("/erros/acordo-con-versions", "Acordo con versións", 409),
        e("/erros/adhesion-duplicada", "Adhesión duplicada", 409),
        e("/erros/adhesion-retirada", "Adhesión retirada", 409),
        e("/erros/version-requirida", "Versión requirida", 409),
        e("/erros/version-non-cobre", "Versión non cobre o período", 409),
        e("/erros/sen-participacions", "Sen participacións", 409),
        e("/erros/vixencia-solapada", "Vixencia solapada", 409),
        e("/erros/instalacion-requirida", "Instalación requirida", 409),
        e("/erros/instalacion-con-validacions", "Instalación con validacións", 409),
        e("/erros/validacion-requirida", "Validación requirida", 409),
        e("/erros/reparto-calculado", "Reparto calculado", 409),
        e("/erros/liquidacion-non-pechada", "Liquidación non pechada", 409),
        e("/erros/catastro-non-disponible", "Catastro non dispoñible", 503),
        e("/erros/rc-duplicado", "Referencia catastral duplicada", 409),
        e("/erros/capacidade-insuficiente", "Capacidade insuficiente", 405));
    static Map.Entry<String, Info> e(String tipo, String titulo, int status) {
        return Map.entry(tipo, new Info(titulo, status));
    }

    public static Set<String> tipos() { return CATALOGO.keySet(); }

    public static Info info(String tipo) { return CATALOGO.get(tipo); }
}
