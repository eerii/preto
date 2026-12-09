package gal.preto.punto;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class PuntoRepository {

    private final NamedParameterJdbcOperations jdbc;

    public PuntoRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(PuntoSubministro punto) {
        jdbc.update("""
            INSERT INTO punto_subministro (id, comunidade_id, cups, latitude_micro,
                lonxitude_micro, referencia_catastral, centro_transformacion, comercializadora,
                estado, motivo_estado)
            VALUES (:id, :comunidade, :cups, :latitude, :lonxitude, :referencia, :centro,
                :comercializadora, :estado, :motivo)
            """, parametros(punto));
    }

    public void actualizar(PuntoSubministro punto) {
        jdbc.update("""
            UPDATE punto_subministro SET latitude_micro = :latitude,
                lonxitude_micro = :lonxitude, referencia_catastral = :referencia,
                centro_transformacion = :centro, comercializadora = :comercializadora,
                estado = :estado, motivo_estado = :motivo
            WHERE id = :id
            """, parametros(punto));
    }

    public PuntoSubministro porId(UUID id) {
        List<PuntoSubministro> puntos = jdbc.query(
            "SELECT * FROM punto_subministro WHERE id = :id", Map.of("id", id),
            (fila, numero) -> mapear(fila));
        if (puntos.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("O punto de subministro")); }
        return puntos.getFirst();
    }

    public PuntoSubministro porCups(String cups) {
        List<PuntoSubministro> puntos = jdbc.query(
            "SELECT * FROM punto_subministro WHERE cups = :cups", Map.of("cups", cups),
            (fila, numero) -> mapear(fila));
        if (puntos.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("O punto de subministro")); }
        return puntos.getFirst();
    }

    public List<PuntoLista> listar(UUID comunidadeId, String estado, String cups, String q, Paxinacion pax) {
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, estado, cups, q, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM punto_subministro " + onde + " ORDER BY " + columna(pax)
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            parametros, (fila, numero) -> lista(fila));
    }

    public long contar(UUID comunidadeId, String estado, String cups, String q) {
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, estado, cups, q, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM punto_subministro " + onde,
            parametros, Long.class);
        return total == null ? 0 : total;
    }

    public boolean existeCups(String cups) {
        Integer total = jdbc.queryForObject(
            "SELECT count(*) FROM punto_subministro WHERE cups = :cups", Map.of("cups", cups),
            Integer.class);
        return total != null && total > 0;
    }

    public List<UUID> activosNaComunidade(UUID comunidadeId) {
        return jdbc.queryForList("""
            SELECT id FROM punto_subministro WHERE comunidade_id = :comunidade
              AND estado = 'ACTIVO'
            """, Map.of("comunidade", comunidadeId), UUID.class);
    }

    public boolean existeRc(UUID comunidadeId, String rc) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM punto_subministro
            WHERE comunidade_id = :comunidade AND referencia_catastral = :rc
            """, Map.of("comunidade", comunidadeId, "rc", rc), Integer.class);
        return total != null && total > 0;
    }

    public boolean tenHistoria(UUID id) {
        Long total = jdbc.queryForObject("""
            SELECT (SELECT count(*) FROM serie_lectura WHERE suxeito_id = :id)
                 + (SELECT count(*) FROM linia_liquidacion WHERE punto_id = :id)
            """, Map.of("id", id), Long.class);
        return total != null && total > 0;
    }

    public void borrar(UUID id) {
        jdbc.update("DELETE FROM punto_subministro WHERE id = :id", Map.of("id", id));
    }

    public Map<UUID, String> cups(java.util.Collection<UUID> ids) {
        if (ids.isEmpty()) { return Map.of(); }
        Map<UUID, String> cups = new HashMap<>();
        jdbc.query("SELECT id, cups FROM punto_subministro WHERE id IN (:ids)",
            Map.of("ids", ids), fila -> {
                cups.put(fila.getObject("id", UUID.class), fila.getString("cups"));
            });
        return cups;
    }

    private Map<String, Object> parametros(PuntoSubministro punto) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", punto.id());
        valores.put("comunidade", punto.comunidadeId());
        valores.put("cups", punto.cups());
        valores.put("latitude", punto.coordenadas().latitudeMicrogrados());
        valores.put("lonxitude", punto.coordenadas().lonxitudeMicrogrados());
        valores.put("referencia", punto.referenciaCatastral());
        valores.put("centro", punto.centroTransformacion());
        valores.put("comercializadora", punto.comercializadora());
        valores.put("estado", punto.estado().name());
        valores.put("motivo", punto.motivoEstado());
        return valores;
    }

    private String onde(UUID comunidadeId, String estado, String cups, String q, Map<String, Object> parametros) {
        List<String> condicions = new ArrayList<>();
        if (comunidadeId != null) {
            condicions.add("comunidade_id = :comunidade");
            parametros.put("comunidade", comunidadeId);
        }
        if (estado != null && !estado.isBlank()) {
            condicions.add("estado = :estado");
            parametros.put("estado", estado);
        }
        if (cups != null && !cups.isBlank()) {
            condicions.add("cups = :cups");
            parametros.put("cups", cups);
        }
        if (q != null && !q.isBlank()) {
            condicions.add("(cups ILIKE :q OR comercializadora ILIKE :q)");
            parametros.put("q", "%" + q + "%");
        }
        return condicions.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicions);
    }

    private String columna(Paxinacion pax) {
        return switch (pax.campo()) {
            case "estado" -> "estado";
            case "comunidadeId" -> "comunidade_id";
            default -> "id";
        };
    }

    private PuntoSubministro mapear(ResultSet fila) throws SQLException {
        return new PuntoSubministro(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class), fila.getString("cups"),
            new Coordenadas(fila.getInt("latitude_micro"), fila.getInt("lonxitude_micro")),
            fila.getString("referencia_catastral"), fila.getString("centro_transformacion"),
            fila.getString("comercializadora"),
            PuntoSubministro.Estado.valueOf(fila.getString("estado")),
            fila.getString("motivo_estado"));
    }

    private PuntoLista lista(ResultSet fila) throws SQLException {
        return new PuntoLista(fila.getObject("id", UUID.class), fila.getString("cups"),
            fila.getObject("comunidade_id", UUID.class), fila.getString("estado"));
    }

    public record PuntoLista(UUID id, String cups, UUID comunidadeId, String estado) {
    }
}
