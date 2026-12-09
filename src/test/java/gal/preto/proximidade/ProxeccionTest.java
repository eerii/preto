package gal.preto.proximidade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import gal.preto.comun.Coordenadas;
import java.time.Clock;
import org.junit.jupiter.api.Test;

class ProxeccionTest {

    private final ProximidadeService servizo =
        new ProximidadeService(Clock.systemUTC(), null, null);

    @Test
    void biblioteca_utm29n() {
        comprobar(42.843300164447406, -8.907880025045966, 507527.6, 4743417.9);
    }

    @Test
    void ceip_utm29n() {
        comprobar(42.84010021883153, -8.906340469898755, 507653.8, 4743062.7);
    }

    @Test
    void ies_utm29n() {
        comprobar(42.843120353614516, -8.912859768627179, 507120.7, 4743397.5);
    }

    @Test
    void distancias_de_referencia() {
        assertEquals(377, distancia(507527.6, 4743417.9, 507653.8, 4743062.7), 1);
        assertEquals(407, distancia(507527.6, 4743417.9, 507120.7, 4743397.5), 1);
        assertEquals(566, distancia(507527.6, 4743417.9, 507020.7, 4743669.4), 1);
    }

    @Test
    void ida_e_volta_a_utm() {
        Coordenadas orixe = Coordenadas.deGraos(42.843300164447406, -8.907880025045966);
        double[] utm = servizo.utm(orixe);
        Coordenadas volta = servizo.coordenadasDesdeUtm(utm[0], utm[1]);
        assertEquals(orixe.latitude(), volta.latitude(), 0.000001);
        assertEquals(orixe.lonxitude(), volta.lonxitude(), 0.000001);
    }

    private void comprobar(double latitude, double lonxitude, double x, double y) {
        double[] utm = servizo.utm(Coordenadas.deGraos(latitude, lonxitude));
        assertEquals(x, utm[0], 1.0);
        assertEquals(y, utm[1], 1.0);
    }

    private double distancia(double x1, double y1, double x2, double y2) {
        return Math.hypot(x1 - x2, y1 - y2);
    }
}
