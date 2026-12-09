package gal.preto.proximidade;

import java.util.List;

public interface CatastroEdificios {

    Edificio edificioMaisProximo(int utmX, int utmY);

    default List<Edificio> fondo(int minX, int minY, int maxX, int maxY) { return List.of(); }

    static List<int[]> teselasFondo(double x, double y) {
        int cx = (int) Math.floor(x);
        int cy = (int) Math.floor(y);
        List<int[]> teselas = new java.util.ArrayList<>();
        for (int dx = -900; dx < 900; dx += 600) {
            for (int dy = -600; dy < 600; dy += 600) {
                teselas.add(new int[]{cx + dx, cy + dy, cx + dx + 600, cy + dy + 600});
            }
        }
        return teselas;
    }

    static String claveFondo(int minX, int minY, int maxX, int maxY) {
        return "fondo:" + minX + "," + minY + "," + maxX + "," + maxY;
    }

    record Punto(double x, double y) {
    }

    record Edificio(String rc, List<List<Punto>> aneis, Punto centroide, int distanciaMetros) {
        public Edificio {
            if (rc == null || rc.length() < 14) { throw new IllegalArgumentException("RC curta"); }
            aneis = List.copyOf(aneis);
        }
    }
}
