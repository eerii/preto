package gal.preto.coeficientes;

import com.fasterxml.jackson.annotation.*;
import gal.preto.comun.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.*;

public final class VersionApi {

    private VersionApi() {
    }

    @Schema(description = "Datos para crear unha versión de coeficientes")
    public record VersionCrear(
        @Schema(description = "Tipo de coeficientes", example = "CONSTANTE")
        @NotNull String tipo,
        @Schema(description = "Ano da versión", example = "2026") int ano,
        @Schema(description = "Inicio da vixencia", example = "2026-01-01T00:00:00Z")
        @NotNull Instant vixenciaDende,
        @Schema(description = "Fin da vixencia", example = "2026-12-31T23:59:59Z") Instant vixenciaAta,
        @Schema(description = "Coeficientes por punto")
        @NotNull List<VersionEntrada> coeficientes) {

        public VersionCrear { coeficientes = coeficientes == null ? List.of() : List.copyOf(coeficientes); }
    }

    @Schema(description = "Coeficientes dun punto")
    public record VersionEntrada(
        @Schema(description = "Identificador do punto",
            example = "0192f7c0-0000-7000-8000-000000000001") @NotNull UUID puntoId,
        @Schema(description = "Beta en millonésimas, en tipo CONSTANTE", example = "135464") Integer beta,
        @Schema(description = "Mes, de 1 a 12, en tipo HORARIO", example = "3") Integer mes,
        @Schema(description = "Beta por hora, de 1 a 744, en tipo HORARIO") int[] betas) {
    }

    @Schema(description = "Versión de coeficientes na listaxe")
    public record VersionResumo(
        @Schema(description = "Identificador da versión", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001") UUID acordoId,
        @Schema(description = "Número da versión", example = "1") int numero,
        @Schema(description = "Tipo de coeficientes", example = "CONSTANTE") String tipo,
        @Schema(description = "Ano da versión", example = "2026") int ano,
        @Schema(description = "Inicio da vixencia", example = "2026-01-01T00:00:00Z") Instant vixenciaDende,
        @Schema(description = "Fin da vixencia", example = "2026-12-31T23:59:59Z")
        Instant vixenciaAta) {
    }

    @Schema(description = "Versión de coeficientes co detalle completo")
    public record VersionDetalle(
        @Schema(description = "Identificador da versión", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001") UUID acordoId,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Número da versión", example = "1") int numero,
        @Schema(description = "Tipo de coeficientes", example = "CONSTANTE") String tipo,
        @Schema(description = "Ano da versión", example = "2026") int ano,
        @Schema(description = "Inicio da vixencia", example = "2026-01-01T00:00:00Z") Instant vixenciaDende,
        @Schema(description = "Fin da vixencia", example = "2026-12-31T23:59:59Z") Instant vixenciaAta,
        @Schema(description = "Identificador da importación que a encheu", example = "0192f7c0-0000-7000-8000-000000000001")
        UUID importacionId,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {
    }

    @Schema(description = "Coeficientes dun punto")
    public record CoeficienteVista(
        @Schema(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId,
        @Schema(description = "Beta en millonésimas, en tipo CONSTANTE", example = "135464")
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer beta,
        @Schema(description = "Mes, de 1 a 12, en tipo HORARIO", example = "3")
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer mes,
        @Schema(description = "Beta por hora, de 1 a 744, en tipo HORARIO")
        @JsonInclude(JsonInclude.Include.NON_NULL) int[] betas) {
    }

    @Schema(description = "Coeficientes dunha versión")
    public record CoeficientesVista(
        @Schema(description = "Tipo de coeficientes", example = "CONSTANTE") String tipo,
        @Schema(description = "Ano da versión", example = "2026") int ano,
        @Schema(description = "Coeficientes por punto") List<CoeficienteVista> coeficientes) {
    }

    public static VersionCoeficientes dominio(UUID acordoId, UUID comunidadeId, int numero, VersionCrear corpo) {
        VersionCoeficientes.Tipo tipo = tipo(corpo.tipo());
        if (tipo == VersionCoeficientes.Tipo.CONSTANTE) {
            List<VersionCoeficientes.Constante> constantes = corpo.coeficientes().stream()
                .map(e -> {
                    if (e.beta() == null) {
                        throw new ErroApi(new ErroDominio.DatosInvalidos("beta",
                            "falta en tipo CONSTANTE"));
                    }
                    return new VersionCoeficientes.Constante(e.puntoId(), new Beta(e.beta()));
                }).toList();
            return new VersionCoeficientes(Identificadores.novo(), acordoId, comunidadeId,
                numero, tipo, corpo.ano(), corpo.vixenciaDende(), corpo.vixenciaAta(), null,
                constantes, List.of());
        }
        List<VersionCoeficientes.Mes> meses = corpo.coeficientes().stream()
            .map(e -> {
                if (e.mes() == null || e.betas() == null) {
                    throw new ErroApi(new ErroDominio.DatosInvalidos("mes",
                        "falta mes ou betas en tipo HORARIO"));
                }
                return new VersionCoeficientes.Mes(e.puntoId(), e.mes(), e.betas());
            }).toList();
        return new VersionCoeficientes(Identificadores.novo(), acordoId, comunidadeId,
            numero, tipo, corpo.ano(), corpo.vixenciaDende(), corpo.vixenciaAta(), null,
            List.of(), meses);
    }

    public static VersionResumo resumo(VersionCoeficientes version) {
        return new VersionResumo(version.id(), version.acordoId(), version.numero(),
            version.tipo().name(), version.ano(), version.vixenciaDende(),
            version.vixenciaAta());
    }

    public static VersionDetalle detalle(VersionCoeficientes version) {
        return new VersionDetalle(version.id(), version.acordoId(), version.comunidadeId(),
            version.numero(), version.tipo().name(), version.ano(), version.vixenciaDende(),
            version.vixenciaAta(), version.importacionId(),
            Map.of("self", Map.of("href", "/versions-coeficientes/" + version.id()),
                "coeficientes", Map.of("href",
                    "/versions-coeficientes/" + version.id() + "/coeficientes"),
                "exportacion", Map.of("href",
                    "/versions-coeficientes/" + version.id() + "/exportacion")));
    }

    public static CoeficientesVista coeficientes(VersionCoeficientes version, Integer mes, UUID puntoId) {
        if (version.tipo() == VersionCoeficientes.Tipo.CONSTANTE) {
            return new CoeficientesVista(version.tipo().name(), version.ano(),
                version.constantes().stream()
                    .filter(c -> puntoId == null || c.puntoId().equals(puntoId))
                    .map(c -> new CoeficienteVista(c.puntoId(), c.beta().millonésimas(), null,
                        null)).toList());
        }
        return new CoeficientesVista(version.tipo().name(), version.ano(),
            version.meses().stream()
                .filter(m -> puntoId == null || m.puntoId().equals(puntoId))
                .filter(m -> mes == null || m.mes() == mes)
                .map(m -> new CoeficienteVista(m.puntoId(), null, m.mes(), m.betas()))
                .toList());
    }

    private static VersionCoeficientes.Tipo tipo(String valor) {
        try {
            return VersionCoeficientes.Tipo.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo",
                "non é CONSTANTE nin HORARIO"));
        }
    }
}
