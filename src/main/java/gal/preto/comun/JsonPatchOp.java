package gal.preto.comun;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

@Schema(description = "Operación JSON-Patch, só se admite replace")
public record JsonPatchOp(
    @Schema(description = "Operación", example = "replace") String op,
    @Schema(description = "Campo que se substitúe", example = "/nome") String path,
    @Schema(description = "Novo valor do campo", example = "Comunidade de Outes") JsonNode value) {

    public String texto() {
        if (value == null || !value.isString()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos(path, "non é texto"));
        }
        return value.asString();
    }

    public String textoOpcional() { return value == null || value.isNull() ? null : texto(); }
}
