package gal.preto.liquidacion;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.time.YearMonth;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class LiquidacionRepository {

    private final NamedParameterJdbcOperations jdbc;

    public LiquidacionRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(Liquidacion liquidacion) {
        jdbc.update("""
            INSERT INTO liquidacion (id, comunidade_id, periodo, tipo, estado, reparto_id,
                prezo_enerxia_centimos_kwh, prezo_excedente_centimos_kwh, consumo_wh,
                autoconsumo_wh, excedente_wh, importe_centimos, pechada_en)
            VALUES (:id, :comunidade, :periodo, :tipo, :estado, :reparto, :prezoEnerxia,
                :prezoExcedente, :consumo, :autoconsumo, :excedente, :importe, :pechada)
            """, parametros(liquidacion));
        gardarFillos(liquidacion);
    }

    public void actualizar(Liquidacion liquidacion) {
        jdbc.update("""
            UPDATE liquidacion SET estado = :estado, pechada_en = :pechada WHERE id = :id
            """, parametros(liquidacion));
        jdbc.update("DELETE FROM linia_liquidacion WHERE liquidacion_id = :id",
            Map.of("id", liquidacion.id()));
        jdbc.update("DELETE FROM asento_compensatorio WHERE liquidacion_id = :id",
            Map.of("id", liquidacion.id()));
        gardarFillos(liquidacion);
    }

    public Liquidacion porId(UUID id) {
        List<Liquidacion> liquidacions = jdbc.query("SELECT * FROM liquidacion WHERE id = :id",
            Map.of("id", id), (fila, numero) -> mapear(fila, linias(id), asentos(id)));
        if (liquidacions.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A liquidación")); }
        return liquidacions.getFirst();
    }

    public List<Liquidacion> listar(UUID comunidadeId, YearMonth periodo, String estado,
        String tipo, Paxinacion pax, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return List.of(); }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, periodo, estado, tipo, permitidas, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM liquidacion " + onde + " ORDER BY " + columna(pax)
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            parametros, (fila, numero) -> {
                UUID id = fila.getObject("id", UUID.class);
                return mapear(fila, linias(id), asentos(id));
            });
    }

    public long contar(UUID comunidadeId, YearMonth periodo, String estado, String tipo, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return 0; }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, periodo, estado, tipo, permitidas, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM liquidacion " + onde,
            parametros, Long.class);
        return total == null ? 0 : total;
    }

    public List<Liquidacion> porPunto(UUID puntoId, Paxinacion pax) {
        return jdbc.query("""
            SELECT li.* FROM liquidacion li
            JOIN linia_liquidacion l ON l.liquidacion_id = li.id
            WHERE l.punto_id = :punto
            ORDER BY li.periodo DESC LIMIT :limite OFFSET :desprazamento
            """, Map.of("punto", puntoId, "limite", pax.size(),
            "desprazamento", pax.page() * pax.size()),
            (fila, numero) -> mapear(fila, linias(fila.getObject("id", UUID.class)),
                asentos(fila.getObject("id", UUID.class))));
    }

    public long contarPorPunto(UUID puntoId) {
        Long total = jdbc.queryForObject("""
            SELECT count(*) FROM liquidacion li
            JOIN linia_liquidacion l ON l.liquidacion_id = li.id
            WHERE l.punto_id = :punto
            """, Map.of("punto", puntoId), Long.class);
        return total == null ? 0 : total;
    }

    public Liquidacion ultimaPechada(UUID comunidadeId) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM liquidacion WHERE comunidade_id = :comunidade AND estado = 'PECHADA'
              AND tipo = 'ORDINARIA' ORDER BY periodo DESC LIMIT 1
            """, Map.of("comunidade", comunidadeId), UUID.class);
        return ids.isEmpty() ? null : porId(ids.getFirst());
    }

    public Liquidacion porReparto(UUID repartoId) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM liquidacion WHERE reparto_id = :reparto AND tipo = 'ORDINARIA'
            """, Map.of("reparto", repartoId), UUID.class);
        return ids.isEmpty() ? null : porId(ids.getFirst());
    }

    public void borrar(UUID id) { jdbc.update("DELETE FROM liquidacion WHERE id = :id", Map.of("id", id)); }

    private void gardarFillos(Liquidacion liquidacion) {
        for (Liquidacion.LiniaLiquidacion linia : liquidacion.linias()) {
            jdbc.update("""
                INSERT INTO linia_liquidacion (liquidacion_id, punto_id, consumo_wh,
                    autoconsumo_wh, excedente_wh, importe_centimos)
                VALUES (:id, :punto, :consumo, :autoconsumo, :excedente, :importe)
                """, Map.of("id", liquidacion.id(), "punto", linia.puntoId(),
                "consumo", linia.consumo().valor(), "autoconsumo", linia.autoconsumo().valor(),
                "excedente", linia.excedente().valor(),
                "importe", linia.importe().valor()));
        }
        for (Liquidacion.Asento asento : liquidacion.asentos()) {
            jdbc.update("""
                INSERT INTO asento_compensatorio (id, liquidacion_id,
                    liquidacion_rectificada_id, punto_id, delta_wh, delta_centimos, motivo)
                VALUES (:id, :liquidacion, :rectificada, :punto, :deltaWh, :deltaCentimos,
                    :motivo)
                """, Map.of("id", gal.preto.comun.Identificadores.novo(),
                "liquidacion", liquidacion.id(),
                "rectificada", asento.liquidacionRectificadaId(), "punto", asento.puntoId(),
                "deltaWh", asento.deltaWh().valor(),
                "deltaCentimos", asento.deltaCentimos().valor(), "motivo", asento.motivo()));
        }
    }

    private List<Liquidacion.LiniaLiquidacion> linias(UUID id) {
        return jdbc.query("""
            SELECT * FROM linia_liquidacion WHERE liquidacion_id = :id ORDER BY punto_id
            """, Map.of("id", id), (fila, numero) -> new Liquidacion.LiniaLiquidacion(
            fila.getObject("punto_id", UUID.class),
            new gal.preto.comun.WattHours(fila.getLong("consumo_wh")),
            new gal.preto.comun.WattHours(fila.getLong("autoconsumo_wh")),
            new gal.preto.comun.WattHours(fila.getLong("excedente_wh")),
            new gal.preto.comun.EuroCents(fila.getLong("importe_centimos"))));
    }

    private List<Liquidacion.Asento> asentos(UUID id) {
        return jdbc.query("""
            SELECT * FROM asento_compensatorio WHERE liquidacion_id = :id ORDER BY punto_id
            """, Map.of("id", id), (fila, numero) -> new Liquidacion.Asento(
            fila.getObject("liquidacion_rectificada_id", UUID.class),
            fila.getObject("punto_id", UUID.class),
            new gal.preto.comun.WattHours(fila.getLong("delta_wh")),
            new gal.preto.comun.EuroCents(fila.getLong("delta_centimos")),
            fila.getString("motivo")));
    }

    private Map<String, Object> parametros(Liquidacion liquidacion) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", liquidacion.id());
        valores.put("comunidade", liquidacion.comunidadeId());
        valores.put("periodo", Periodo.texto(liquidacion.periodo()));
        valores.put("tipo", liquidacion.tipo().name());
        valores.put("estado", liquidacion.estado().name());
        valores.put("reparto", liquidacion.repartoId());
        valores.put("prezoEnerxia", liquidacion.prezosAplicados().enerxiaCentimosKwh());
        valores.put("prezoExcedente", liquidacion.prezosAplicados().excedenteCentimosKwh());
        valores.put("consumo", liquidacion.totais().consumo().valor());
        valores.put("autoconsumo", liquidacion.totais().autoconsumo().valor());
        valores.put("excedente", liquidacion.totais().excedente().valor());
        valores.put("importe", liquidacion.totais().importe().valor());
        valores.put("pechada", liquidacion.pechadaEn() == null ? null
            : Timestamp.from(liquidacion.pechadaEn()));
        return valores;
    }

    private String onde(UUID comunidadeId, YearMonth periodo, String estado, String tipo,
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
        if (tipo != null && !tipo.isBlank()) {
            condicions.add("tipo = :tipo");
            parametros.put("tipo", tipo);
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
            case "tipo" -> "tipo";
            default -> "id";
        };
    }

    private Liquidacion mapear(ResultSet fila, List<Liquidacion.LiniaLiquidacion> linias,
        List<Liquidacion.Asento> asentos) throws SQLException {
        Timestamp pechada = fila.getTimestamp("pechada_en");
        return new Liquidacion(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class),
            YearMonth.parse(fila.getString("periodo")),
            Liquidacion.Tipo.valueOf(fila.getString("tipo")),
            Liquidacion.Estado.valueOf(fila.getString("estado")),
            fila.getObject("reparto_id", UUID.class),
            new Liquidacion.Prezos(fila.getInt("prezo_enerxia_centimos_kwh"),
                fila.getInt("prezo_excedente_centimos_kwh")),
            linias, asentos,
            new Liquidacion.Totais(new gal.preto.comun.WattHours(fila.getLong("consumo_wh")),
                new gal.preto.comun.WattHours(fila.getLong("autoconsumo_wh")),
                new gal.preto.comun.WattHours(fila.getLong("excedente_wh")),
                new gal.preto.comun.EuroCents(fila.getLong("importe_centimos"))),
            pechada == null ? null : pechada.toInstant());
    }
}
