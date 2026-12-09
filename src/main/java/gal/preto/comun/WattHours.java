package gal.preto.comun;

public record WattHours(long valor) {

    public WattHours {
        if (valor < 0) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("enerxía", "non pode ser negativa"));
        }
    }

    public WattHours mais(WattHours outro) { return new WattHours(valor + outro.valor); }
}
