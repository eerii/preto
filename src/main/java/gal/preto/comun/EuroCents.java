package gal.preto.comun;

public record EuroCents(long valor) {

    public EuroCents mais(EuroCents outro) { return new EuroCents(valor + outro.valor); }
}
