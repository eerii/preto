package gal.preto.punto;

import com.fasterxml.jackson.annotation.*;
import gal.preto.comun.CoordenadasApi;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.util.*;

public final class PuntoApi {

    private PuntoApi() {
    }

    @Schema(description = "Datos para dar de alta un punto de subministro")
    public record PuntoDatos(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @NotNull UUID comunidadeId,
        @Schema(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB")
        @NotBlank @Pattern(regexp = ".{22}") String cups,
        @Schema(description = "Coordenadas en graos decimais") CoordenadasApi coordenadas,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001")
        String referenciaCatastral,
        @Schema(description = "Centro de transformación", example = "CT-MEIXIDE") String centroTransformacion,
        @Schema(description = "Comercializadora", example = "Comercializadora Veciña") String comercializadora,
        @Schema(description = "Coordenada X en UTM 29N, en metros", example = "507727") Integer utmX,
        @Schema(description = "Coordenada Y en UTM 29N, en metros", example = "4743417") Integer utmY
    ) {
    }

    @Schema(description = "Substitución completa dos datos dun punto")
    public record PuntoSubstituir(
        @Schema(description = "Coordenadas en graos decimais") @NotNull CoordenadasApi coordenadas,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001")
        String referenciaCatastral,
        @Schema(description = "Centro de transformación", example = "CT-MEIXIDE") String centroTransformacion,
        @Schema(description = "Comercializadora", example = "Comercializadora Veciña") String comercializadora
    ) {
    }

    @Schema(description = "Punto de subministro na listaxe")
    public record PuntoResumo(
        @Schema(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") String cups,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Estado do punto", example = "ACTIVO") String estado) {

        public static PuntoResumo de(PuntoRepository.PuntoLista punto) {
            return new PuntoResumo(punto.cups(), punto.comunidadeId(), punto.estado());
        }
    }

    @Schema(description = "Punto de subministro co detalle completo")
    public record PuntoDetalle(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") String cups,
        @Schema(description = "Coordenadas en graos decimais") CoordenadasApi coordenadas,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001")
        String referenciaCatastral,
        @Schema(description = "Centro de transformación", example = "CT-MEIXIDE") String centroTransformacion,
        @Schema(description = "Comercializadora", example = "Comercializadora Veciña") String comercializadora,
        @Schema(description = "Estado do punto", example = "ACTIVO") String estado,
        @Schema(description = "Código do punto, só ao dalo de alta", example = "punto01")
        @JsonInclude(JsonInclude.Include.NON_NULL) String codigoPunto,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static PuntoDetalle de(PuntoSubministro punto) { return de(punto, null); }
        public static PuntoDetalle de(PuntoSubministro punto, String codigoPunto) {
            return new PuntoDetalle(punto.id(), punto.comunidadeId(), punto.cups(),
                CoordenadasApi.de(punto.coordenadas()), punto.referenciaCatastral(),
                punto.centroTransformacion(), punto.comercializadora(), punto.estado().name(),
                codigoPunto, Map.of("self", Map.of("href", "/puntos-subministro/" + punto.cups()),
                    "comunidade", Map.of("href",
                        "/comunidades/" + punto.comunidadeId()),
                    "validacions", Map.of("href",
                        "/puntos-subministro/" + punto.cups() + "/validacions"),
                    "series-lectura", Map.of("href",
                        "/puntos-subministro/" + punto.cups() + "/series-lectura")));
        }
    }
}
