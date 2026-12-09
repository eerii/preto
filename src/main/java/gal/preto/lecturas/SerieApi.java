package gal.preto.lecturas;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public final class SerieApi {

    private SerieApi() {
    }

    @Schema(description = "Serie horaria dun mes")
    public record SerieValores(
        @Schema(description = "Tipo de serie", example = "CONSUMO") String tipo,
        @Schema(description = "Valores horarios en Wh, de 1 a 744") int[] valores) {
    }

    @Schema(description = "Substitución manual dun mes da serie")
    public record SerieGardar(
        @Schema(description = "Tipo de serie", example = "CONSUMO") @NotNull String tipo,
        @Schema(description = "Valores horarios en Wh, de 1 a 744") @NotNull int[] valores) {
    }
}
