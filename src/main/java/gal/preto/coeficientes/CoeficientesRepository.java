package gal.preto.coeficientes;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.lecturas.SerieLecturaRepository;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class CoeficientesRepository {

    private final NamedParameterJdbcOperations jdbc;

    public CoeficientesRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(VersionCoeficientes version) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", version.id());
        valores.put("acordo", version.acordoId());
        valores.put("comunidade", version.comunidadeId());
        valores.put("numero", version.numero());
        valores.put("tipo", version.tipo().name());
        valores.put("ano", version.ano());
        valores.put("dende", Timestamp.from(version.vixenciaDende()));
        valores.put("ata", version.vixenciaAta() == null ? null
            : Timestamp.from(version.vixenciaAta()));
        valores.put("importacion", version.importacionId());
        jdbc.update("""
            INSERT INTO version_coeficientes (id, acordo_id, comunidade_id, numero, tipo, ano,
                vixencia_dende, vixencia_ata, importacion_id)
            VALUES (:id, :acordo, :comunidade, :numero, :tipo, :ano, :dende, :ata, :importacion)
            """, valores);
        for (VersionCoeficientes.Constante constante : version.constantes()) {
            jdbc.update("""
                INSERT INTO coeficiente_constante (version_id, punto_id, beta)
                VALUES (:version, :punto, :beta)
                """, Map.of("version", version.id(), "punto", constante.puntoId(),
                "beta", constante.beta().millonésimas()));
        }
        for (VersionCoeficientes.Mes mes : version.meses()) {
            jdbc.update("""
                INSERT INTO coeficiente_mes (version_id, punto_id, mes, betas)
                VALUES (:version, :punto, :mes, :betas)
                """, Map.of("version", version.id(), "punto", mes.puntoId(), "mes", mes.mes(),
                "betas", SerieLecturaRepository.texto(mes.betas())));
        }
    }

    public VersionCoeficientes porId(UUID id) {
        List<VersionCoeficientes> versions = jdbc.query(
            "SELECT * FROM version_coeficientes WHERE id = :id", Map.of("id", id),
            (fila, numero) -> mapear(fila, constantes(id), meses(id)));
        if (versions.isEmpty()) {
            throw new ErroApi(new ErroDominio.NonAtopado("A versión de coeficientes"));
        }
        return versions.getFirst();
    }

    public List<VersionCoeficientes> listarPorAcordo(UUID acordoId, Paxinacion pax) {
        return jdbc.query("SELECT * FROM version_coeficientes WHERE acordo_id = :acordo ORDER BY "
            + ("numero".equals(pax.campo()) ? "numero" : "id")
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            Map.of("acordo", acordoId, "limite", pax.size(),
                "desprazamento", pax.page() * pax.size()),
            (fila, numero) -> {
                UUID id = fila.getObject("id", UUID.class);
                return mapear(fila, constantes(id), meses(id));
            });
    }

    public long contarPorAcordo(UUID acordoId) {
        Long total = jdbc.queryForObject(
            "SELECT count(*) FROM version_coeficientes WHERE acordo_id = :acordo",
            Map.of("acordo", acordoId), Long.class);
        return total == null ? 0 : total;
    }

    public int proximoNumero(UUID acordoId) {
        Integer numero = jdbc.queryForObject(
            "SELECT coalesce(max(numero), 0) + 1 FROM version_coeficientes WHERE acordo_id = :acordo",
            Map.of("acordo", acordoId), Integer.class);
        return numero == null ? 1 : numero;
    }

    public boolean existeSolapamento(UUID comunidadeId, Instant dende, Instant ata) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("comunidade", comunidadeId);
        valores.put("dende", Timestamp.from(dende));
        valores.put("ata", ata == null ? null : Timestamp.from(ata));
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM version_coeficientes
            WHERE comunidade_id = :comunidade
              AND :dende < coalesce(vixencia_ata, 'infinity'::timestamptz)
              AND coalesce(:ata, 'infinity'::timestamptz) > vixencia_dende
            """, valores, Integer.class);
        return total != null && total > 0;
    }

    public VersionCoeficientes vixenteEn(UUID comunidadeId, Instant instante) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM version_coeficientes
            WHERE comunidade_id = :comunidade AND vixencia_dende <= :instante
              AND (vixencia_ata IS NULL OR vixencia_ata > :instante)
            ORDER BY vixencia_dende DESC LIMIT 1
            """, Map.of("comunidade", comunidadeId, "instante", Timestamp.from(instante)),
            UUID.class);
        if (ids.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A versión vixente")); }
        return porId(ids.getFirst());
    }

    public boolean tenVersionVixente(UUID comunidadeId, Instant instante) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM version_coeficientes
            WHERE comunidade_id = :comunidade AND vixencia_dende <= :instante
              AND (vixencia_ata IS NULL OR vixencia_ata > :instante)
            """, Map.of("comunidade", comunidadeId, "instante", Timestamp.from(instante)),
            Integer.class);
        return total != null && total > 0;
    }

    private List<VersionCoeficientes.Constante> constantes(UUID versionId) {
        return jdbc.query("""
            SELECT * FROM coeficiente_constante WHERE version_id = :version ORDER BY punto_id
            """, Map.of("version", versionId), (fila, numero) -> new VersionCoeficientes.Constante(
            fila.getObject("punto_id", UUID.class), new Beta(fila.getInt("beta"))));
    }

    private List<VersionCoeficientes.Mes> meses(UUID versionId) {
        return jdbc.query("""
            SELECT * FROM coeficiente_mes WHERE version_id = :version ORDER BY punto_id, mes
            """, Map.of("version", versionId), (fila, numero) -> new VersionCoeficientes.Mes(
            fila.getObject("punto_id", UUID.class), fila.getInt("mes"),
            SerieLecturaRepository.numeros(fila.getString("betas"))));
    }

    private VersionCoeficientes mapear(ResultSet fila,
        List<VersionCoeficientes.Constante> constantes, List<VersionCoeficientes.Mes> meses)
        throws SQLException {
        Timestamp ata = fila.getTimestamp("vixencia_ata");
        return new VersionCoeficientes(fila.getObject("id", UUID.class),
            fila.getObject("acordo_id", UUID.class),
            fila.getObject("comunidade_id", UUID.class), fila.getInt("numero"),
            VersionCoeficientes.Tipo.valueOf(fila.getString("tipo")), fila.getInt("ano"),
            fila.getTimestamp("vixencia_dende").toInstant(),
            ata == null ? null : ata.toInstant(),
            fila.getObject("importacion_id", UUID.class), constantes, meses);
    }

}
