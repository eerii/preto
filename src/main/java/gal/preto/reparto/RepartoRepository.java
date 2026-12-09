package gal.preto.reparto;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.lecturas.SerieLecturaRepository;
import java.sql.*;
import java.time.YearMonth;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class RepartoRepository {

    private final NamedParameterJdbcOperations jdbc;

    public RepartoRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(Reparto reparto) {
        jdbc.update("""
            INSERT INTO reparto (id, comunidade_id, periodo, estado, version_coeficientes_id,
                hash_entrada, solicitado_en, calculado_por, id_remoto, hash_resultado, erro)
            VALUES (:id, :comunidade, :periodo, :estado, :version, :hashEntrada, :solicitado,
                :orixe, :remoto, :hashResultado, :erro)
            """, parametros(reparto));
        gardarResultado(reparto);
    }

    public void actualizar(Reparto reparto) {
        jdbc.update("""
            UPDATE reparto SET estado = :estado, calculado_por = :orixe, id_remoto = :remoto,
                hash_resultado = :hashResultado, erro = :erro WHERE id = :id
            """, parametros(reparto));
        jdbc.update("DELETE FROM resultado_socia WHERE reparto_id = :id",
            Map.of("id", reparto.id()));
        gardarResultado(reparto);
    }

    public Reparto porId(UUID id) {
        List<Reparto> repartos = jdbc.query("SELECT * FROM reparto WHERE id = :id",
            Map.of("id", id), (fila, numero) -> mapear(fila, resultado(id)));
        if (repartos.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("O reparto")); }
        return repartos.getFirst();
    }

    public List<Reparto> listar(UUID comunidadeId, YearMonth periodo, String estado,
        Paxinacion pax, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return List.of(); }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, periodo, estado, permitidas, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM reparto " + onde + " ORDER BY " + columna(pax)
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            parametros, (fila, numero) -> mapear(fila, List.of()));
    }

    public long contar(UUID comunidadeId, YearMonth periodo, String estado, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return 0; }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, periodo, estado, permitidas, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM reparto " + onde, parametros,
            Long.class);
        return total == null ? 0 : total;
    }

    public Reparto porChave(UUID comunidadeId, YearMonth periodo, UUID versionId, String hashEntrada) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM reparto WHERE comunidade_id = :comunidade AND periodo = :periodo
              AND version_coeficientes_id = :version AND hash_entrada = :hash
            """, Map.of("comunidade", comunidadeId, "periodo", Periodo.texto(periodo),
            "version", versionId, "hash", hashEntrada), UUID.class);
        return ids.isEmpty() ? null : porId(ids.getFirst());
    }

    public void borrar(UUID id) { jdbc.update("DELETE FROM reparto WHERE id = :id", Map.of("id", id)); }

    private void gardarResultado(Reparto reparto) {
        for (Reparto.ResultadoSocie socie : reparto.resultado()) {
            jdbc.update("""
                INSERT INTO resultado_socia (reparto_id, punto_id, autoconsumo, excedente)
                VALUES (:reparto, :punto, :autoconsumo, :excedente)
                """, Map.of("reparto", reparto.id(), "punto", socie.puntoId(),
                "autoconsumo", SerieLecturaRepository.texto(socie.autoconsumoWh()),
                "excedente", SerieLecturaRepository.texto(socie.excedenteWh())));
        }
    }

    private List<Reparto.ResultadoSocie> resultado(UUID repartoId) {
        return jdbc.query("""
            SELECT * FROM resultado_socia WHERE reparto_id = :id ORDER BY punto_id
            """, Map.of("id", repartoId), (fila, numero) -> new Reparto.ResultadoSocie(
            fila.getObject("punto_id", UUID.class),
            SerieLecturaRepository.numeros(fila.getString("autoconsumo")),
            SerieLecturaRepository.numeros(fila.getString("excedente"))));
    }

    private Map<String, Object> parametros(Reparto reparto) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", reparto.id());
        valores.put("comunidade", reparto.comunidadeId());
        valores.put("periodo", Periodo.texto(reparto.periodo()));
        valores.put("estado", reparto.estado().name());
        valores.put("version", reparto.versionCoeficientesId());
        valores.put("hashEntrada", reparto.hashEntrada());
        valores.put("solicitado", Timestamp.from(reparto.solicitadoEn()));
        valores.put("orixe", reparto.calculadoPor() == null ? null
            : reparto.calculadoPor().name());
        valores.put("remoto", reparto.idRemoto());
        valores.put("hashResultado", reparto.hashResultado());
        valores.put("erro", reparto.erro());
        return valores;
    }

    private String onde(UUID comunidadeId, YearMonth periodo, String estado,
        List<UUID> permitidas, Map<String, Object> parametros) {
        List<String> condicions = new ArrayList<>();
        if (comunidadeId != null) {
            condicions.add("comunidade_id = :comunidade");
            parametros.put("comunidade", comunidadeId);
        }
        if (periodo != null) {
            condicions.add("periodo = :periodo");
            parametros.put("periodo", Periodo.texto(periodo));
        }
        if (estado != null && !estado.isBlank()) {
            condicions.add("estado = :estado");
            parametros.put("estado", estado);
        }
        if (permitidas != null) {
            condicions.add("comunidade_id IN (:permitidas)");
            parametros.put("permitidas", permitidas);
        }
        return condicions.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicions);
    }

    private String columna(Paxinacion pax) {
        return switch (pax.campo()) {
            case "periodo" -> "periodo";
            case "estado" -> "estado";
            case "solicitadoEn" -> "solicitado_en";
            default -> "id";
        };
    }

    private Reparto mapear(ResultSet fila, List<Reparto.ResultadoSocie> resultado)
        throws SQLException {
        return new Reparto(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class),
            YearMonth.parse(fila.getString("periodo")),
            Reparto.Estado.valueOf(fila.getString("estado")),
            fila.getObject("version_coeficientes_id", UUID.class),
            fila.getString("hash_entrada"), fila.getTimestamp("solicitado_en").toInstant(),
            fila.getString("calculado_por") == null ? null
                : Reparto.Orixe.valueOf(fila.getString("calculado_por")),
            fila.getString("id_remoto"), fila.getString("hash_resultado"),
            resultado, fila.getString("erro"));
    }
}
