package gal.preto.proximidade;

import gal.preto.comun.*;
import java.time.Instant;
import java.util.*;

public record ValidacionProximidade(UUID id, UUID puntoId, UUID instalacionId,
    VersionNorma versionNorma, Veredicto veredicto, List<ViaComprobada> viasComprobadas,
    CriterioProximidade viaAplicada, Integer distanciaMetros, List<Evidencia> evidencias,
    String hashEntrada, Instant instante, Instant caducidade) {

    public enum VersionNorma { V1, V2 }

    public enum Veredicto { CUMPRE, NON_CUMPRE, PENDENTE }

    public sealed interface CriterioProximidade permits CriterioProximidade.RedInterior,
        CriterioProximidade.MesmoCentroTransformacion, CriterioProximidade.Distancia,
        CriterioProximidade.ReferenciaCatastral {

        record RedInterior() implements CriterioProximidade {
        }
        record MesmoCentroTransformacion() implements CriterioProximidade {
        }
        record Distancia() implements CriterioProximidade {
        }
        record ReferenciaCatastral() implements CriterioProximidade {
        }
        default String codigo() {
            return switch (this) {
                case RedInterior redInterior -> "RED_INTERIOR";
                case MesmoCentroTransformacion mesmo -> "MESMO_CENTRO_TRANSFORMACION";
                case Distancia distancia -> "DISTANCIA";
                case ReferenciaCatastral catastral -> "REFERENCIA_CATASTRAL";
            };
        }
        static CriterioProximidade deCodigo(String codigo) {
            return switch (codigo) {
                case "RED_INTERIOR" -> new RedInterior();
                case "MESMO_CENTRO_TRANSFORMACION" -> new MesmoCentroTransformacion();
                case "DISTANCIA" -> new Distancia();
                case "REFERENCIA_CATASTRAL" -> new ReferenciaCatastral();
                default -> throw new IllegalArgumentException("criterio descoñecido: " + codigo);
            };
        }
    }

    public record ViaComprobada(CriterioProximidade criterio, boolean resultado, String detalle) {
        public ViaComprobada {
            if (detalle == null || detalle.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("detalle", "non pode estar baleiro"));
            }
        }
    }

    public record Evidencia(String tipo, String referencia, Instant instante) {
        public Evidencia {
            if (tipo == null || tipo.isBlank() || referencia == null || referencia.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("evidencia",
                    "tipo e referencia son obrigatorios"));
            }
            if (instante == null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("evidencia", "falta o instante"));
            }
        }
    }

    public ValidacionProximidade {
        if (puntoId == null || instalacionId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("validacion",
                "faltan punto ou instalación"));
        }
        if (hashEntrada == null || hashEntrada.isBlank()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("hashEntrada", "falta"));
        }
        if (instante == null || caducidade == null || !caducidade.isAfter(instante)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("caducidade",
                "debe ser posterior ao instante"));
        }
        viasComprobadas = List.copyOf(viasComprobadas);
        evidencias = List.copyOf(evidencias);
    }

    public static ValidacionProximidade creada(UUID puntoId, UUID instalacionId,
        VersionNorma versionNorma, Veredicto veredicto, List<ViaComprobada> vias,
        CriterioProximidade viaAplicada, Integer distanciaMetros, List<Evidencia> evidencias,
        String hashEntrada, Instant instante, Instant caducidade) {
        return new ValidacionProximidade(Identificadores.novo(), puntoId, instalacionId,
            versionNorma, veredicto, vias, viaAplicada, distanciaMetros, evidencias, hashEntrada,
            instante, caducidade);
    }
}
