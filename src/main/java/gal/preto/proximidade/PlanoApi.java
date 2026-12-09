package gal.preto.proximidade;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public final class PlanoApi {

    private PlanoApi() {
    }

    @Schema(description = "Punto en UTM 29N, en metros")
    public record PuntoUtm(
        @Schema(description = "Coordenada X", example = "507727.6") double x,
        @Schema(description = "Coordenada Y", example = "4743417.9") double y) {
    }

    @Schema(description = "Edificio da instalación no plano")
    public record EdificioVista(
        @Schema(description = "Coordenada X do centroide", example = "507727.6") double utmX,
        @Schema(description = "Coordenada Y do centroide", example = "4743417.9") double utmY,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001") String rc,
        @Schema(description = "Contorna do edificio") List<List<PuntoUtm>> aneis) {
    }

    @Schema(description = "Punto de subministro no plano")
    public record PuntoPlano(
        @Schema(description = "CUPS de 22 caracteres, oculto para o código de consulta", example = "ES0021000000000001AB")
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) String cups,
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001") String rc,
        @Schema(description = "Contorna do edificio") List<List<PuntoUtm>> aneis,
        @Schema(description = "Centroide do punto en UTM 29N") PuntoUtm centroide,
        @Schema(description = "Distancia á instalación", example = "214") int distanciaMetros,
        @Schema(description = "Estado do punto", example = "ACTIVO") String estado,
        @Schema(description = "Veredicto da última validación", example = "CUMPRE") String veredicto,
        @Schema(description = "Coeficiente beta en millonésimas", example = "135464") int beta,
        @Schema(description = "Consumo medio diario en Wh", example = "9500") long consumoMedioWhDia,
        @Schema(description = "Autoconsumo medio diario en Wh", example = "3100")
        long autoconsumoMedioWhDia) {
    }

    @Schema(description = "Lugar de referencia do plano")
    public record Lugar(
        @Schema(description = "Nome do lugar", example = "Outes") String nome,
        @Schema(description = "Centroide do lugar en UTM 29N") PuntoUtm centroide,
        @Schema(description = "Distancia á instalación", example = "1320") int distanciaMetros) {
    }

    @Schema(description = "Plano UTM 29N dunha comunidade")
    public record Plano(
        @Schema(description = "Edificio da instalación") EdificioVista instalacion,
        @Schema(description = "Puntos activos coa súa contorna") List<PuntoPlano> puntos,
        @Schema(description = "Lugares de referencia") List<Lugar> lugares,
        @Schema(description = "Edificios do Catastro do arredor, como fondo") List<List<List<PuntoUtm>>> fondo) {
    }

    @Schema(description = "Edificio do Catastro máis próximo a un punto UTM")
    public record EdificioResposta(
        @Schema(description = "Referencia catastral de 14 caracteres", example = "15053001800001") String rc,
        @Schema(description = "Contorna do edificio") List<List<PuntoUtm>> aneis,
        @Schema(description = "Centroide do edificio en UTM 29N") PuntoUtm centroide,
        @Schema(description = "Distancia ao bordo do edificio", example = "6") int distanciaMetros,
        @Schema(description = "Se xa hai un punto no edificio", example = "false")
        boolean xaReclamado) {
    }
}
