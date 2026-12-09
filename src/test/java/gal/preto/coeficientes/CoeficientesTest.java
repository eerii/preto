package gal.preto.coeficientes;

import static org.junit.jupiter.api.Assertions.*;
import gal.preto.comun.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CoeficientesTest {

    private final CoeficientesService servizo = new CoeficientesService();

    @Test
    void recepcion_dia_10_activa_o_mes_seguinte() {
        assertEquals(Instant.parse("2026-04-01T00:00:00Z"),
            servizo.activacion(Instant.parse("2026-03-10T18:00:00Z")));
    }

    @Test
    void recepcion_dia_11_activa_o_segundo_mes() {
        assertEquals(Instant.parse("2026-05-01T00:00:00Z"),
            servizo.activacion(Instant.parse("2026-03-11T09:00:00Z")));
    }

    @Test
    void suma_exacta_por_hora_aceptada() {
        UUID un = UUID.randomUUID();
        UUID dous = UUID.randomUUID();
        VersionCoeficientes version = horaria(un, dous, 600_000, 400_000);
        servizo.validar(version, Set.of(un, dous));
    }

    @Test
    void suma_999999_rexeitada() {
        UUID un = UUID.randomUUID();
        UUID dous = UUID.randomUUID();
        VersionCoeficientes version = horaria(un, dous, 599_999, 400_000);
        assertThrows(ErroApi.class, () -> servizo.validar(version, Set.of(un, dous)));
    }

    @Test
    void beta_negativo_rexeitado() {
        assertThrows(ErroApi.class, () -> new Beta(-1));
    }

    @Test
    void beta_maior_ca_unidade_rexeitado() {
        assertThrows(ErroApi.class, () -> new Beta(1_000_001));
    }

    @Test
    void ficheiro_con_solo_un_punto_rexeitado() {
        UUID un = UUID.randomUUID();
        UUID dous = UUID.randomUUID();
        VersionCoeficientes version = horaria(un, un, 600_000, 400_000);
        assertThrows(ErroApi.class, () -> servizo.validar(version, Set.of(un, dous)));
    }

    private VersionCoeficientes horaria(UUID un, UUID dous, int betaUn, int betaDous) {
        List<VersionCoeficientes.Mes> meses = new ArrayList<>();
        for (int mes = 1; mes <= 12; mes++) {
            int horas = YearMonth.of(2026, mes).lengthOfMonth() * 24;
            int[] unha = new int[horas];
            int[] outra = new int[horas];
            java.util.Arrays.fill(unha, betaUn);
            java.util.Arrays.fill(outra, betaDous);
            meses.add(new VersionCoeficientes.Mes(un, mes, unha));
            meses.add(new VersionCoeficientes.Mes(dous, mes, outra));
        }
        return new VersionCoeficientes(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            1, VersionCoeficientes.Tipo.HORARIO, 2026,
            Instant.parse("2026-01-01T00:00:00Z"), null, null, List.of(), meses);
    }
}
