package gal.preto.notificacion;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public final class NotificacionApi {

    private NotificacionApi() {
    }

    @Schema(description = "Notificación da comunidade")
    public record NotificacionVista(
        @Schema(description = "Identificador da notificación", example = "0192f7c0-0000-7000-8000-000000000001") UUID id,
        @Schema(description = "Tipo de notificación", example = "REPARTO") String tipo,
        @Schema(description = "Texto da notificación", example = "Reparto calculado") String detalle,
        @Schema(description = "Instante de creación", example = "2026-03-01T00:00:00Z") Instant creadaEn,
        @Schema(description = "Se está lida", example = "false") boolean leida) {
        public static NotificacionVista de(Notificacion notificacion) {
            return new NotificacionVista(notificacion.id(), notificacion.tipo(), notificacion.detalle(),
                notificacion.creadaEn(), notificacion.leida());
        }
    }

    @Schema(description = "Estado de lectura dunha notificación")
    public record NotificacionLeida( @Schema(description = "Se está lida", example = "true") boolean leida) {
    }
}
