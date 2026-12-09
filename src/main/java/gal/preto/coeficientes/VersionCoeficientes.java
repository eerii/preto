package gal.preto.coeficientes;

import gal.preto.comun.*;
import java.time.*;
import java.util.*;

public record VersionCoeficientes(UUID id, UUID acordoId, UUID comunidadeId, int numero, Tipo tipo,
    int ano, Instant vixenciaDende, Instant vixenciaAta, UUID importacionId,
    List<Constante> constantes, List<Mes> meses) {

    public enum Tipo { CONSTANTE, HORARIO }

    public record Constante(UUID puntoId, Beta beta) {
        public Constante {
            if (puntoId == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("puntoId", "falta")); }
        }
    }

    public record Mes(UUID puntoId, int mes, int[] betas) {
        public Mes {
            if (puntoId == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("puntoId", "falta")); }
            if (mes < 1 || mes > 12) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("mes", "fóra de 1 a 12"));
            }
            if (betas == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("betas", "faltan")); }
            for (int beta : betas) {
                if (beta < 0 || beta > 1_000_000) {
                    throw new ErroApi(new ErroDominio.CoeficienteForaDeRango(beta));
                }
            }
            betas = betas.clone();
        }
        public int[] betas() { return betas.clone(); }
    }

    public VersionCoeficientes {
        if (acordoId == null || comunidadeId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("version",
                "faltan acordo ou comunidade"));
        }
        if (numero < 1) { throw new ErroApi(new ErroDominio.DatosInvalidos("numero", "debe ser positivo")); }
        if (vixenciaDende == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("vixenciaDende", "falta"));
        }
        if (vixenciaAta != null && !vixenciaAta.isAfter(vixenciaDende)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("vixenciaAta",
                "non é posterior a vixenciaDende"));
        }
        constantes = List.copyOf(constantes);
        meses = List.copyOf(meses);
        boolean tenConstantes = !constantes.isEmpty();
        boolean tenMeses = !meses.isEmpty();
        if (tipo == Tipo.CONSTANTE && (!tenConstantes || tenMeses)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo",
                "CONSTANTE esixe coeficientes por punto e ningún mes"));
        }
        if (tipo == Tipo.HORARIO && (!tenMeses || tenConstantes)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo",
                "HORARIO esixe coeficientes por punto e mes"));
        }
    }

    public int[] betasDoMes(UUID puntoId, int mes) {
        if (tipo == Tipo.CONSTANTE) {
            int beta = constantes.stream().filter(c -> c.puntoId().equals(puntoId))
                .mapToInt(c -> c.beta().millonésimas()).findFirst().orElse(0);
            int horas = YearMonth.of(ano, mes).lengthOfMonth() * 24;
            int[] betas = new int[horas];
            java.util.Arrays.fill(betas, beta);
            return betas;
        }
        return meses.stream()
            .filter(m -> m.puntoId().equals(puntoId) && m.mes() == mes)
            .findFirst().map(Mes::betas).orElseThrow(() ->
                new ErroApi(new ErroDominio.SerieHorariaIncompleta(ano, 0)));
    }
}
