package gal.preto.proximidade;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class ValidacionRepository {

    private final NamedParameterJdbcOperations jdbc;

    public ValidacionRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(ValidacionProximidade validacion) {
        jdbc.update("""
            INSERT INTO validacion_proximidade (id, punto_id, instalacion_id, version_norma,
                veredicto, via_aplicada, distancia_metros, hash_entrada, instante, caducidade)
            VALUES (:id, :punto, :instalacion, :version, :veredicto, :via, :distancia, :hash,
                :instante, :caducidade)
            """, Map.of("id", validacion.id(), "punto", validacion.puntoId(),
            "instalacion", validacion.instalacionId(), "version", validacion.versionNorma().name(),
            "veredicto", validacion.veredicto().name(),
            "via", validacion.viaAplicada() == null ? null : validacion.viaAplicada().codigo(),
            "distancia", validacion.distanciaMetros(), "hash", validacion.hashEntrada(),
            "instante", Timestamp.from(validacion.instante()),
            "caducidade", Timestamp.from(validacion.caducidade())));
        int orde = 0;
        for (ValidacionProximidade.ViaComprobada via : validacion.viasComprobadas()) {
            jdbc.update("""
                INSERT INTO via_comprobada (validacion_id, orde, criterio, resultado, detalle)
                VALUES (:id, :orde, :criterio, :resultado, :detalle)
                """, Map.of("id", validacion.id(), "orde", orde++,
                "criterio", via.criterio().codigo(), "resultado", via.resultado(),
                "detalle", via.detalle()));
        }
        orde = 0;
        for (ValidacionProximidade.Evidencia evidencia : validacion.evidencias()) {
            jdbc.update("""
                INSERT INTO evidencia (validacion_id, orde, tipo, referencia, instante)
                VALUES (:id, :orde, :tipo, :referencia, :instante)
                """, Map.of("id", validacion.id(), "orde", orde++, "tipo", evidencia.tipo(),
                "referencia", evidencia.referencia(),
                "instante", Timestamp.from(evidencia.instante())));
        }
    }

    public ValidacionProximidade porId(UUID id) {
        List<ValidacionProximidade> validacions = jdbc.query(
            "SELECT * FROM validacion_proximidade WHERE id = :id", Map.of("id", id),
            (fila, numero) -> mapear(fila, id));
        if (validacions.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A validación")); }
        return validacions.getFirst();
    }

    public List<ValidacionProximidade> listar(UUID puntoId, Paxinacion pax) {
        return jdbc.query("SELECT * FROM validacion_proximidade WHERE punto_id = :punto ORDER BY "
            + ("instante".equals(pax.campo()) ? "instante" : "id")
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            Map.of("punto", puntoId, "limite", pax.size(),
                "desprazamento", pax.page() * pax.size()),
            (fila, numero) -> mapear(fila, puntoId));
    }

    public long contar(UUID puntoId) {
        Long total = jdbc.queryForObject(
            "SELECT count(*) FROM validacion_proximidade WHERE punto_id = :punto",
            Map.of("punto", puntoId), Long.class);
        return total == null ? 0 : total;
    }

    public boolean vivaConHash(UUID puntoId, java.util.Collection<String> hashes) {
        if (hashes.isEmpty()) { return false; }
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM validacion_proximidade
            WHERE punto_id = :punto AND veredicto = 'CUMPRE' AND caducidade > now()
              AND hash_entrada IN (:hashes)
            """, Map.of("punto", puntoId, "hashes", hashes), Integer.class);
        return total != null && total > 0;
    }

    public ValidacionProximidade ultimaVixente(UUID puntoId) {
        List<ValidacionProximidade> validacions = jdbc.query("""
            SELECT * FROM validacion_proximidade
            WHERE punto_id = :punto AND caducidade > now()
            ORDER BY instante DESC LIMIT 1
            """, Map.of("punto", puntoId), (fila, numero) -> mapear(fila, puntoId));
        if (validacions.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A validación vixente")); }
        return validacions.getFirst();
    }

    private ValidacionProximidade mapear(ResultSet fila, UUID puntoId) throws SQLException {
        UUID id = fila.getObject("id", UUID.class);
        List<ValidacionProximidade.ViaComprobada> vias = jdbc.query("""
            SELECT * FROM via_comprobada WHERE validacion_id = :id ORDER BY orde
            """, Map.of("id", id), (via, numero) -> new ValidacionProximidade.ViaComprobada(
            ValidacionProximidade.CriterioProximidade.deCodigo(via.getString("criterio")),
            via.getBoolean("resultado"), via.getString("detalle")));
        List<ValidacionProximidade.Evidencia> evidencias = jdbc.query("""
            SELECT * FROM evidencia WHERE validacion_id = :id ORDER BY orde
            """, Map.of("id", id), (evidencia, numero) -> new ValidacionProximidade.Evidencia(
            evidencia.getString("tipo"), evidencia.getString("referencia"),
            evidencia.getTimestamp("instante").toInstant()));
        String via = fila.getString("via_aplicada");
        return new ValidacionProximidade(id, puntoId,
            fila.getObject("instalacion_id", UUID.class),
            ValidacionProximidade.VersionNorma.valueOf(fila.getString("version_norma")),
            ValidacionProximidade.Veredicto.valueOf(fila.getString("veredicto")), vias,
            via == null ? null
                : ValidacionProximidade.CriterioProximidade.deCodigo(via),
            fila.getObject("distancia_metros") == null ? null : fila.getInt("distancia_metros"),
            evidencias, fila.getString("hash_entrada"),
            fila.getTimestamp("instante").toInstant(),
            fila.getTimestamp("caducidade").toInstant());
    }
}
