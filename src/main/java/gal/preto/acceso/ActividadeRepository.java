package gal.preto.acceso;

import gal.preto.comun.Identificadores;
import io.swagger.v3.oas.annotations.media.Schema;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class ActividadeRepository {

    private final NamedParameterJdbcOperations jdbc;

    public ActividadeRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void rexistrar(UUID comunidadeId, String tipo, String detalle) {
        jdbc.update("""
            INSERT INTO actividade (id, comunidade_id, tipo, detalle, instante)
            VALUES (:id, :comunidade, :tipo, :detalle, :agora)
            """, Map.of("id", Identificadores.novo(), "comunidade", comunidadeId,
            "tipo", tipo, "detalle", detalle, "agora", Timestamp.from(Instant.now())));
    }

    public List<Actividade> deComunidade(UUID comunidadeId) {
        return jdbc.query("""
            SELECT * FROM actividade WHERE comunidade_id = :comunidade
            ORDER BY instante DESC LIMIT 100
            """, Map.of("comunidade", comunidadeId), (fila, numero) -> new Actividade(
            fila.getString("tipo"), fila.getString("detalle"),
            fila.getTimestamp("instante").toInstant()));
    }

    @Schema(description = "Movemento rexistrado na comunidade")
    public record Actividade(
        @Schema(description = "Tipo de movemento", example = "alta") String tipo,
        @Schema(description = "Detalle do movemento", example = "alta do punto ES0021000000000001AB")
        String detalle,
        @Schema(description = "Instante do movemento", example = "2026-03-01T00:00:00Z")
        Instant instante) {
    }
}
