package gal.preto.acordo;

import gal.preto.comun.*;
import java.time.Instant;
import java.util.*;

public record AcordoReparto(UUID id, UUID comunidadeId, Estado estado, List<Adhesion> adhesions,
    Instant dataRecepcion, Instant dataActivacion, Instant revogadoEn) {

    public enum Estado { BORRADOR, COMPLETO, VIXENTE, REVOGADO }

    public record Adhesion(UUID puntoId, Instant asinadaEn, String evidencia, Instant retiradaEn, String motivoRetirada) {

        public Adhesion {
            if (puntoId == null || asinadaEn == null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("adhesion",
                    "faltan punto ou data"));
            }
            if (evidencia == null || evidencia.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("evidencia", "non pode estar baleira"));
            }
        }
        public boolean viva() { return retiradaEn == null; }
        public Adhesion retirada(Instant instante, String motivo) {
            return new Adhesion(puntoId, asinadaEn, evidencia, instante, motivo);
        }
    }

    public AcordoReparto {
        if (comunidadeId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("comunidadeId", "falta"));
        }
        adhesions = List.copyOf(adhesions);
        if (estado == Estado.VIXENTE && (dataRecepcion == null || dataActivacion == null)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("acordo",
                "VIXENTE esixe recepción e activación"));
        }
        if (estado == Estado.REVOGADO && revogadoEn == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("revogadoEn", "falta"));
        }
    }

    public static AcordoReparto novo(UUID comunidadeId, Instant dataRecepcion) {
        return new AcordoReparto(Identificadores.novo(), comunidadeId, Estado.BORRADOR, List.of(), dataRecepcion, null, null);
    }

    public AcordoReparto conEstado(Estado novoEstado, Instant recepcion, Instant activacion, Instant revogado) {
        return new AcordoReparto(id, comunidadeId, novoEstado, adhesions, recepcion, activacion, revogado);
    }

    public AcordoReparto conAdhesion(Adhesion adhesion) {
        List<Adhesion> novas = new java.util.ArrayList<>(adhesions);
        novas.removeIf(a -> a.puntoId().equals(adhesion.puntoId()));
        novas.add(adhesion);
        return new AcordoReparto(id, comunidadeId, estado, novas, dataRecepcion, dataActivacion, revogadoEn);
    }
}
