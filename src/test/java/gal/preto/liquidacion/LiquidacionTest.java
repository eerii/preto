package gal.preto.liquidacion;

import static org.junit.jupiter.api.Assertions.*;
import gal.preto.comun.*;
import java.time.YearMonth;
import java.util.*;
import org.junit.jupiter.api.Test;

class LiquidacionTest {

    @Test
    void totais_derivan_das_linas() {
        Liquidacion liquidacion = Liquidacion.borrador(UUID.randomUUID(), YearMonth.of(2026, 3),
            UUID.randomUUID(), new Liquidacion.Prezos(18, 8),
            List.of(linia(1_000, 500, 100), linia(2_000, 1_000, 200)));
        assertEquals(3_000, liquidacion.totais().consumo().valor());
        assertEquals(1_500, liquidacion.totais().autoconsumo().valor());
        assertEquals(300, liquidacion.totais().excedente().valor());
    }

    @Test
    void totais_incorrectos_rexeitados() {
        Liquidacion.Totais malos = new Liquidacion.Totais(new WattHours(1), new WattHours(0),
            new WattHours(0), new EuroCents(0));
        assertThrows(ErroApi.class, () -> new Liquidacion(UUID.randomUUID(), UUID.randomUUID(),
            YearMonth.of(2026, 3), Liquidacion.Tipo.ORDINARIA, Liquidacion.Estado.BORRADOR,
            UUID.randomUUID(), new Liquidacion.Prezos(18, 8),
            List.of(linia(1_000, 500, 100)), List.of(), malos, null));
    }

    private Liquidacion.LiniaLiquidacion linia(long consumo, long autoconsumo, long excedente) {
        return new Liquidacion.LiniaLiquidacion(UUID.randomUUID(), new WattHours(consumo),
            new WattHours(autoconsumo), new WattHours(excedente), new EuroCents(0));
    }
}
