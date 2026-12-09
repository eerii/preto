package gal.preto.proximidade;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class CatastroCacheRepository {

    private final NamedParameterJdbcOperations jdbc;

    public CatastroCacheRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public CatastroEdificios.Edificio porBbox(String bbox) {
        List<Map<String, Object>> filas = jdbc.queryForList(
            "SELECT rc, anel FROM edificio_catastro WHERE bbox = :bbox", Map.of("bbox", bbox));
        return filas.isEmpty() ? null : desdeTexto((String) filas.getFirst().get("rc"),
            (String) filas.getFirst().get("anel"), 0);
    }

    public CatastroEdificios.Edificio porRc(String rc) {
        List<Map<String, Object>> filas = jdbc.queryForList(
            "SELECT rc, anel FROM edificio_catastro WHERE rc = :rc ORDER BY consultado_en DESC LIMIT 1",
            Map.of("rc", rc));
        return filas.isEmpty() ? null : desdeTexto(rc, (String) filas.getFirst().get("anel"), 0);
    }

    public void gardar(String bbox, CatastroEdificios.Edificio edificio) {
        jdbc.update("""
            INSERT INTO edificio_catastro (bbox, rc, anel, consultado_en, fonte)
            VALUES (:bbox, :rc, :anel, :agora, 'WFS')
            ON CONFLICT (bbox) DO NOTHING
            """, Map.of("bbox", bbox, "rc", edificio.rc(),
            "anel", texto(edificio.aneis()), "agora", Timestamp.from(Instant.now())));
    }

    public List<CatastroEdificios.Edificio> fondo(String bbox) {
        return jdbc.query("""
            SELECT rc, anel FROM edificio_fondo WHERE bbox = :bbox ORDER BY rc
            """, Map.of("bbox", bbox), (fila, numero) -> desdeTexto(fila.getString("rc"),
            fila.getString("anel"), 0));
    }

    public void gardarFondo(String bbox, List<CatastroEdificios.Edificio> edificios) {
        Timestamp agora = Timestamp.from(Instant.now());
        Map<String, Object>[] filas = edificios.stream()
            .map(e -> Map.<String, Object>of("bbox", bbox, "rc", e.rc(),
                "anel", texto(e.aneis()), "agora", agora))
            .toArray(Map[]::new);
        jdbc.batchUpdate("""
            INSERT INTO edificio_fondo (bbox, rc, anel, consultado_en)
            VALUES (:bbox, :rc, :anel, :agora)
            ON CONFLICT (bbox, rc) DO NOTHING
            """, filas);
    }

    static String texto(List<List<CatastroEdificios.Punto>> aneis) {
        StringBuilder texto = new StringBuilder();
        for (List<CatastroEdificios.Punto> anel : aneis) {
            if (!texto.isEmpty()) { texto.append('|'); }
            for (CatastroEdificios.Punto punto : anel) {
                if (!texto.isEmpty() && texto.charAt(texto.length() - 1) != '|') { texto.append(';'); }
                texto.append(punto.x()).append(':').append(punto.y());
            }
        }
        return texto.toString();
    }

    static CatastroEdificios.Edificio desdeTexto(String rc, String texto, int distancia) {
        List<List<CatastroEdificios.Punto>> aneis = new ArrayList<>();
        for (String anelTexto : texto.split("\\|")) {
            List<CatastroEdificios.Punto> puntos = new ArrayList<>();
            for (String puntoTexto : anelTexto.split(";")) {
                String[] xy = puntoTexto.split(":");
                if (xy.length == 2) {
                    puntos.add(new CatastroEdificios.Punto(Double.parseDouble(xy[0]),
                        Double.parseDouble(xy[1])));
                }
            }
            if (!puntos.isEmpty()) { aneis.add(puntos); }
        }
        CatastroEdificios.Punto centroide = new CatastroEdificios.Punto(0, 0);
        if (!aneis.isEmpty()) {
            double x = 0;
            double y = 0;
            for (CatastroEdificios.Punto punto : aneis.getFirst()) {
                x += punto.x();
                y += punto.y();
            }
            centroide = new CatastroEdificios.Punto(x / aneis.getFirst().size(),
                y / aneis.getFirst().size());
        }
        return new CatastroEdificios.Edificio(rc, aneis, centroide, distancia);
    }
}
