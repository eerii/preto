package gal.preto.comunidade;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class ComunidadeRepository {

    private final NamedParameterJdbcOperations jdbc;

    public ComunidadeRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public boolean baleira() {
        Long total = jdbc.queryForObject("SELECT count(*) FROM comunidade", Map.of(), Long.class);
        return total == null || total == 0;
    }

    public void gardar(Comunidade comunidade) {
        jdbc.update("""
            INSERT INTO comunidade (id, nome, cau, nif, creada_en, estado)
            VALUES (:id, :nome, :cau, :nif, :creada, :estado)
            """, Map.of("id", comunidade.id(), "nome", comunidade.nome(), "cau", comunidade.cau(),
            "nif", comunidade.nif(), "creada", Timestamp.from(comunidade.creadaEn()),
            "estado", comunidade.estado().name()));
    }

    public void actualizar(Comunidade comunidade) {
        jdbc.update("""
            UPDATE comunidade SET nome = :nome, cau = :cau, nif = :nif, estado = :estado
            WHERE id = :id
            """, Map.of("id", comunidade.id(), "nome", comunidade.nome(), "cau", comunidade.cau(),
            "nif", comunidade.nif(), "estado", comunidade.estado().name()));
    }

    public Comunidade porId(UUID id) {
        List<Comunidade> comunidades = jdbc.query(
            "SELECT * FROM comunidade WHERE id = :id", Map.of("id", id),
            (fila, numero) -> mapear(fila));
        if (comunidades.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A comunidade")); }
        return comunidades.getFirst();
    }

    public boolean existeNif(String nif, UUID excepto) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM comunidade WHERE nif = :nif
                AND (:excepto IS NULL OR id <> :excepto)
            """, Map.of("nif", nif, "excepto", excepto), Integer.class);
        return total != null && total > 0;
    }

    public List<Comunidade> listar(String nome, String estado, Paxinacion pax, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return List.of(); }
        Map<String, Object> parametros = new java.util.HashMap<>();
        String onde = onde(nome, estado, permitidas, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM comunidade " + onde + " ORDER BY "
            + columna(pax) + (pax.descendente() ? " DESC" : " ASC")
            + " LIMIT :limite OFFSET :desprazamento", parametros,
            (fila, numero) -> mapear(fila));
    }

    public long contar(String nome, String estado, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return 0; }
        Map<String, Object> parametros = new java.util.HashMap<>();
        String onde = onde(nome, estado, permitidas, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM comunidade " + onde, parametros,
            Long.class);
        return total == null ? 0 : total;
    }

    public boolean tenElementos(UUID id) {
        Long total = jdbc.queryForObject("""
            SELECT (SELECT count(*) FROM instalacion WHERE comunidade_id = :id)
                 + (SELECT count(*) FROM punto_subministro WHERE comunidade_id = :id)
                 + (SELECT count(*) FROM acordo_reparto WHERE comunidade_id = :id)
            """, Map.of("id", id), Long.class);
        return total != null && total > 0;
    }

    public void borrar(UUID id) { jdbc.update("DELETE FROM comunidade WHERE id = :id", Map.of("id", id)); }

    private String onde(String nome, String estado, List<UUID> permitidas, Map<String, Object> parametros) {
        List<String> condicions = new ArrayList<>();
        if (nome != null && !nome.isBlank()) {
            condicions.add("nome ILIKE :nome");
            parametros.put("nome", "%" + nome + "%");
        }
        if (estado != null && !estado.isBlank()) {
            condicions.add("estado = :estado");
            parametros.put("estado", estado);
        }
        if (permitidas != null) {
            condicions.add("id IN (:permitidas)");
            parametros.put("permitidas", permitidas);
        }
        return condicions.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicions);
    }

    private String columna(Paxinacion pax) {
        return switch (pax.campo()) {
            case "nome" -> "nome";
            case "estado" -> "estado";
            case "creadaEn" -> "creada_en";
            default -> "id";
        };
    }

    private Comunidade mapear(ResultSet fila) throws SQLException {
        return new Comunidade(fila.getObject("id", UUID.class), fila.getString("nome"),
            fila.getString("cau"), fila.getString("nif"),
            fila.getTimestamp("creada_en").toInstant(),
            Comunidade.Estado.valueOf(fila.getString("estado")));
    }
}
