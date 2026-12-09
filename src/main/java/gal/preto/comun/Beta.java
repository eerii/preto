package gal.preto.comun;

public record Beta(int millonésimas) {

    public Beta {
        if (millonésimas < 0 || millonésimas > 1_000_000) {
            throw new ErroApi(new ErroDominio.CoeficienteForaDeRango(millonésimas));
        }
    }
}
