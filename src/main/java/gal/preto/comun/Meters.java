package gal.preto.comun;

public record Meters(int valor) {

    public Meters {
        if (valor < 0) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("distancia", "non pode ser negativa"));
        }
    }
}
