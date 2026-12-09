package gal.preto.notificacion;

import java.time.Instant;
import java.util.UUID;

public record Notificacion(UUID id, UUID comunidadeId, String tipo, String detalle, Instant creadaEn, boolean leida) {
}
