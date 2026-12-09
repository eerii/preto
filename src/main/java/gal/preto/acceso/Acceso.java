package gal.preto.acceso;

import java.util.UUID;

public record Acceso(UUID comunidadeId, UUID puntoId, Capacidade capacidade) {

    public enum Capacidade { XESTION, CONSULTA, PUNTO, RECUPERACION }

    public boolean xestion() { return capacidade == Capacidade.XESTION; }

    public boolean consulta() { return capacidade == Capacidade.CONSULTA; }

    public boolean punto() { return capacidade == Capacidade.PUNTO; }
}
