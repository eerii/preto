package gal.preto.reparto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.*;
import org.junit.jupiter.api.Test;

class RepartoCalculoTest {

    @Test
    void autoconsumo_limita_ao_consumo_e_o_resto_e_excedente() {
        Reparto.ResultadoSocie resultado = repartir(List.of(entrada(400_000, 25_000),
            entrada(600_000, 0)), new int[]{100_000}).getFirst();
        assertEquals(25_000, resultado.autoconsumoWh()[0]);
        assertEquals(15_000, resultado.excedenteWh()[0]);
    }

    @Test
    void consumo_maior_ca_xeracion_individual_non_deixa_excedente() {
        Reparto.ResultadoSocie resultado = repartir(List.of(entrada(400_000, 60_000),
            entrada(600_000, 0)), new int[]{100_000}).getFirst();
        assertEquals(40_000, resultado.autoconsumoWh()[0]);
        assertEquals(0, resultado.excedenteWh()[0]);
    }

    @Test
    void resto_de_redondeo_asignase_por_orde_estable() {
        Reparto.ResultadoSocie primeiro = repartir(
            List.of(entrada(500_000, 10), entrada(500_000, 10)), new int[]{3}).getFirst();
        assertEquals(2, primeiro.autoconsumoWh()[0] + primeiro.excedenteWh()[0]);
    }

    private List<Reparto.ResultadoSocie> repartir(List<RepartoService.Entrada> entradas,
        int[] xeracion) {
        return CalculoReparto.calcular(xeracion, entradas);
    }

    private RepartoService.Entrada entrada(int beta, int consumo) {
        return new RepartoService.Entrada(UUID.randomUUID(), new int[]{beta},
            new int[]{consumo});
    }
}
