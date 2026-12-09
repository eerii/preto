package gal.preto.reparto;

import gal.preto.comun.*;
import java.util.*;

public final class CalculoReparto {

    private CalculoReparto() {
    }

    public static List<Reparto.ResultadoSocie> calcular(int[] xeracion, List<RepartoService.Entrada> entradas) {
        int puntos = entradas.size();
        int[][] betas = new int[puntos][];
        int[][] consumos = new int[puntos][];
        int[][] autoconsumo = new int[puntos][xeracion.length];
        int[][] excedente = new int[puntos][xeracion.length];
        for (int i = 0; i < puntos; i++) {
            betas[i] = entradas.get(i).betas();
            consumos[i] = entradas.get(i).consumo();
            if (betas[i].length != xeracion.length || consumos[i].length != xeracion.length) {
                throw new ErroApi(new ErroDominio.SerieHorariaIncompleta(0, xeracion.length));
            }
        }
        long[] individuais = new long[puntos];
        for (int hora = 0; hora < xeracion.length; hora++) {
            long suma = 0;
            for (int i = 0; i < puntos; i++) {
                individuais[i] = (long) xeracion[hora] * betas[i][hora] / 1_000_000;
                suma += individuais[i];
            }
            for (int i = 0; suma < xeracion[hora]; i = (i + 1) % puntos, suma++) { individuais[i]++; }
            for (int i = 0; i < puntos; i++) {
                autoconsumo[i][hora] = (int) Math.min(consumos[i][hora], individuais[i]);
                excedente[i][hora] = (int) (individuais[i] - autoconsumo[i][hora]);
            }
        }
        List<Reparto.ResultadoSocie> resultado = new ArrayList<>();
        for (int i = 0; i < puntos; i++) {
            resultado.add(new Reparto.ResultadoSocie(entradas.get(i).puntoId(), autoconsumo[i],
                excedente[i]));
        }
        comprobarInvariante(resultado, xeracion);
        return resultado;
    }

    private static void comprobarInvariante(List<Reparto.ResultadoSocie> resultado, int[] xeracion) {
        for (int hora = 0; hora < xeracion.length; hora++) {
            long suma = 0;
            for (Reparto.ResultadoSocie socie : resultado) {
                suma += socie.autoconsumoWh()[hora] + socie.excedenteWh()[hora];
            }
            if (suma != xeracion[hora]) {
                throw new ErroApi(new ErroDominio.InvarianteEnerxia(
                    "Hora " + (hora + 1) + ": " + suma + " Wh fronte a " + xeracion[hora]));
            }
        }
    }
}
