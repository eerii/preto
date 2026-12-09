package gal.preto.importacion;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.*;

public final class ImportacionApi {

    private ImportacionApi() {
    }

    @Schema(description = "Descarga de produción de PVGIS")
    public record Pvgis(
        @Schema(description = "Latitude en graos", example = "42.884312") String latitude,
        @Schema(description = "Lonxitude en graos", example = "-8.54") String lonxitude,
        @Schema(description = "Potencia de pico da instalación en kWp", example = "10") int potenciaKwp,
        @Schema(description = "Ano da descarga", example = "2026") int ano) {
    }

    @Schema(description = "Importación na listaxe")
    public record ImportacionResumo(
        @Schema(description = "Identificador da importación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Fonte dos datos", example = "CSV_LECTURAS") String fonte,
        @Schema(description = "Orixe do ficheiro", example = "ficheiro local") String orixe,
        @Schema(description = "Estado da importación", example = "COMPLETADA") String estado,
        @Schema(description = "Instante da descarga", example = "2026-03-01T00:00:00Z")
        Instant descargadoEn) {
        public static ImportacionResumo de(Importacion importacion) {
            return new ImportacionResumo(importacion.id(), importacion.fonte().name(),
                importacion.orixe(), importacion.estado().name(), importacion.descargadoEn());
        }
    }

    @Schema(description = "Importación co detalle completo")
    public record ImportacionDetalle(
        @Schema(description = "Identificador da importación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Fonte dos datos", example = "CSV_LECTURAS") String fonte,
        @Schema(description = "Orixe do ficheiro", example = "ficheiro local") String orixe,
        @Schema(description = "Parámetros da importación", example = "{\"ano\":2026}") String parametros,
        @Schema(description = "Instante da descarga", example = "2026-03-01T00:00:00Z") Instant descargadoEn,
        @Schema(description = "Licenza dos datos", example = "CC-BY-4.0") String licenza,
        @Schema(description = "Versión do dato de orixe", example = "1") String versionDato,
        @Schema(description = "Estado da importación", example = "COMPLETADA") String estado,
        @Schema(description = "Filas lidas", example = "744") int filas,
        @Schema(description = "Erros por liña") java.util.List<Importacion.ErroLiña> erros,
        @Schema(description = "Ligazóns do recurso")
        @JsonProperty("_links") Map<String, Map<String, String>> links) {

        public static ImportacionDetalle de(Importacion importacion) {
            return new ImportacionDetalle(importacion.id(), importacion.fonte().name(),
                importacion.orixe(), importacion.parametros(), importacion.descargadoEn(),
                importacion.licenza(), importacion.versionDato(), importacion.estado().name(),
                importacion.filas(), importacion.erros(),
                Map.of("self", Map.of("href", "/importacions/" + importacion.id())));
        }
    }
}
