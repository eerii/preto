package gal.preto.comun;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

public final class Periodo {

    private Periodo() {
    }

    public static YearMonth de(String valor) {
        if (valor == null || !valor.matches("[0-9]{4}-[0-9]{2}")) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("periodo", "non é AAAA-MM"));
        }
        try {
            return YearMonth.parse(valor);
        } catch (DateTimeParseException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("periodo", "non é AAAA-MM"));
        }
    }

    public static String texto(YearMonth periodo) { return periodo.toString(); }
}
