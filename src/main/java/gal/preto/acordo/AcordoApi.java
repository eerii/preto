package gal.preto.acordo;

import com.fasterxml.jackson.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

public final class AcordoApi {

    private AcordoApi() {
    }

    @Schema(description = "Datos para crear un acordo de reparto")
    public record AcordoCrear(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @NotNull UUID comunidadeId,
        @Schema(description = "Data de recepción do acordo", example = "2026-03-01T00:00:00Z")
        Instant dataRecepcion) {
    }

    @Schema(description = "Adhesión dun punto ao acordo")
    public record AdhesionCrear(
        @Schema(description = "Identificador do punto",
            example = "0192f7c0-0000-7000-8000-000000000001") @NotNull UUID puntoId,
        @Schema(description = "Referencia da evidencia asinada", example = "CT-MEIXIDE")
        @NotBlank String evidencia) {
    }

    @Schema(description = "Retirada dunha adhesión")
    public record AdhesionRetirada(
        @Schema(description = "Motivo da retirada", example = "Baixa da socia")
        @NotBlank String motivo) {
    }

    @Schema(description = "Acordo de reparto na listaxe")
    public record AcordoResumo(
        @Schema(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Estado do acordo", example = "BORRADOR") String estado,
        @Schema(description = "Data de recepción", example = "2026-03-01T00:00:00Z") Instant dataRecepcion,
        @Schema(description = "Data de activación", example = "2026-03-02T00:00:00Z")
        Instant dataActivacion) {

        public static AcordoResumo de(AcordoReparto acordo) {
            return new AcordoResumo(acordo.id(), acordo.comunidadeId(), acordo.estado().name(),
                acordo.dataRecepcion(), acordo.dataActivacion());
        }
    }

    @Schema(description = "Acordo de reparto coas adhesións")
    public record AcordoDetalle(
        @Schema(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Estado do acordo", example = "BORRADOR") String estado,
        @Schema(description = "Adhesións asinadas") List<AdhesionVista> adhesions,
        @Schema(description = "Data de recepción", example = "2026-03-01T00:00:00Z")
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant dataRecepcion,
        @Schema(description = "Data de activación", example = "2026-03-02T00:00:00Z")
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant dataActivacion,
        @Schema(description = "Data de revogación", example = "2026-04-01T00:00:00Z")
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant revogadoEn,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static AcordoDetalle de(AcordoReparto acordo) {
            return new AcordoDetalle(acordo.id(), acordo.comunidadeId(), acordo.estado().name(),
                acordo.adhesions().stream().map(AdhesionVista::de).toList(),
                acordo.dataRecepcion(), acordo.dataActivacion(), acordo.revogadoEn(),
                Map.of("self", Map.of("href", "/acordos-reparto/" + acordo.id()),
                    "versions-coeficientes", Map.of("href",
                        "/acordos-reparto/" + acordo.id() + "/versions-coeficientes")));
        }
    }

    @Schema(description = "Adhesión dun punto ao acordo")
    public record AdhesionVista(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Instante da sinatura", example = "2026-03-01T09:00:00Z") Instant asinadaEn,
        @Schema(description = "Referencia da evidencia", example = "CT-MEIXIDE") String evidencia,
        @Schema(description = "Instante da retirada", example = "2026-03-05T09:00:00Z")
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant retiradaEn,
        @Schema(description = "Motivo da retirada", example = "Baixa da socia")
        @JsonInclude(JsonInclude.Include.NON_NULL) String motivoRetirada) {

        public static AdhesionVista de(AcordoReparto.Adhesion adhesion) {
            return new AdhesionVista(adhesion.puntoId(),
                adhesion.asinadaEn(), adhesion.evidencia(), adhesion.retiradaEn(),
                adhesion.motivoRetirada());
        }
    }
}
