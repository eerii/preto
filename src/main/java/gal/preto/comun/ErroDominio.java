package gal.preto.comun;

import java.util.*;

public sealed interface ErroDominio {

    static Set<String> tipos() { return CatalogoErros.tipos(); }

    String type();

    String detail();

    default String title() { return CatalogoErros.info(type()).title(); }

    default int status() { return CatalogoErros.info(type()).status(); }

    default List<Map<String, Object>> errors() { return List.of(); }
    record NonAtopado(String recurso) implements ErroDominio {
        public String type() { return "/erros/non-atopado"; }
        public String detail() { return recurso + " non existe"; }
    }

    record SenPermiso() implements ErroDominio {
        public String type() { return "/erros/sen-permiso"; }
        public String detail() { return "A sesión non ten permiso sobre este recurso"; }
    }

    record AutenticacionRequirida() implements ErroDominio {
        public String type() { return "/erros/autenticacion-requirida"; }
        public String detail() { return "Falta un token de acceso válido"; }
    }

    record DatosInvalidos(String campo, String motivo, List<Map<String, Object>> errors) implements ErroDominio {

        public DatosInvalidos(String campo, String motivo) {
            this(campo, motivo, List.of(Map.of("campo", campo, "motivo", motivo)));
        }
        public DatosInvalidos(List<Map<String, Object>> errors) {
            this("campos", "Hai campos inválidos", errors);
        }
        public String type() { return "/erros/datos-invalidos"; }
        public String detail() { return campo + ": " + motivo; }
    }

    record PeticionInvalida(String motivo) implements ErroDominio {
        public String type() { return "/erros/peticion-invalida"; }
        public String detail() { return motivo; }
    }

    record TipoNonAdmitido() implements ErroDominio {
        public String type() { return "/erros/tipo-non-admitido"; }
        public String detail() { return "O tipo de contido non é multipart/form-data"; }
    }

    record CorpoMalformado() implements ErroDominio {
        public String type() { return "/erros/corpo-malformado"; }
        public String detail() { return "O corpo non se pode ler como JSON"; }
    }

    record CoeficienteForaDeRango(int beta) implements ErroDominio {
        public String type() { return "/erros/coeficiente-fora-de-rango"; }
        public String detail() { return "β = " + beta + ", fóra de 0 a 1.000.000"; }
    }

    record CoeficientesNonSuman(List<Map<String, Object>> errors) implements ErroDominio {
        public String type() { return "/erros/coeficientes-non-suman-unidade"; }
        public String detail() { return "A suma por hora non é 1.000.000"; }
    }

    record SerieHorariaIncompleta(int ano, int esperadas) implements ErroDominio {
        public String type() { return "/erros/serie-horaria-incompleta"; }
        public String detail() { return "O ano " + ano + " esixe " + esperadas + " horas"; }
    }

    record AcordoIncompleto(List<Map<String, Object>> errors) implements ErroDominio {
        public String type() { return "/erros/acordo-incompleto"; }
        public String detail() { return "O acordo de reparto non está completo"; }
    }

    record ActivacionRetroactiva() implements ErroDominio {
        public String type() { return "/erros/activacion-retroactiva"; }
        public String detail() { return "O período é anterior á data de activación"; }
    }

    record FicheiroIncompleto() implements ErroDominio {
        public String type() { return "/erros/ficheiro-incompleto"; }
        public String detail() { return "A modificación esixe todos os puntos, non só os afectados"; }
    }

    record InvarianteEnerxia(String motivo) implements ErroDominio {
        public String type() { return "/erros/invariante-enerxia"; }
        public String detail() { return motivo; }
    }

    record LiquidacionPechada() implements ErroDominio {
        public String type() { return "/erros/liquidacion-pechada"; }
        public String detail() { return "Corrixe cun asento compensatorio nunha rectificativa"; }
    }

    record SeriePechada() implements ErroDominio {
        public String type() { return "/erros/serie-pechada"; }
        public String detail() { return "O mes úsase nunha liquidación pechada"; }
    }

    record TransicionInvalida(String de, String a) implements ErroDominio {
        public String type() { return "/erros/transicion-invalida"; }
        public String detail() { return "Non se pasa de " + de + " a " + a; }
    }

    record RepartoNonCalculado() implements ErroDominio {
        public String type() { return "/erros/reparto-non-calculado"; }
        public String detail() { return "O reparto aínda non está CALCULADO"; }
    }

    record IdempotenciaConflicto() implements ErroDominio {
        public String type() { return "/erros/idempotencia-conflicto"; }
        public String detail() { return "A mesma clave enviouse cun corpo distinto"; }
    }

    record ImportacionDuplicada() implements ErroDominio {
        public String type() { return "/erros/importacion-duplicada"; }
        public String detail() { return "O mesmo ficheiro xa se importou"; }
    }

