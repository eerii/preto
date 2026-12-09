package gal.preto.reparto;

public class CalculadoraNonDisponible extends RuntimeException {

    public CalculadoraNonDisponible(Throwable causa) { super(causa); }

    public CalculadoraNonDisponible(String motivo) { super(motivo); }
}
