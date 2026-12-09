package gal.preto.acceso;

import gal.preto.comun.*;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class CodigoRepository {

    private final NamedParameterJdbcOperations jdbc;

    public CodigoRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public CodigoCreado crear(UUID comunidadeId, String tipo) {
        String codigo = aleatorio();
        gardar(comunidadeId, tipo, codigo);
        return new CodigoCreado(codigo, codigo.substring(0, 6));
    }

    public void gardar(UUID comunidadeId, String tipo, String codigo) {
        jdbc.update("""
            INSERT INTO comunidade_codigo (id, comunidade_id, tipo, hash, prefixo, creado_en)
            VALUES (:id, :comunidade, :tipo, :hash, :prefixo, :agora)
            """, Map.of("id", Identificadores.novo(), "comunidade", comunidadeId, "tipo", tipo,
            "hash", Hashes.sha256(codigo), "prefixo", codigo.substring(0, 6),
            "agora", Timestamp.from(Instant.now())));
    }

    public String novoCodigo() { return aleatorio(); }

    public CodigoCreado crearPunto(UUID puntoId) {
        String codigo = aleatorio();
        gardarPunto(puntoId, codigo);
        return new CodigoCreado(codigo, codigo.substring(0, 6));
    }

    public void gardarPunto(UUID puntoId, String codigo) {
        jdbc.update("""
            UPDATE punto_subministro SET codigo_hash = :hash, codigo_prefixo = :prefixo
            WHERE id = :id
            """, Map.of("id", puntoId, "hash", Hashes.sha256(codigo),
            "prefixo", codigo.substring(0, 6)));
    }

    public Acceso porCodigo(String codigo) {
        String hash = Hashes.sha256(codigo);
        List<Acceso> comunidade = jdbc.query("""
            SELECT comunidade_id, tipo FROM comunidade_codigo
            WHERE hash = :hash AND revogado_en IS NULL
            """, Map.of("hash", hash), (fila, numero) -> new Acceso(
            fila.getObject("comunidade_id", UUID.class), null,
            switch (fila.getString("tipo")) {
                case "XESTION" -> Acceso.Capacidade.XESTION;
                case "CONSULTA" -> Acceso.Capacidade.CONSULTA;
                default -> Acceso.Capacidade.RECUPERACION;
            }));
        if (!comunidade.isEmpty()) { return comunidade.getFirst(); }
        List<Acceso> punto = jdbc.query("""
            SELECT id, comunidade_id FROM punto_subministro WHERE codigo_hash = :hash
            """, Map.of("hash", hash), (fila, numero) -> new Acceso(
            fila.getObject("comunidade_id", UUID.class), fila.getObject("id", UUID.class),
            Acceso.Capacidade.PUNTO));
        return punto.isEmpty() ? null : punto.getFirst();
    }

    public TokenCreado crearToken(Acceso acceso, Duration vida) {
        String token = aleatorio();
        Instant agora = Instant.now();
        Map<String, Object> valores = new java.util.HashMap<>();
        valores.put("hash", Hashes.sha256(token));
        valores.put("comunidade", acceso.comunidadeId());
        valores.put("punto", acceso.puntoId());
        valores.put("capacidade", acceso.capacidade().name());
        valores.put("agora", Timestamp.from(agora));
        valores.put("caduca", Timestamp.from(agora.plus(vida)));
        jdbc.update("""
            INSERT INTO token_acceso (hash, comunidade_id, punto_id, capacidade, creado_en,
                caduca_en)
            VALUES (:hash, :comunidade, :punto, :capacidade, :agora, :caduca)
            """, valores);
        return new TokenCreado(token, vida.toSeconds());
    }

    public Acceso porToken(String token) {
        List<Acceso> accesos = jdbc.query("""
            SELECT comunidade_id, punto_id, capacidade FROM token_acceso
            WHERE hash = :hash AND caduca_en > now()
            """, Map.of("hash", Hashes.sha256(token)), (fila, numero) -> new Acceso(
            fila.getObject("comunidade_id", UUID.class),
            fila.getObject("punto_id", UUID.class),
            Acceso.Capacidade.valueOf(fila.getString("capacidade"))));
        return accesos.isEmpty() ? null : accesos.getFirst();
    }

    public void revogarTokensPunto(UUID puntoId) {
        jdbc.update("DELETE FROM token_acceso WHERE punto_id = :id", Map.of("id", puntoId));
    }

    public void revogarTokens(UUID comunidadeId) {
        jdbc.update("DELETE FROM token_acceso WHERE comunidade_id = :id",
            Map.of("id", comunidadeId));
    }

    public void rotar(UUID comunidadeId, String tipo, String codigo) {
        jdbc.update("""
            UPDATE comunidade_codigo SET hash = :hash, prefixo = :prefixo, creado_en = now()
            WHERE comunidade_id = :comunidade AND tipo = :tipo
            """, Map.of("comunidade", comunidadeId, "tipo", tipo,
            "hash", Hashes.sha256(codigo), "prefixo", codigo.substring(0, 6)));
    }

    public UUID comunidadeDoCodigo(String codigo, String tipo) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT comunidade_id FROM comunidade_codigo WHERE hash = :hash AND tipo = :tipo
              AND revogado_en IS NULL
            """, Map.of("hash", Hashes.sha256(codigo), "tipo", tipo), UUID.class);
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private String aleatorio() {
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record CodigoCreado(String codigo, String prefixo) {
    }

    public record TokenCreado(String token, long expiresIn) {
    }
}
