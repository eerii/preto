package gal.preto.reparto;

import com.fasterxml.jackson.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.*;
import java.util.*;

public final class RepartoApi {

    private RepartoApi() {
    }

    @Schema(description = "Datos para solicitar un reparto")
    public record RepartoCrear(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @NotNull UUID comunidadeId,
        @Schema(description = "Período a repartir", example = "2026-03") @NotNull String periodo,
        @Schema(description = "Versión de coeficientes a aplicar", example = "0192f7c0-0000-7000-8000-000000000001")
        UUID versionCoeficientesId) {
    }

    @Schema(description = "Reparto na listaxe")
    public record RepartoResumo(
        @Schema(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Período do reparto", example = "2026-03") String periodo,
        @Schema(description = "Estado do reparto", example = "CALCULADO") String estado,
        @Schema(description = "Instante da solicitude", example = "2026-04-01T00:00:00Z")
        Instant solicitadoEn) {

        public static RepartoResumo de(Reparto reparto) {
            return new RepartoResumo(reparto.id(), reparto.comunidadeId(),
                reparto.periodo().toString(), reparto.estado().name(), reparto.solicitadoEn());
        }
    }

    @Schema(description = "Reparto co detalle completo")
    public record RepartoDetalle(
        @Schema(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Período do reparto", example = "2026-03") String periodo,
        @Schema(description = "Estado do reparto", example = "CALCULADO") String estado,
        @Schema(description = "Versión de coeficientes aplicada", example = "0192f7c0-0000-7000-8000-000000000001")
        UUID versionCoeficientesId,
        @Schema(description = "Instante da solicitude", example = "2026-04-01T00:00:00Z") Instant solicitadoEn,
        @Schema(description = "Quen calculou o reparto", example = "REMOTO")
        @JsonInclude(JsonInclude.Include.NON_NULL) String calculadoPor,
        @Schema(description = "Erro do cálculo", example = "Servizo remoto sen resposta")
        @JsonInclude(JsonInclude.Include.NON_NULL) String erro,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static RepartoDetalle de(Reparto reparto) {
            return new RepartoDetalle(reparto.id(), reparto.comunidadeId(),
                reparto.periodo().toString(), reparto.estado().name(),
                reparto.versionCoeficientesId(), reparto.solicitadoEn(),
                reparto.calculadoPor() == null ? null : reparto.calculadoPor().name(),
                reparto.erro(),
                Map.of("self", Map.of("href", "/repartos/" + reparto.id()),
                    "resultado", Map.of("href", "/repartos/" + reparto.id() + "/resultado"),
                    "liquidacions", Map.of("href",
                        "/liquidacions?comunidadeId=" + reparto.comunidadeId()
                            + "&periodo=" + reparto.periodo())));
        }
    }

    @Schema(description = "Resultado do reparto por punto")
    public record ResultadoVista(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Autoconsumo total en Wh", example = "210000") long autoconsumoWh,
        @Schema(description = "Excedente total en Wh", example = "100000") long excedenteWh) {
        public static ResultadoVista de(Reparto.ResultadoSocie socie) {
            return new ResultadoVista(socie.puntoId(), socie.totalAutoconsumo(), socie.totalExcedente());
        }
    }

    @Schema(description = "Resultado horario do reparto por punto")
    public record ResultadoDetalle(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Autoconsumo por hora en Wh, de 1 a 744") int[] autoconsumoWh,
        @Schema(description = "Excedente por hora en Wh, de 1 a 744") int[] excedenteWh) {
        public static ResultadoDetalle de(Reparto.ResultadoSocie socie) {
            return new ResultadoDetalle(socie.puntoId(), socie.autoconsumoWh(), socie.excedenteWh());
        }
    }

    public static YearMonth periodo(String valor) { return gal.preto.comun.Periodo.de(valor); }

    public static List<ResultadoVista> resultado(Reparto reparto) {
        return reparto.resultado().stream().map(ResultadoVista::de).toList();
    }
}
