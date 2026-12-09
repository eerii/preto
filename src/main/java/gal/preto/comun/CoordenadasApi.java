package gal.preto.comun;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Coordenadas en graos decimais, EPSG:4326")
public record CoordenadasApi(
    @Schema(description = "Latitude en graos", example = "42.884312") double latitude,
    @Schema(description = "Lonxitude en graos", example = "-8.54") double lonxitude) {

    public static CoordenadasApi de(Coordenadas coordenadas) {
        return new CoordenadasApi(coordenadas.latitude(), coordenadas.lonxitude());
    }

    public Coordenadas aDominio() { return Coordenadas.deGraos(latitude, lonxitude); }
}
