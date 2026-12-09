package gal.preto.liquidacion;

import com.fasterxml.jackson.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

public final class LiquidacionApi {

    private LiquidacionApi() {
    }

    @Schema(description = "Datos para crear a liquidación dun reparto")
    public record LiquidacionCrear(
        @Schema(description = "Identificador do reparto calculado", example = "0192f7c0-0000-7000-8000-000000000001")
        @NotNull UUID repartoId) {
    }

    @Schema(description = "Rectificación dunha liquidación pechada")
    public record LiquidacionRectificar(
        @Schema(description = "Motivo da rectificación", example = "Lectura corrixida")
        @NotBlank String motivo,
        @Schema(description = "Asentos compensatorios") @NotNull List<AsentoEntrada> asentos) {
    }

    @Schema(description = "Asento compensatorio dunha rectificación")
    public record AsentoEntrada(
        @Schema(description = "Identificador do punto",
            example = "0192f7c0-0000-7000-8000-000000000001") @NotNull UUID puntoId,
        @Schema(description = "Diferenza de enerxía en Wh, con signo", example = "-120")
        long deltaWh) {
    }

    @Schema(description = "Liquidación na listaxe")
    public record LiquidacionResumo(
        @Schema(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Período da liquidación", example = "2026-03") String periodo,
        @Schema(description = "Tipo de liquidación", example = "ORDINARIA") String tipo,
        @Schema(description = "Estado da liquidación", example = "BORRADOR") String estado) {
        public static LiquidacionResumo de(Liquidacion liquidacion) {
            return new LiquidacionResumo(liquidacion.id(), liquidacion.comunidadeId(),
                liquidacion.periodo().toString(), liquidacion.tipo().name(),
                liquidacion.estado().name());
        }
    }

    @Schema(description = "Prezos aplicados na liquidación")
    public record PrezosVista(
        @Schema(description = "Prezo da enerxía en céntimos por kWh", example = "18") int enerxiaCentimosKwh,
        @Schema(description = "Prezo do excedente en céntimos por kWh", example = "8")
        int excedenteCentimosKwh) {
        static PrezosVista de(Liquidacion.Prezos prezos) {
            return new PrezosVista(prezos.enerxiaCentimosKwh(), prezos.excedenteCentimosKwh());
        }
    }

    @Schema(description = "Liña da liquidación por punto")
    public record LiniaVista(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Consumo en Wh", example = "310000") long consumoWh,
        @Schema(description = "Autoconsumo en Wh", example = "210000") long autoconsumoWh,
        @Schema(description = "Excedente en Wh", example = "100000") long excedenteWh,
        @Schema(description = "Importe en céntimos", example = "3012") long importeCentimos) {
        static LiniaVista de(Liquidacion.LiniaLiquidacion linia) {
            return new LiniaVista(linia.puntoId(), linia.consumo().valor(),
                linia.autoconsumo().valor(), linia.excedente().valor(),
                linia.importe().valor());
        }
    }

    @Schema(description = "Asento compensatorio rexistrado")
    public record AsentoVista(
        @Schema(description = "Liquidación rectificada", example = "0192f7c0-0000-7000-8000-000000000001")
        UUID liquidacionRectificadaId,
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Diferenza de enerxía en Wh", example = "-120") long deltaWh,
        @Schema(description = "Diferenza de importe en céntimos", example = "-22") long deltaCentimos,
        @Schema(description = "Motivo do asento", example = "Lectura corrixida") String motivo) {
        static AsentoVista de(Liquidacion.Asento asento) {
            return new AsentoVista(asento.liquidacionRectificadaId(), asento.puntoId(),
                asento.deltaWh().valor(), asento.deltaCentimos().valor(), asento.motivo());
        }
    }

    @Schema(description = "Totais da liquidación")
    public record TotaisVista(
        @Schema(description = "Consumo total en Wh", example = "3100000") long consumoWh,
        @Schema(description = "Autoconsumo total en Wh", example = "2100000") long autoconsumoWh,
        @Schema(description = "Excedente total en Wh", example = "1000000") long excedenteWh,
        @Schema(description = "Importe total en céntimos", example = "30120") long importeCentimos) {
        static TotaisVista de(Liquidacion.Totais totais) {
            return new TotaisVista(totais.consumo().valor(), totais.autoconsumo().valor(),
                totais.excedente().valor(), totais.importe().valor());
        }
    }

    @Schema(description = "Liquidación co detalle completo")
    public record LiquidacionDetalle(
        @Schema(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Período da liquidación", example = "2026-03") String periodo,
        @Schema(description = "Tipo de liquidación", example = "ORDINARIA") String tipo,
        @Schema(description = "Estado da liquidación", example = "BORRADOR") String estado,
        @Schema(description = "Identificador do reparto de orixe",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID repartoId,
        @Schema(description = "Prezos aplicados") PrezosVista prezosAplicados,
        @Schema(description = "Liñas por punto") List<LiniaVista> linias,
        @Schema(description = "Asentos das rectificacións") List<AsentoVista> asentos,
        @Schema(description = "Totais") TotaisVista totais,
        @Schema(description = "Instante do peche", example = "2026-04-01T00:00:00Z")
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant pechadaEn,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static LiquidacionDetalle de(Liquidacion liquidacion) {
            return new LiquidacionDetalle(liquidacion.id(), liquidacion.comunidadeId(),
                liquidacion.periodo().toString(), liquidacion.tipo().name(),
                liquidacion.estado().name(), liquidacion.repartoId(),
                PrezosVista.de(liquidacion.prezosAplicados()),
                liquidacion.linias().stream().map(LiniaVista::de).toList(),
                liquidacion.asentos().stream().map(AsentoVista::de).toList(),
                TotaisVista.de(liquidacion.totais()), liquidacion.pechadaEn(),
                Map.of("self", Map.of("href", "/liquidacions/" + liquidacion.id()),
                    "reparto", Map.of("href", "/repartos/" + liquidacion.repartoId()),
                    "exportacion", Map.of("href",
                        "/liquidacions/" + liquidacion.id() + "/exportacion")));
        }
    }
}
