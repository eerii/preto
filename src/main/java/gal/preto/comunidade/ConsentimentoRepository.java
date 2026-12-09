package gal.preto.comunidade;

import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class ConsentimentoRepository {

    private final NamedParameterJdbcOperations jdbc;

    public ConsentimentoRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(UUID puntoId, UUID comunidadeId, boolean publico) {
        jdbc.update("""
            INSERT INTO consentimento (punto_id, comunidade_id, publico, actualizado_en)
            VALUES (:punto, :comunidade, :publico, :agora)
            ON CONFLICT (punto_id, comunidade_id)
            DO UPDATE SET publico = EXCLUDED.publico, actualizado_en = EXCLUDED.actualizado_en
            """, Map.of("punto", puntoId, "comunidade", comunidadeId, "publico", publico,
            "agora", java.sql.Timestamp.from(Instant.now())));
    }

    public boolean publico(UUID puntoId, UUID comunidadeId) {
        Integer total = jdbc.queryForObject("""
            SELECT count(*) FROM consentimento
            WHERE punto_id = :punto AND comunidade_id = :comunidade AND publico
            """, Map.of("punto", puntoId, "comunidade", comunidadeId), Integer.class);
        return total != null && total > 0;
    }
}
