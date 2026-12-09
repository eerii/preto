package gal.preto.instalacion;

import com.fasterxml.jackson.annotation.JsonProperty;
import gal.preto.comun.CoordenadasApi;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;

public final class InstalacionApi {

    private InstalacionApi() {
    }

    @Schema(description = "Datos para crear ou substituír unha instalación")
    public record InstalacionDatos(
        @Schema(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @NotNull UUID comunidadeId,
        @Schema(description = "Nome da instalación", example = "Cuberta do albergue")
        @NotBlank String nome,
        @Schema(description = "Tecnoloxía de xeración", example = "FOTOVOLTAICA")
        @NotBlank String tecnoloxia,
        @Schema(description = "Inversores da instalación") @NotNull List<InversorEntrada> inversores,
        @Schema(description = "CUPS de 22 caracteres da xeración", example = "ES0021000012345678AB12")
        @NotBlank @Pattern(regexp = ".{22}") String cupsXeracion,
        @Schema(description = "Coordenadas en graos decimais") @NotNull CoordenadasApi coordenadas,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001")
        String referenciaCatastral,
        @Schema(description = "Centro de transformación", example = "CT-MEIXIDE") String centroTransformacion,
        @Schema(description = "Data de posta en servizo", example = "2026-02-01") LocalDate postaEnServizoEn
    ) {
    }

    @Schema(description = "Inversor na petición")
    public record InversorEntrada(
        @Schema(description = "Potencia máxima en W", example = "2000000") long potenciaMaximaW,
        @Schema(description = "Modelo do inversor", example = "Inversor de proba") String modelo) {
    }

    @Schema(description = "Inversor na resposta")
    public record InversorVista(
        @Schema(description = "Identificador do inversor", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Potencia máxima en W", example = "2000000") long potenciaMaximaW,
        @Schema(description = "Modelo do inversor", example = "Inversor de proba") String modelo) {
    }

    @Schema(description = "Instalación na listaxe")
    public record InstalacionResumo(
        @Schema(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Nome da instalación", example = "Cuberta do albergue") String nome,
        @Schema(description = "Tecnoloxía de xeración", example = "FOTOVOLTAICA") String tecnoloxia,
        @Schema(description = "Potencia instalada en W", example = "2000000") long potenciaInstaladaW,
        @Schema(description = "Estado da instalación", example = "ACTIVA") String estado) {

        public static InstalacionResumo de(InstalacionRepository.InstalacionLista instalacion) {
            return new InstalacionResumo(instalacion.id(), instalacion.comunidadeId(), instalacion.nome(),
                instalacion.tecnoloxia(), instalacion.potenciaInstaladaW(), instalacion.estado());
        }
    }

    @Schema(description = "Instalación co detalle completo")
    public record InstalacionDetalle(
        @Schema(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Identificador da comunidade",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID comunidadeId,
        @Schema(description = "Nome da instalación", example = "Cuberta do albergue") String nome,
        @Schema(description = "Tecnoloxía de xeración", example = "FOTOVOLTAICA") String tecnoloxia,
        @Schema(description = "Inversores da instalación") List<InversorVista> inversores,
        @Schema(description = "Potencia instalada en W", example = "2000000") long potenciaInstaladaW,
        @Schema(description = "CUPS de 22 caracteres da xeración", example = "ES0021000012345678AB12")
        String cupsXeracion,
        @Schema(description = "Coordenadas en graos decimais") CoordenadasApi coordenadas,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001")
        String referenciaCatastral,
        @Schema(description = "Centro de transformación", example = "CT-MEIXIDE") String centroTransformacion,
        @Schema(description = "Data de posta en servizo", example = "2026-02-01") LocalDate postaEnServizoEn,
        @Schema(description = "Estado da instalación", example = "ACTIVA") String estado,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static InstalacionDetalle de(Instalacion instalacion) {
            return new InstalacionDetalle(instalacion.id(), instalacion.comunidadeId(), instalacion.nome(),
                instalacion.tecnoloxia().codigo(),
                instalacion.inversores().stream()
                    .map(i -> new InversorVista(i.id(), i.potenciaMaximaW(), i.modelo())).toList(),
                instalacion.potenciaInstaladaW(), instalacion.cupsXeracion(),
                CoordenadasApi.de(instalacion.coordenadas()),
                instalacion.referenciaCatastral(), instalacion.centroTransformacion(),
                instalacion.postaEnServizoEn(), instalacion.estado().name(),
                Map.of("self", Map.of("href", "/instalacions/" + instalacion.id()),
                    "comunidade", Map.of("href",
                        "/comunidades/" + instalacion.comunidadeId()),
                    "series-lectura", Map.of("href",
                        "/instalacions/" + instalacion.id() + "/series-lectura")));
        }
    }

    public static Instalacion dominio(InstalacionDatos datos) {
        List<Instalacion.Inversor> inversores = datos.inversores().stream()
            .map(i -> Instalacion.Inversor.novo(i.potenciaMaximaW(), i.modelo()))
            .toList();
        return Instalacion.nova(datos.comunidadeId(), datos.nome(),
            Tecnoloxia.deCodigo(datos.tecnoloxia()), inversores, datos.cupsXeracion(),
            datos.coordenadas().aDominio(), datos.referenciaCatastral(),
            datos.centroTransformacion(), datos.postaEnServizoEn());
    }
}
