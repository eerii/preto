package gal.preto.importacion;

import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class ImportacionRepository {

    private final NamedParameterJdbcOperations jdbc;

    public ImportacionRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(Importacion importacion) {
        jdbc.update("""
            INSERT INTO importacion (id, fonte, orixe, parametros, hash, descargado_en, licenza,
                version_dato, estado, filas, erros)
            VALUES (:id, :fonte, :orixe, :parametros, :hash, :descargado, :licenza, :version,
                :estado, :filas, :erros)
            """, parametros(importacion));
    }

    public void actualizar(Importacion importacion) {
        jdbc.update("""
            UPDATE importacion SET estado = :estado, filas = :filas, erros = :erros
            WHERE id = :id
            """, parametros(importacion));
    }

    public Importacion porId(UUID id) {
        List<Importacion> importacions = jdbc.query(
            "SELECT * FROM importacion WHERE id = :id", Map.of("id", id),
            (fila, numero) -> mapear(fila));
        if (importacions.isEmpty()) { throw new ErroApi(new ErroDominio.NonAtopado("A importación")); }
        return importacions.getFirst();
    }

    public Importacion porHash(String hash) {
        List<Importacion> importacions = jdbc.query(
            "SELECT * FROM importacion WHERE hash = :hash", Map.of("hash", hash),
            (fila, numero) -> mapear(fila));
        return importacions.isEmpty() ? null : importacions.getFirst();
    }

    public List<Importacion> listar(String fonte, String estado, Paxinacion pax) {
        Map<String, Object> valores = new HashMap<>();
        List<String> condicions = new ArrayList<>();
        if (fonte != null && !fonte.isBlank()) {
            condicions.add("fonte = :fonte");
            valores.put("fonte", fonte);
        }
        if (estado != null && !estado.isBlank()) {
            condicions.add("estado = :estado");
            valores.put("estado", estado);
        }
        String onde = condicions.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicions);
        valores.put("limite", pax.size());
        valores.put("desprazamento", pax.page() * pax.size());
        return jdbc.query("SELECT * FROM importacion " + onde + " ORDER BY descargado_en DESC"
            + " LIMIT :limite OFFSET :desprazamento", valores,
            (fila, numero) -> mapear(fila));
    }

    public long contar(String fonte, String estado) {
        Map<String, Object> valores = new HashMap<>();
        List<String> condicions = new ArrayList<>();
        if (fonte != null && !fonte.isBlank()) {
            condicions.add("fonte = :fonte");
            valores.put("fonte", fonte);
        }
        if (estado != null && !estado.isBlank()) {
            condicions.add("estado = :estado");
            valores.put("estado", estado);
        }
        String onde = condicions.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicions);
        Long total = jdbc.queryForObject("SELECT count(*) FROM importacion " + onde, valores,
            Long.class);
        return total == null ? 0 : total;
    }

    private Map<String, Object> parametros(Importacion importacion) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("id", importacion.id());
        valores.put("fonte", importacion.fonte().name());
        valores.put("orixe", importacion.orixe());
        valores.put("parametros", importacion.parametros());
        valores.put("hash", importacion.hash());
        valores.put("descargado", Timestamp.from(importacion.descargadoEn()));
        valores.put("licenza", importacion.licenza());
        valores.put("version", importacion.versionDato());
        valores.put("estado", importacion.estado().name());
        valores.put("filas", importacion.filas());
        valores.put("erros", textoErros(importacion.erros()));
        return valores;
    }

    private Importacion mapear(ResultSet fila) throws SQLException {
        return new Importacion(fila.getObject("id", UUID.class),
            Importacion.Fonte.valueOf(fila.getString("fonte")), fila.getString("orixe"),
            fila.getString("parametros"), fila.getString("hash"),
            fila.getTimestamp("descargado_en").toInstant(), fila.getString("licenza"),
            fila.getString("version_dato"),
            Importacion.Estado.valueOf(fila.getString("estado")), fila.getInt("filas"),
            erros(fila.getString("erros")));
    }

    private String textoErros(List<Importacion.ErroLiña> erros) {
        if (erros.isEmpty()) { return null; }
        StringBuilder texto = new StringBuilder();
        for (Importacion.ErroLiña erro : erros) {
            if (!texto.isEmpty()) { texto.append('\n'); }
            texto.append(erro.numeroLinea()).append('\t').append(erro.campo()).append('\t')
                .append(erro.motivo().replace('\t', ' '));
        }
        return texto.toString();
    }

    private List<Importacion.ErroLiña> erros(String texto) {
        if (texto == null || texto.isBlank()) { return List.of(); }
        List<Importacion.ErroLiña> erros = new ArrayList<>();
        for (String liña : texto.split("\\R")) {
            String[] campos = liña.split("\\t", 3);
            if (campos.length == 3) {
                erros.add(new Importacion.ErroLiña(Integer.parseInt(campos[0]), campos[1],
                    campos[2]));
            }
        }
        return erros;
    }
}
