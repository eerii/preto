package gal.preto.instalacion;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class InstalacionRepository {

    private final NamedParameterJdbcOperations jdbc;

    public InstalacionRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(Instalacion instalacion) {
        jdbc.update("""
            INSERT INTO instalacion (id, comunidade_id, nome, tecnoloxia, potencia_instalada_w,
                cups_xeracion, latitude_micro, lonxitude_micro, referencia_catastral,
                centro_transformacion, posta_en_servizo_en, estado)
            VALUES (:id, :comunidade, :nome, :tecnoloxia, :potencia, :cups, :latitude, :lonxitude,
                :referencia, :centro, :posta, :estado)
            ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome,
                tecnoloxia = EXCLUDED.tecnoloxia, potencia_instalada_w = EXCLUDED.potencia_instalada_w,
                cups_xeracion = EXCLUDED.cups_xeracion, latitude_micro = EXCLUDED.latitude_micro,
                lonxitude_micro = EXCLUDED.lonxitude_micro,
                referencia_catastral = EXCLUDED.referencia_catastral,
                centro_transformacion = EXCLUDED.centro_transformacion,
                posta_en_servizo_en = EXCLUDED.posta_en_servizo_en, estado = EXCLUDED.estado
            """, parametros(instalacion));
        jdbc.update("DELETE FROM inversor WHERE instalacion_id = :id",
            Map.of("id", instalacion.id()));
        for (Instalacion.Inversor inversor : instalacion.inversores()) {
            jdbc.update("""
                INSERT INTO inversor (id, instalacion_id, potencia_maxima_w, modelo)
                VALUES (:id, :instalacion, :potencia, :modelo)
                """, Map.of("id", inversor.id(), "instalacion", instalacion.id(),
                "potencia", inversor.potenciaMaximaW(), "modelo", inversor.modelo()));
        }
    }

    public Instalacion porCupsXeracion(String cups) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM instalacion WHERE cups_xeracion = :cups", Map.of("cups", cups),
            UUID.class);
        if (ids.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A instalación")); }
        return porId(ids.getFirst());
    }

    public Instalacion porId(UUID id) {
        List<Instalacion> instalacions = jdbc.query("SELECT * FROM instalacion WHERE id = :id",
            Map.of("id", id), (fila, numero) -> mapear(fila, inversores(id)));
        if (instalacions.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A instalación")); }
        return instalacions.getFirst();
    }

    public List<InstalacionLista> listar(UUID comunidadeId, String tecnoloxia, String estado,
        Paxinacion pax, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return List.of(); }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, tecnoloxia, estado, permitidas, parametros);
        parametros.put("limite", pax.size());
        parametros.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM instalacion " + onde + " ORDER BY " + columna(pax)
            + (pax.descendente() ? " DESC" : " ASC") + " LIMIT :limite OFFSET :desprazamento",
            parametros, (fila, numero) -> lista(fila));
    }

    public long contar(UUID comunidadeId, String tecnoloxia, String estado, List<UUID> permitidas) {
        if (permitidas != null && permitidas.isEmpty()) { return 0; }
        Map<String, Object> parametros = new HashMap<>();
        String onde = onde(comunidadeId, tecnoloxia, estado, permitidas, parametros);
        Long total = jdbc.queryForObject("SELECT count(*) FROM instalacion " + onde, parametros,
            Long.class);
        return total == null ? 0 : total;
    }

    public Instalacion primeiraDaComunidade(UUID comunidadeId) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM instalacion WHERE comunidade_id = :comunidade ORDER BY nome LIMIT 1
            """, Map.of("comunidade", comunidadeId), UUID.class);
        if (ids.isEmpty()) { throw new ErroApi(new ErroDominio.InstalacionRequirida()); }
        return porId(ids.getFirst());
    }

    public boolean existeCups(String cups, UUID excepto) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM instalacion WHERE cups_xeracion = :cups
              AND (:excepto IS NULL OR id <> :excepto)
            """, Map.of("cups", cups, "excepto", excepto), Integer.class);
        return total != null && total > 0;
    }

    public boolean tenValidacions(UUID id) {
        Integer total = jdbc.queryForObject(
            "SELECT count(*) FROM validacion_proximidade WHERE instalacion_id = :id",
            Map.of("id", id), Integer.class);
        return total != null && total > 0;
    }

    public void borrar(UUID id) { jdbc.update("DELETE FROM instalacion WHERE id = :id", Map.of("id", id)); }

    private Map<String, Object> parametros(Instalacion instalacion) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", instalacion.id());
        valores.put("comunidade", instalacion.comunidadeId());
        valores.put("nome", instalacion.nome());
        valores.put("tecnoloxia", instalacion.tecnoloxia().codigo());
        valores.put("potencia", instalacion.potenciaInstaladaW());
        valores.put("cups", instalacion.cupsXeracion());
        valores.put("latitude", instalacion.coordenadas().latitudeMicrogrados());
        valores.put("lonxitude", instalacion.coordenadas().lonxitudeMicrogrados());
        valores.put("referencia", instalacion.referenciaCatastral());
        valores.put("centro", instalacion.centroTransformacion());
        valores.put("posta", instalacion.postaEnServizoEn() == null ? null
            : java.sql.Date.valueOf(instalacion.postaEnServizoEn()));
        valores.put("estado", instalacion.estado().name());
        return valores;
    }

    private String onde(UUID comunidadeId, String tecnoloxia, String estado,
        List<UUID> permitidas, Map<String, Object> parametros) {
        List<String> condicions = new ArrayList<>();
        if (comunidadeId != null) {
            condicions.add("comunidade_id = :comunidade");
            parametros.put("comunidade", comunidadeId);
        }
        if (tecnoloxia != null && !tecnoloxia.isBlank()) {
            condicions.add("tecnoloxia = :tecnoloxia");
            parametros.put("tecnoloxia", tecnoloxia);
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
            case "nome" -> "nome";
            case "estado" -> "estado";
            case "potenciaInstaladaW" -> "potencia_instalada_w";
            default -> "id";
        };
    }

    private List<Instalacion.Inversor> inversores(UUID instalacionId) {
        return jdbc.query("""
            SELECT * FROM inversor WHERE instalacion_id = :id ORDER BY potencia_maxima_w DESC
            """, Map.of("id", instalacionId), (fila, numero) -> new Instalacion.Inversor(
            fila.getObject("id", UUID.class), fila.getLong("potencia_maxima_w"),
            fila.getString("modelo")));
    }

    private Instalacion mapear(ResultSet fila, List<Instalacion.Inversor> inversores)
        throws SQLException {
        java.sql.Date posta = fila.getDate("posta_en_servizo_en");
        return new Instalacion(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class), fila.getString("nome"),
            Tecnoloxia.deCodigo(fila.getString("tecnoloxia")), inversores,
            fila.getString("cups_xeracion"),
            new Coordenadas(fila.getInt("latitude_micro"), fila.getInt("lonxitude_micro")),
            fila.getString("referencia_catastral"), fila.getString("centro_transformacion"),
            posta == null ? null : posta.toLocalDate(),
            Instalacion.Estado.valueOf(fila.getString("estado")));
    }

    private InstalacionLista lista(ResultSet fila) throws SQLException {
        return new InstalacionLista(fila.getObject("id", UUID.class),
            fila.getObject("comunidade_id", UUID.class), fila.getString("nome"),
            fila.getString("tecnoloxia"), fila.getLong("potencia_instalada_w"),
            fila.getString("estado"));
    }

    public record InstalacionLista(UUID id, UUID comunidadeId, String nome, String tecnoloxia,
        long potenciaInstaladaW, String estado) {
    }
}
