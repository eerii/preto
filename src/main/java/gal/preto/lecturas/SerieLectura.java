package gal.preto.lecturas;

import gal.preto.comun.*;
import java.time.*;
import java.util.UUID;

public record SerieLectura(UUID id, SuxeitoTipo suxeitoTipo, UUID suxeitoId, int ano, int mes,
    Tipo tipo, int[] valores, Orixe orixe) {

    public enum SuxeitoTipo { PUNTO, INSTALACION }

    public enum Tipo { CONSUMO, XERACION }

    public sealed interface Orixe permits Orixe.Importada, Orixe.Manual {
        record Importada(UUID importacionId) implements Orixe {
            public Importada {
                if (importacionId == null) {
                    throw new ErroApi(new ErroDominio.DatosInvalidos("importacionId", "falta"));
                }
            }
        }
        record Manual() implements Orixe {
        }
    }

    public SerieLectura {
        if (suxeitoId == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("suxeitoId", "falta")); }
        YearMonth mesAno;
        try {
            mesAno = YearMonth.of(ano, mes);
        } catch (DateTimeException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("mes", "non é un mes válido"));
        }
        int esperadas = mesAno.lengthOfMonth() * 24;
        if (valores == null || valores.length != esperadas) {
            throw new ErroApi(new ErroDominio.SerieHorariaIncompleta(ano, esperadas));
        }
        valores = valores.clone();
        if (orixe == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("orixe", "falta")); }
    }

    public static SerieLectura manual(SuxeitoTipo suxeitoTipo, UUID suxeitoId, int ano, int mes,
        Tipo tipo, int[] valores) {
        return new SerieLectura(Identificadores.novo(), suxeitoTipo, suxeitoId, ano, mes, tipo, valores, new Orixe.Manual());
    }

    public int[] valores() { return valores.clone(); }
}
