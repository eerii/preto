package gal.preto.acordo;

import gal.preto.coeficientes.*;
import gal.preto.comun.*;
import gal.preto.punto.PuntoRepository;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class AcordoTransicions {

    private final PuntoRepository puntos;
    private final CoeficientesRepository versions;
    private final CoeficientesService coeficientes;

    public AcordoTransicions(PuntoRepository puntos, CoeficientesRepository versions, CoeficientesService coeficientes) {
        this.puntos = puntos;
        this.versions = versions;
        this.coeficientes = coeficientes;
    }

    public AcordoReparto aplicar(AcordoReparto actual, String destino) {
        AcordoReparto.Estado novo;
        try {
            novo = AcordoReparto.Estado.valueOf(destino);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("estado", "non é un estado válido"));
        }
        return switch (novo) {
            case COMPLETO -> completar(actual);
            case VIXENTE -> activar(actual);
            case REVOGADO -> revogar(actual);
            case BORRADOR -> throw new ErroApi(new ErroDominio.TransicionInvalida(
                actual.estado().name(), novo.name()));
        };
    }

    private AcordoReparto completar(AcordoReparto actual) {
        if (actual.estado() != AcordoReparto.Estado.BORRADOR) {
            throw new ErroApi(new ErroDominio.TransicionInvalida(actual.estado().name(),
                "COMPLETO"));
        }
        Instant recepcion = actual.dataRecepcion() == null ? Instant.now()
            : actual.dataRecepcion();
        Set<UUID> vivas = new java.util.HashSet<>(
            puntos.activosNaComunidade(actual.comunidadeId()));
        Set<UUID> asinadas = actual.adhesions().stream().filter(AcordoReparto.Adhesion::viva)
            .map(AcordoReparto.Adhesion::puntoId).collect(Collectors.toSet());
        List<Map<String, Object>> faltan = vivas.stream().filter(p -> !asinadas.contains(p))
            .map(p -> Map.<String, Object>of("puntoId", p)).toList();
        if (!faltan.isEmpty()) { throw new ErroApi(new ErroDominio.AcordoIncompleto(faltan)); }
        return actual.conEstado(AcordoReparto.Estado.COMPLETO, recepcion, null, null);
    }

    private AcordoReparto activar(AcordoReparto actual) {
        if (actual.estado() != AcordoReparto.Estado.COMPLETO) {
            throw new ErroApi(new ErroDominio.TransicionInvalida(actual.estado().name(),
                "VIXENTE"));
        }
        Instant activacion = coeficientes.activacion(actual.dataRecepcion());
        if (!versions.tenVersionVixente(actual.comunidadeId(), activacion)) {
            throw new ErroApi(new ErroDominio.VersionRequirida());
        }
        return actual.conEstado(AcordoReparto.Estado.VIXENTE, actual.dataRecepcion(), activacion, null);
    }

    private AcordoReparto revogar(AcordoReparto actual) {
        if (actual.estado() != AcordoReparto.Estado.VIXENTE) {
            throw new ErroApi(new ErroDominio.TransicionInvalida(actual.estado().name(),
                "REVOGADO"));
        }
        return actual.conEstado(AcordoReparto.Estado.REVOGADO, actual.dataRecepcion(),
            actual.dataActivacion(), Instant.now());
    }
}
