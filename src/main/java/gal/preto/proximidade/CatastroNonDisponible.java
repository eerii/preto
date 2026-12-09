package gal.preto.proximidade;

public class CatastroNonDisponible extends RuntimeException {

    public CatastroNonDisponible(String motivo) { super(motivo); }

    public CatastroNonDisponible(Throwable causa) { super(causa); }
}
