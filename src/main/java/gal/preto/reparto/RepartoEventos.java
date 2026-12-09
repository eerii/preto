package gal.preto.reparto;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class RepartoEventos {

    private final Map<UUID, List<SseEmitter>> emisores = new ConcurrentHashMap<>();

    public SseEmitter rexistrar(UUID repartoId) {
        SseEmitter emisor = new SseEmitter(0L);
        emisores.computeIfAbsent(repartoId, id -> new CopyOnWriteArrayList<>()).add(emisor);
        emisor.onCompletion(() -> eliminar(repartoId, emisor));
        emisor.onTimeout(() -> eliminar(repartoId, emisor));
        emisor.onError(e -> eliminar(repartoId, emisor));
        return emisor;
    }

    public void publicar(Reparto reparto) {
        List<SseEmitter> lista = emisores.getOrDefault(reparto.id(), List.of());
        for (SseEmitter emisor : lista) {
            try {
                emisor.send(SseEmitter.event().name("estado").data(Map.of(
                    "id", reparto.id(), "estado", reparto.estado().name(),
                    "calculadoPor", reparto.calculadoPor() == null ? ""
                        : reparto.calculadoPor().name())));
            } catch (IOException e) { eliminar(reparto.id(), emisor); }
        }
    }

    private void eliminar(UUID repartoId, SseEmitter emisor) {
        List<SseEmitter> lista = emisores.get(repartoId);
        if (lista != null) { lista.remove(emisor); }
    }
}
