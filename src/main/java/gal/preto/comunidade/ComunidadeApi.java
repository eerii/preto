package gal.preto.comunidade;

import com.fasterxml.jackson.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.*;

public final class ComunidadeApi {

    private ComunidadeApi() {
    }

    @Schema(description = "Datos para crear unha comunidade")
    public record ComunidadeCrear(
        @Schema(description = "Nome da comunidade", example = "Comunidade de Outes") @NotBlank String nome,
        @Schema(description = "NIF da comunidade", example = "B12345678") @NotBlank String nif,
        @Schema(description = "Código de autoconsumo", example = "CAU001") @NotBlank String cau
    ) {
    }

    @Schema(description = "Comunidade na listaxe")
    public record ComunidadeResumo(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Nome da comunidade", example = "Comunidade de Outes") String nome,
        @Schema(description = "Código de autoconsumo", example = "CAU001") String cau,
        @Schema(description = "Estado da comunidade", example = "ACTIVA") String estado) {
        public static ComunidadeResumo de(Comunidade comunidade) {
            return new ComunidadeResumo(comunidade.id(), comunidade.nome(), comunidade.cau(), comunidade.estado().name());
        }
    }

    @Schema(description = "Códigos da comunidade, só se amosan ao creala")
    public record Codigos(
        @Schema(description = "Código de xestión", example = "j8Zr4Qm2Lx7Tn1Wp") String xestion,
        @Schema(description = "Código de consulta", example = "aP3xK9vB7mQ2sT5n") String consulta,
        @Schema(description = "Clave de recuperación", example = "vR6tY2uI8oP4aS1d")
        String recuperacion) {
    }

    @Schema(description = "Visibilidade pública dos puntos da comunidade")
    public record Consentimento(
        @Schema(description = "Puntos afectados") java.util.List<UUID> puntos,
        @Schema(description = "Se os datos poden saír no agregado público", example = "true")
        boolean publico) {
    }

    @Schema(description = "Agregado público da comunidade")
    public record Publico(
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Período do agregado", example = "2026-03") String periodo,
        @Schema(description = "Autoconsumo máis excedente en Wh", example = "410000") long producionWh,
        @Schema(description = "Autoconsumo en Wh", example = "290000") long autoconsumoWh,
        @Schema(description = "Excedente en Wh", example = "120000") long excedenteWh,
        @Schema(description = "Socias que consinten a publicación", example = "6") int socias) {
    }

    @Schema(description = "Comunidade co detalle completo")
    public record ComunidadeDetalle(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Nome da comunidade", example = "Comunidade de Outes") String nome,
        @Schema(description = "Código de autoconsumo", example = "CAU001") String cau,
        @Schema(description = "NIF da comunidade", example = "B12345678") String nif,
        @Schema(description = "Instante de alta", example = "2026-01-12T09:00:00Z") Instant creadaEn,
        @Schema(description = "Estado da comunidade", example = "ACTIVA") String estado,
        @Schema(description = "Códigos, só na resposta da alta")
        @JsonInclude(JsonInclude.Include.NON_NULL) Codigos codigos,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static ComunidadeDetalle de(Comunidade comunidade) { return de(comunidade, null); }
        public static ComunidadeDetalle de(Comunidade comunidade, Codigos codigos) {
            return new ComunidadeDetalle(comunidade.id(), comunidade.nome(), comunidade.cau(),
                comunidade.nif(), comunidade.creadaEn(), comunidade.estado().name(), codigos,
                Map.of("self", Map.of("href", "/comunidades/" + comunidade.id()),
                    "instalacions", Map.of("href",
                        "/comunidades/" + comunidade.id() + "/instalacions"),
                    "puntos-subministro", Map.of("href",
                        "/comunidades/" + comunidade.id() + "/puntos-subministro"),
                    "acordos-reparto", Map.of("href",
                        "/comunidades/" + comunidade.id() + "/acordos-reparto")));
        }
    }
}