    record ProximidadeNonCumprida(String motivo) implements ErroDominio {
        public String type() { return "/erros/proximidade-non-cumprida"; }
        public String detail() { return motivo; }
    }

    record VersionApiDescoñecida(String valor) implements ErroDominio {
        public String type() { return "/erros/version-api-descoñecida"; }
        public String detail() { return "API-Version " + valor + " non é v1 nin v2"; }
    }

    record LimiteExcedido(int limite) implements ErroDominio {
        public String type() { return "/erros/limite-excedido"; }
        public String detail() { return "Máis de " + limite + " peticións por minuto"; }
    }

    record NifDuplicado(String nif) implements ErroDominio {
        public String type() { return "/erros/nif-duplicado"; }
        public String detail() { return "O NIF " + nif + " xa está rexistrado"; }
    }

    record ComunidadeConElementos() implements ErroDominio {
        public String type() { return "/erros/comunidade-con-elementos"; }
        public String detail() { return "A comunidade ten instalacións, puntos ou acordos"; }
    }

    record ComunidadeArquivada() implements ErroDominio {
        public String type() { return "/erros/comunidade-arquivada"; }
        public String detail() { return "A comunidade está arquivada"; }
    }

    record CupsDuplicado(String cups) implements ErroDominio {
        public String type() { return "/erros/cups-duplicado"; }
        public String detail() { return "O CUPS " + cups + " xa está rexistrado"; }
    }

    record PuntoConHistoria() implements ErroDominio {
        public String type() { return "/erros/punto-con-historia"; }
        public String detail() { return "O punto ten series ou liquidacións"; }
    }

    record AcordoVixente() implements ErroDominio {
        public String type() { return "/erros/acordo-vixente"; }
        public String detail() { return "A comunidade xa ten un acordo VIXENTE"; }
    }

    record AcordoConVersions() implements ErroDominio {
        public String type() { return "/erros/acordo-con-versions"; }
        public String detail() { return "Só se borra un acordo BORRADOR sen versións"; }
    }

    record AdhesionDuplicada() implements ErroDominio {
        public String type() { return "/erros/adhesion-duplicada"; }
        public String detail() { return "O punto xa asinou o acordo"; }
    }

    record AdhesionRetirada() implements ErroDominio {
        public String type() { return "/erros/adhesion-retirada"; }
        public String detail() { return "A adhesión xa estaba retirada"; }
    }

    record VersionRequirida() implements ErroDominio {
        public String type() { return "/erros/version-requirida"; }
        public String detail() { return "Falta unha versión de coeficientes vixente na data de activación"; }
    }

    record VersionNonCobre(String periodo) implements ErroDominio {
        public String type() { return "/erros/version-non-cobre"; }
        public String detail() { return "A versión non cobre todo o período " + periodo; }
    }

    record SenParticipacions() implements ErroDominio {
        public String type() { return "/erros/sen-participacions"; }
        public String detail() { return "A comunidade non ten participacións vivas no período"; }
    }

    record VixenciaSolapada() implements ErroDominio {
        public String type() { return "/erros/vixencia-solapada"; }
        public String detail() { return "Outra versión xa cobre ese período"; }
    }

    record InstalacionRequirida() implements ErroDominio {
        public String type() { return "/erros/instalacion-requirida"; }
        public String detail() { return "A comunidade non ten instalación"; }
    }

    record InstalacionConValidacions() implements ErroDominio {
        public String type() { return "/erros/instalacion-con-validacions"; }
        public String detail() { return "A instalación ten validacións de proximidade"; }
    }

    record ValidacionRequirida() implements ErroDominio {
        public String type() { return "/erros/validacion-requirida"; }
        public String detail() { return "Todos os puntos esixen validación viva coa mesma versión"; }
    }

    record RepartoCalculado() implements ErroDominio {
        public String type() { return "/erros/reparto-calculado"; }
        public String detail() { return "Só se borra un reparto EN_COLA ou FALLIDO"; }
    }

    record CatastroNonDisponible() implements ErroDominio {
        public String type() { return "/erros/catastro-non-disponible"; }
        public String detail() { return "O Catastro non respondeu"; }
    }

    record CapacidadeInsuficiente() implements ErroDominio {
        public String type() { return "/erros/capacidade-insuficiente"; }
        public String detail() { return "O código só permite consulta"; }
    }

    record RcDuplicado(String rc) implements ErroDominio {
        public String type() { return "/erros/rc-duplicado"; }
        public String detail() { return "A referencia catastral " + rc + " xa é un punto"; }
    }

    record LiquidacionNonPechada() implements ErroDominio {
        public String type() { return "/erros/liquidacion-non-pechada"; }
        public String detail() { return "A rectificación esixe unha ordinaria PECHADA"; }
    }
}
