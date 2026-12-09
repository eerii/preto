package gal.preto.acordo;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class AcordoRepository {

    private final NamedParameterJdbcOperations jdbc;

    public AcordoRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(AcordoReparto acordo) {
        jdbc.update("""
            INSERT INTO acordo_reparto (id, comunidade_id, estado, data_recepcion,
                data_activacion, revogado_en)
            VALUES (:id, :comunidade, :estado, :recepcion, :activacion, :revogado)
            """, parametros(acordo));
        for (AcordoReparto.Adhesion adhesion : acordo.adhesions()) { gardarAdhesion(acordo.id(), adhesion); }
    }

    public void actualizar(AcordoReparto acordo) {
        jdbc.update("""
            UPDATE acordo_reparto SET estado = :estado, data_recepcion = :recepcion,
                data_activacion = :activacion, revogado_en = :revogado WHERE id = :id
            """, parametros(acordo));
        for (AcordoReparto.Adhesion adhesion : acordo.adhesions()) { gardarAdhesion(acordo.id(), adhesion); }
    }

    public void gardarAdhesion(UUID acordoId, AcordoReparto.Adhesion adhesion) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("acordo", acordoId);
        valores.put("punto", adhesion.puntoId());
        valores.put("asinada", Timestamp.from(adhesion.asinadaEn()));
        valores.put("evidencia", adhesion.evidencia());
        valores.put("retirada", adhesion.retiradaEn() == null ? null
            : Timestamp.from(adhesion.retiradaEn()));
        valores.put("motivo", adhesion.motivoRetirada() == null ? "" : adhesion.motivoRetirada());
        jdbc.update("""
            INSERT INTO adhesion (acordo_id, punto_id, asinada_en, evidencia,
                retirada_en, motivo_retirada)
            VALUES (:acordo, :punto, :asinada, :evidencia, :retirada, :motivo)
            ON CONFLICT (acordo_id, punto_id) DO UPDATE SET retirada_en = EXCLUDED.retirada_en,
                motivo_retirada = EXCLUDED.motivo_retirada
            """, valores);
    }

    public AcordoReparto porId(UUID id) {
        List<AcordoReparto> acordos = jdbc.query("SELECT * FROM acordo_reparto WHERE id = :id",
            Map.of("id", id), (fila, numero) -> mapear(fila, adhesions(id)));
        if (acordos.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("O acordo de reparto")); }
        return acordos.getFirst();
    }

    public List<AcordoReparto> listar(UUID comunidadeId, String estado, Paxinacion pax, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return List.of(); }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, estado, permitidas, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM acordo_reparto " + onde + " ORDER BY " + columna(pax)
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            parametros, (fila, numero) -> mapear(fila, List.of()));
    }

    public long contar(UUID comunidadeId, String estado, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return 0; }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, estado, permitidas, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM acordo_reparto " + onde,
            parametros, Long.class);
        return total == null ? 0 : total;
    }

    public boolean existeVixente(UUID comunidadeId) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM acordo_reparto WHERE comunidade_id = :comunidade
              AND estado = 'VIXENTE'
            """, Map.of("comunidade", comunidadeId), Integer.class);
        return total != null && total > 0;
    }

    public AcordoReparto vixente(UUID comunidadeId) {
        List<AcordoReparto> acordos = jdbc.query("""
            SELECT * FROM acordo_reparto WHERE comunidade_id = :comunidade
              AND estado = 'VIXENTE' ORDER BY data_activacion DESC LIMIT 1
            """, Map.of("comunidade", comunidadeId),
            (fila, numero) -> mapear(fila, List.of()));
        if (acordos.isEmpty()) {
            throw new ErroApi(new ErroDominio.AcordoIncompleto(List.of(Map.of("motivo",
                "A comunidade non ten un acordo VIXENTE"))));
        }
        return acordos.getFirst();
    }

    public boolean tenVersions(UUID id) {
        Integer total = jdbc.queryForObject(
            "SELECT count(*) FROM version_coeficientes WHERE acordo_id = :id", Map.of("id", id),
            Integer.class);
        return total != null && total > 0;
    }

    public void borrar(UUID id) {
        jdbc.update("DELETE FROM acordo_reparto WHERE id = :id", Map.of("id", id));
    }

    private Map<String, Object> parametros(AcordoReparto acordo) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", acordo.id());
        valores.put("comunidade", acordo.comunidadeId());
        valores.put("estado", acordo.estado().name());
        valores.put("recepcion", acordo.dataRecepcion() == null ? null
            : Timestamp.from(acordo.dataRecepcion()));
        valores.put("activacion", acordo.dataActivacion() == null ? null
            : Timestamp.from(acordo.dataActivacion()));
        valores.put("revogado", acordo.revogadoEn() == null ? null
            : Timestamp.from(acordo.revogadoEn()));
        return valores;
    }

    private String onde(UUID comunidadeId, String estado, List<UUID> permitidas, Map<String, Object> parametros) {
        List<String> condicions = new ArrayList<>();
        if (comunidadeId != null) {
            condicions.add("comunidade_id = :comunidade");
            parametros.put("comunidade", comunidadeId);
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
            case "estado" -> "estado";
            case "dataRecepcion" -> "data_recepcion";
            default -> "id";
        };
    }

    private List<AcordoReparto.Adhesion> adhesions(UUID acordoId) {
        return jdbc.query("""
            SELECT * FROM adhesion WHERE acordo_id = :acordo ORDER BY asinada_en
            """, Map.of("acordo", acordoId), (fila, numero) -> new AcordoReparto.Adhesion(
            fila.getObject("punto_id", UUID.class),
            fila.getTimestamp("asinada_en").toInstant(), fila.getString("evidencia"),
            fila.getTimestamp("retirada_en") == null ? null
                : fila.getTimestamp("retirada_en").toInstant(),
            fila.getString("motivo_retirada")));
    }

    private AcordoReparto mapear(ResultSet fila, List<AcordoReparto.Adhesion> adhesions)
        throws SQLException {
        Timestamp recepcion = fila.getTimestamp("data_recepcion");
        Timestamp activacion = fila.getTimestamp("data_activacion");
        Timestamp revogado = fila.getTimestamp("revogado_en");
        return new AcordoReparto(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class),
            AcordoReparto.Estado.valueOf(fila.getString("estado")), adhesions,
            recepcion == null ? null : recepcion.toInstant(),
            activacion == null ? null : activacion.toInstant(),
            revogado == null ? null : revogado.toInstant());
    }
}
