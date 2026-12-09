package gal.preto.liquidacion;

import gal.preto.comun.*;
import java.time.*;
import java.util.*;

public record Liquidacion(UUID id, UUID comunidadeId, YearMonth periodo, Tipo tipo, Estado estado,
    UUID repartoId, Prezos prezosAplicados, List<LiniaLiquidacion> linias, List<Asento> asentos,
    Totais totais, Instant pechadaEn) {

    public enum Tipo { ORDINARIA, RECTIFICATIVA }

    public enum Estado { BORRADOR, PECHADA }

    public record Prezos(int enerxiaCentimosKwh, int excedenteCentimosKwh) {
        public Prezos {
            if (enerxiaCentimosKwh < 0 || excedenteCentimosKwh < 0) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("prezos", "non poden ser negativos"));
            }
        }
    }

    public record LiniaLiquidacion(UUID puntoId, WattHours consumo, WattHours autoconsumo,
        WattHours excedente, EuroCents importe) {

        public LiniaLiquidacion {
            if (puntoId == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("puntoId", "falta")); }
        }
    }

    public record Asento(UUID liquidacionRectificadaId, UUID puntoId, WattHours deltaWh,
        EuroCents deltaCentimos, String motivo) {

        public Asento {
            if (liquidacionRectificadaId == null || puntoId == null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("asento",
                    "faltan liquidación ou punto"));
            }
            if (motivo == null || motivo.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("motivo", "non pode estar baleiro"));
            }
        }
    }

    public record Totais(WattHours consumo, WattHours autoconsumo, WattHours excedente, EuroCents importe) {
    }

    public Liquidacion {
        if (comunidadeId == null || periodo == null || repartoId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("liquidacion",
                "faltan comunidade, período ou reparto"));
        }
        linias = List.copyOf(linias);
        asentos = List.copyOf(asentos);
        if (tipo == Tipo.RECTIFICATIVA && asentos.isEmpty()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("asentos",
                "unha rectificativa esixe asentos"));
        }
        if (estado == Estado.PECHADA && pechadaEn == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("pechadaEn", "falta"));
        }
        Totais suma = sumar(linias);
        if (suma.consumo().valor() != totais.consumo().valor()
            || suma.autoconsumo().valor() != totais.autoconsumo().valor()
            || suma.excedente().valor() != totais.excedente().valor()
            || suma.importe().valor() != totais.importe().valor()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("totais",
                "non coinciden coa suma das liñas"));
        }
    }

    public static Liquidacion borrador(UUID comunidadeId, YearMonth periodo, UUID repartoId,
        Prezos prezos, List<LiniaLiquidacion> linias) {
        return new Liquidacion(Identificadores.novo(), comunidadeId, periodo, Tipo.ORDINARIA,
            Estado.BORRADOR, repartoId, prezos, linias, List.of(), sumar(linias), null);
    }

    public static Liquidacion rectificativa(Liquidacion orixinal, List<Asento> asentos) {
        return new Liquidacion(Identificadores.novo(), orixinal.comunidadeId(),
            orixinal.periodo(), Tipo.RECTIFICATIVA, Estado.BORRADOR, orixinal.repartoId(),
            orixinal.prezosAplicados(), List.of(), asentos,
            new Totais(new WattHours(0), new WattHours(0), new WattHours(0), new EuroCents(0)),
            null);
    }

    public Liquidacion pechada(Instant instante) {
        return new Liquidacion(id, comunidadeId, periodo, tipo, Estado.PECHADA, repartoId,
            prezosAplicados, linias, asentos, totais, instante);
    }

    public static Totais sumar(List<LiniaLiquidacion> linias) {
        long consumo = linias.stream().mapToLong(l -> l.consumo().valor()).sum();
        long autoconsumo = linias.stream().mapToLong(l -> l.autoconsumo().valor()).sum();
        long excedente = linias.stream().mapToLong(l -> l.excedente().valor()).sum();
        long importe = linias.stream().mapToLong(l -> l.importe().valor()).sum();
        return new Totais(new WattHours(consumo), new WattHours(autoconsumo),
            new WattHours(excedente), new EuroCents(importe));
    }
}
