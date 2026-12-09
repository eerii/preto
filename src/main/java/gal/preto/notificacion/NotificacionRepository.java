package gal.preto.notificacion;

import gal.preto.comun.*;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

@Repository
public class NotificacionRepository {

    private final NamedParameterJdbcOperations jdbc;

    public NotificacionRepository(NamedParameterJdbcOperations jdbc) { this.jdbc = jdbc; }

    public void gardar(Notificacion notificacion) {
        jdbc.update("""
            INSERT INTO notificacion (id, comunidade_id, tipo, detalle, creada_en, leida)
            VALUES (:id, :comunidade, :tipo, :detalle, :creada, :leida)
            """, Map.of("id", notificacion.id(), "comunidade", notificacion.comunidadeId(),
            "tipo", notificacion.tipo(), "detalle", notificacion.detalle(),
            "creada", Timestamp.from(notificacion.creadaEn()), "leida", notificacion.leida()));
    }

    public List<Notificacion> deComunidade(UUID comunidadeId) {
        return jdbc.query("""
            SELECT * FROM notificacion WHERE comunidade_id = :comunidade
            ORDER BY creada_en DESC
            """, Map.of("comunidade", comunidadeId), (fila, numero) -> new Notificacion(
            fila.getObject("id", UUID.class), fila.getObject("comunidade_id", UUID.class),
            fila.getString("tipo"), fila.getString("detalle"),
            fila.getTimestamp("creada_en").toInstant(), fila.getBoolean("leida")));
    }

    public Notificacion marcarLeida(UUID id, UUID comunidadeId) {
        int cambiadas = jdbc.update("""
            UPDATE notificacion SET leida = true WHERE id = :id AND comunidade_id = :comunidade
            """, Map.of("id", id, "comunidade", comunidadeId));
        if (cambiadas == 0) { throw new ErroApi(new ErroDominio.NonAtopado("A notificación")); }
        List<Notificacion> notificacions = jdbc.query("""
            SELECT * FROM notificacion WHERE id = :id
            """, Map.of("id", id), (fila, numero) -> new Notificacion(
            fila.getObject("id", UUID.class), fila.getObject("comunidade_id", UUID.class),
            fila.getString("tipo"), fila.getString("detalle"),
            fila.getTimestamp("creada_en").toInstant(), fila.getBoolean("leida")));
        return notificacions.getFirst();
    }
}
