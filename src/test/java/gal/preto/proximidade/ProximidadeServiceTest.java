package gal.preto.proximidade;

import static org.junit.jupiter.api.Assertions.*;
import gal.preto.comun.*;
import gal.preto.instalacion.*;
import gal.preto.punto.PuntoSubministro;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ProximidadeServiceTest {

    private static final Clock RELOXO =
        Clock.fixed(Instant.parse("2026-03-01T00:00:00Z"), ZoneOffset.UTC);
    private static final double LAT = 42.880_000;
    private static final double LON = -8.540_000;

    private final ProximidadeService servizo = new ProximidadeService(RELOXO, null, null);

    @Test
    void distancia_480m_cumpre_en_v1() {
        ValidacionProximidade validacion = servizo.avaliar(instalacion(4_000_000, "15053001800001"),
            punto(metros(480), "15053001800002"), ValidacionProximidade.VersionNorma.V1,
            List.of());
        assertEquals(ValidacionProximidade.Veredicto.CUMPRE, validacion.veredicto());
    }

    @Test
    void distancia_5200m_non_cumpre() {
        assertThrows(ErroApi.class, () -> servizo.avaliar(
            instalacion(4_000_000, "15053001800001"), punto(metros(5_200), "15053001800002"),
            ValidacionProximidade.VersionNorma.V2, List.of()));
    }

    @Test
    void distancia_4600m_con_6mw_non_cumpre_en_v2() {
        assertThrows(ErroApi.class, () -> servizo.avaliar(
            instalacion(6_000_000, "15053001800001"), punto(metros(4_600), "15053001800002"),
            ValidacionProximidade.VersionNorma.V2, List.of()));
    }

    @Test
    void distancia_4600m_con_4mw_cumpre_en_v2_e_non_en_v1() {
        Instalacion instalacion = instalacion(4_000_000, "15053001800001");
        PuntoSubministro punto = punto(metros(4_600), "15053001800002");
        assertEquals(ValidacionProximidade.Veredicto.CUMPRE, servizo.avaliar(instalacion, punto,
            ValidacionProximidade.VersionNorma.V2, List.of()).veredicto());
        assertThrows(ErroApi.class, () -> servizo.avaliar(instalacion, punto,
            ValidacionProximidade.VersionNorma.V1, List.of()));
    }

    @Test
    void distancia_4600m_con_hidraulica_non_cumpre_en_v2() {
        Instalacion hidraulica = Instalacion.nova(UUID.randomUUID(), "Minicentral",
            new Tecnoloxia.Hidraulica(), List.of(), "ES0021000012345678AB12",
            Coordenadas.deGraos(LAT, LON), "15053001800001", "CT-1", null);
        assertThrows(ErroApi.class, () -> servizo.avaliar(hidraulica,
            punto(metros(4_600), "15053001800002"),
            ValidacionProximidade.VersionNorma.V2, List.of()));
    }

    @Test
    void mesma_catastral_cumpre_sen_distancia() {
        ValidacionProximidade validacion = servizo.avaliar(
            instalacion(4_000_000, "15053001800001"),
            punto(metros(50_000), "15053001800001"),
            ValidacionProximidade.VersionNorma.V1, List.of());
        assertEquals(new ValidacionProximidade.CriterioProximidade.ReferenciaCatastral(),
            validacion.viaAplicada());
    }

    @Test
    void mesmo_centro_sen_evidencia_rexeita() {
        Instalacion instalacion = instalacion(4_000_000, "15053001800001");
        assertThrows(ErroApi.class, () -> servizo.avaliar(instalacion,
            punto(metros(9_000), "15053001800002", "CT-INSTALACION"),
            ValidacionProximidade.VersionNorma.V1, List.of()));
    }

    @Test
    void distancia_utm_de_coordenadas_coñecidas() {
        int metros = servizo.distancia(Coordenadas.deGraos(42.880_000, -8.540_000),
            Coordenadas.deGraos(42.884_312, -8.540_000)).valor();
        assertEquals(480, metros, 2);
    }

    private Instalacion instalacion(long potencia, String catastral) {
        List<Instalacion.Inversor> inversores = potencia == 6_000_000
            ? List.of(Instalacion.Inversor.novo(2_000_000, "A"),
                Instalacion.Inversor.novo(2_000_000, "B"),
                Instalacion.Inversor.novo(2_000_000, "C"))
            : List.of(Instalacion.Inversor.novo(2_000_000, "A"),
                Instalacion.Inversor.novo(2_000_000, "B"));
        return Instalacion.nova(UUID.randomUUID(), "Cuberta", new Tecnoloxia.Fotovoltaica(),
            inversores, "ES0021000012345678AB12", Coordenadas.deGraos(LAT, LON), catastral,
            "CT-INSTALACION", null);
    }

    private PuntoSubministro punto(double latitude, String catastral) {
        return punto(latitude, catastral, "CT-OUTRO");
    }

    private PuntoSubministro punto(double latitude, String catastral, String centro) {
        PuntoSubministro punto = PuntoSubministro.novo(UUID.randomUUID(),
            "ES0021000012345678AB12", Coordenadas.deGraos(latitude, LON), catastral, centro,
            "Comercializadora");
        return punto;
    }

    private double metros(int distancia) {
        return LAT + distancia / 111_320.0;
    }
}
