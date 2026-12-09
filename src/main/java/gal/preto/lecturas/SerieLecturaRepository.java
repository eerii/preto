package gal.preto.lecturas;

import gal.preto.comun.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class SerieLecturaRepository {

    private final NamedParameterJdbcOperations jdbc;

    public SerieLecturaRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(SerieLectura serie) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", serie.id());
        valores.put("suxeitoTipo", serie.suxeitoTipo().name());
        valores.put("suxeitoId", serie.suxeitoId());
        valores.put("ano", serie.ano());
        valores.put("mes", serie.mes());
        valores.put("tipo", serie.tipo().name());
        valores.put("valores", texto(serie.valores()));
        valores.put("importacion", serie.orixe()
            instanceof SerieLectura.Orixe.Importada importada ? importada.importacionId() : null);
        jdbc.update("""
            INSERT INTO serie_lectura
                (id, suxeito_tipo, suxeito_id, ano, mes, tipo, valores, importacion_id)
            VALUES (:id, :suxeitoTipo, :suxeitoId, :ano, :mes, :tipo, :valores, :importacion)
            ON CONFLICT (suxeito_tipo, suxeito_id, ano, mes, tipo) DO UPDATE
                SET valores = EXCLUDED.valores, importacion_id = EXCLUDED.importacion_id
            """, valores);
    }

    public SerieLectura porMes(SerieLectura.SuxeitoTipo suxeitoTipo, UUID suxeitoId, int ano,
        int mes, SerieLectura.Tipo tipo) {
        List<SerieLectura> series = jdbc.query("""
            SELECT * FROM serie_lectura
            WHERE suxeito_tipo = :suxeitoTipo AND suxeito_id = :suxeitoId
              AND ano = :ano AND mes = :mes AND tipo = :tipo
            """, Map.of("suxeitoTipo", suxeitoTipo.name(), "suxeitoId", suxeitoId,
            "ano", ano, "mes", mes, "tipo", tipo.name()), (fila, numero) -> new SerieLectura(
            fila.getObject("id", UUID.class),
            SerieLectura.SuxeitoTipo.valueOf(fila.getString("suxeito_tipo")),
            fila.getObject("suxeito_id", UUID.class), fila.getInt("ano"), fila.getInt("mes"),
            SerieLectura.Tipo.valueOf(fila.getString("tipo")), numeros(fila.getString("valores")),
            fila.getObject("importacion_id", UUID.class) == null
                ? new SerieLectura.Orixe.Manual()
                : new SerieLectura.Orixe.Importada(
                    fila.getObject("importacion_id", UUID.class))));
        if (series.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A serie")); }
        return series.getFirst();
    }

    public SerieLectura porPunto(UUID puntoId, int ano, int mes) {
        return porMes(SerieLectura.SuxeitoTipo.PUNTO, puntoId, ano, mes, SerieLectura.Tipo.CONSUMO);
    }

    public boolean usadaEnPechada(SerieLectura.SuxeitoTipo suxeitoTipo, UUID suxeitoId, int ano, int mes) {
        String periodo = "%04d-%02d".formatted(ano, mes);
        Long total;
        if (suxeitoTipo == SerieLectura.SuxeitoTipo.PUNTO) {
            total = jdbc.queryForObject("""
                SELECT count(*) FROM linia_liquidacion l
                JOIN liquidacion li ON li.id = l.liquidacion_id
                WHERE li.estado = 'PECHADA' AND li.periodo = :periodo AND l.punto_id = :id
                """, Map.of("periodo", periodo, "id", suxeitoId), Long.class);
        } else {
            total = jdbc.queryForObject("""
                SELECT count(*) FROM liquidacion li
                JOIN instalacion i ON i.comunidade_id = li.comunidade_id
                WHERE li.estado = 'PECHADA' AND li.periodo = :periodo AND i.id = :id
                """, Map.of("periodo", periodo, "id", suxeitoId), Long.class);
        }
        return total != null && total > 0;
    }

    public void borrar(SerieLectura.SuxeitoTipo suxeitoTipo, UUID suxeitoId, int ano, int mes) {
        jdbc.update("""
            DELETE FROM serie_lectura
            WHERE suxeito_tipo = :suxeitoTipo AND suxeito_id = :suxeitoId
              AND ano = :ano AND mes = :mes
            """, Map.of("suxeitoTipo", suxeitoTipo.name(), "suxeitoId", suxeitoId,
            "ano", ano, "mes", mes));
    }

    public static String texto(int[] valores) {
        StringJoiner xuntos = new StringJoiner(",");
        for (int valor : valores) { xuntos.add(Integer.toString(valor)); }
        return xuntos.toString();
    }

    public static int[] numeros(String texto) {
        if (texto == null || texto.isBlank()) { return new int[0]; }
        String[] partes = texto.split(",");
        int[] valores = new int[partes.length];
        for (int i = 0; i < partes.length; i++) { valores[i] = Integer.parseInt(partes[i]); }
        return valores;
    }
}
