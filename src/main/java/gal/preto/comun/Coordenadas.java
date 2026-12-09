package gal.preto.comun;

public record Coordenadas(int latitudeMicrogrados, int lonxitudeMicrogrados) {

    public Coordenadas {
        if (latitudeMicrogrados < -90_000_000 || latitudeMicrogrados > 90_000_000) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("latitude",
                "fóra de -90 a 90 graos"));
        }
        if (lonxitudeMicrogrados < -180_000_000 || lonxitudeMicrogrados > 180_000_000) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("lonxitude",
                "fóra de -180 a 180 graos"));
        }
    }

    public static Coordenadas deGraos(double latitude, double lonxitude) {
        return new Coordenadas((int) Math.round(latitude * 1_000_000), (int) Math.round(lonxitude * 1_000_000));
    }

    public double latitude() { return latitudeMicrogrados / 1_000_000.0; }

    public double lonxitude() { return lonxitudeMicrogrados / 1_000_000.0; }
}
