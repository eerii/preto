package gal.preto.proximidade;

import com.fasterxml.jackson.annotation.*;
import gal.preto.comun.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.*;

public final class ValidacionApi {

    private ValidacionApi() {
    }

    @Schema(description = "Petición de validación de proximidade")
    public record ValidacionCrear(
        @Schema(description = "Versión da norma", example = "v2") String versionNorma,
        @Schema(description = "Evidencias que achega quen valida") List<EvidenciaEntrada> evidencias) {

        public ValidacionCrear { evidencias = evidencias == null ? List.of() : List.copyOf(evidencias); }
    }

    @Schema(description = "Evidencia dunha validación")
    public record EvidenciaEntrada(
        @Schema(description = "Tipo de evidencia", example = "CENTRO_TRANSFORMACION")
        @NotNull String tipo,
        @Schema(description = "Referencia da evidencia", example = "CT-MEIXIDE")
        @NotNull String referencia,
        @Schema(description = "Instante da evidencia", example = "2026-03-01T00:00:00Z")
        Instant instante) {
    }

    @Schema(description = "Validación na listaxe")
    public record ValidacionResumo(
        @Schema(description = "Identificador da validación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Versión da norma", example = "v2") String versionNorma,
        @Schema(description = "Veredicto", example = "CUMPRE") String veredicto,
        @Schema(description = "Instante da validación", example = "2026-03-01T00:00:00Z")
        Instant instante) {

        public static ValidacionResumo de(ValidacionProximidade validacion) {
            return new ValidacionResumo(validacion.id(), validacion.puntoId(),
                validacion.versionNorma().name(), validacion.veredicto().name(),
                validacion.instante());
        }
    }

    @Schema(description = "Validación de proximidade co detalle das vías")
    public record ValidacionDetalle(
        @Schema(description = "Identificador da validación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Identificador da instalación",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID instalacionId,
        @Schema(description = "Versión da norma", example = "v2") String versionNorma,
        @Schema(description = "Veredicto", example = "CUMPRE") String veredicto,
        @Schema(description = "Vías comprobadas") List<ViaVista> viasComprobadas,
        @Schema(description = "Vía que decide o veredicto", example = "DISTANCIA")
        @JsonInclude(JsonInclude.Include.NON_NULL) String viaAplicada,
        @Schema(description = "Distancia á instalación", example = "214")
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer distanciaMetros,
        @Schema(description = "Evidencias achegadas") List<EvidenciaVista> evidencias,
        @Schema(description = "Instante da validación", example = "2026-03-01T00:00:00Z") Instant instante,
        @Schema(description = "Caducidade da validación", example = "2026-06-01T00:00:00Z") Instant caducidade,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static ValidacionDetalle de(ValidacionProximidade validacion, String cups) {
            return new ValidacionDetalle(validacion.id(), validacion.puntoId(),
                validacion.instalacionId(), validacion.versionNorma().name(),
                validacion.veredicto().name(),
                validacion.viasComprobadas().stream().map(ViaVista::de).toList(),
                validacion.viaAplicada() == null ? null : validacion.viaAplicada().codigo(),
                validacion.distanciaMetros(),
                validacion.evidencias().stream().map(EvidenciaVista::de).toList(),
                validacion.instante(), validacion.caducidade(),
                Map.of("self", Map.of("href", "/validacions/" + validacion.id()),
                    "punto", Map.of("href", "/puntos-subministro/" + cups)));
        }
    }

    @Schema(description = "Vía comprobada na validación")
    public record ViaVista(
        @Schema(description = "Criterio da vía", example = "DISTANCIA") String criterio,
        @Schema(description = "Se a vía se cumpre", example = "true") boolean resultado,
        @Schema(description = "Detalle do cálculo", example = "214 m por debaixo de 500 m")
        String detalle) {
        static ViaVista de(ValidacionProximidade.ViaComprobada via) {
            return new ViaVista(via.criterio().codigo(), via.resultado(), via.detalle());
        }
    }

    @Schema(description = "Evidencia rexistrada")
    public record EvidenciaVista(
        @Schema(description = "Tipo de evidencia", example = "CENTRO_TRANSFORMACION") String tipo,
        @Schema(description = "Referencia da evidencia", example = "CT-MEIXIDE") String referencia,
        @Schema(description = "Instante da evidencia", example = "2026-03-01T00:00:00Z")
        Instant instante) {
        static EvidenciaVista de(ValidacionProximidade.Evidencia evidencia) {
            return new EvidenciaVista(evidencia.tipo(), evidencia.referencia(), evidencia.instante());
        }
    }

    public static ValidacionProximidade.VersionNorma version(String valor, String cabecera) {
        String codigo = valor != null ? valor : cabecera;
        if (codigo == null || codigo.isBlank()) { return ValidacionProximidade.VersionNorma.V1; }
        try {
            return ValidacionProximidade.VersionNorma.valueOf(codigo.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.VersionApiDescoñecida(codigo));
        }
    }

    public static List<ValidacionProximidade.Evidencia> evidencias( List<EvidenciaEntrada> evidencias, Instant agora) {
        return evidencias.stream().map(e -> new ValidacionProximidade.Evidencia(e.tipo(),
            e.referencia(), e.instante() == null ? agora : e.instante())).toList();
    }
}
