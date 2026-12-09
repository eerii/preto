package gal.preto.reparto;

import gal.preto.comun.*;
import java.time.*;
import java.util.*;

public record Reparto(UUID id, UUID comunidadeId, YearMonth periodo, Estado estado,
    UUID versionCoeficientesId, String hashEntrada, Instant solicitadoEn,
    Orixe calculadoPor, String idRemoto, String hashResultado, List<ResultadoSocie> resultado,
    String erro) {

    public enum Estado { EN_COLA, CALCULANDO, CALCULADO, FALLIDO }

    public enum Orixe { MONOLITO, MICROSERVICIO }

    public record ResultadoSocie(UUID puntoId, int[] autoconsumoWh, int[] excedenteWh) {
        public ResultadoSocie {
            if (puntoId == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("puntoId", "falta")); }
            if (autoconsumoWh == null || excedenteWh == null
                || autoconsumoWh.length != excedenteWh.length || autoconsumoWh.length == 0) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("resultado",
                    "os dous arrays deben ter a mesma lonxitude"));
            }
            autoconsumoWh = autoconsumoWh.clone();
            excedenteWh = excedenteWh.clone();
        }
        public int[] autoconsumoWh() { return autoconsumoWh.clone(); }
        public int[] excedenteWh() { return excedenteWh.clone(); }
        public long totalAutoconsumo() { return java.util.Arrays.stream(autoconsumoWh).asLongStream().sum(); }
        public long totalExcedente() { return java.util.Arrays.stream(excedenteWh).asLongStream().sum(); }
    }

    public Reparto {
        if (comunidadeId == null || versionCoeficientesId == null || periodo == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("reparto",
                "faltan comunidade, período ou versión"));
        }
        resultado = List.copyOf(resultado);
        if (estado == Estado.CALCULADO && (hashResultado == null || hashResultado.isBlank() || resultado.isEmpty())) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("reparto",
                "CALCULADO esixe resultado e hash"));
        }
        if (estado == Estado.FALLIDO && (erro == null || erro.isBlank())) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("erro", "FALLIDO esixe motivo"));
        }
    }

    public static Reparto enCola(UUID comunidadeId, YearMonth periodo, UUID versionId,
        String hashEntrada, Instant solicitadoEn) {
        return new Reparto(Identificadores.novo(), comunidadeId, periodo, Estado.EN_COLA,
            versionId, hashEntrada, solicitadoEn, null, null, null, List.of(), null);
    }

    public Reparto calculado(List<ResultadoSocie> resultados, String hashResultado, Orixe orixe) {
        return new Reparto(id, comunidadeId, periodo, Estado.CALCULADO, versionCoeficientesId,
            hashEntrada, solicitadoEn, orixe, idRemoto, hashResultado, resultados, null);
    }

    public Reparto enColaConFallback(List<ResultadoSocie> resultados, String hashResultado) {
        return new Reparto(id, comunidadeId, periodo, Estado.EN_COLA, versionCoeficientesId,
            hashEntrada, solicitadoEn, Orixe.MONOLITO, null, hashResultado, resultados, null);
    }
}
