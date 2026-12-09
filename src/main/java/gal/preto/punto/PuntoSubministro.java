package gal.preto.punto;

import gal.preto.comun.*;
import java.util.UUID;

public record PuntoSubministro(UUID id, UUID comunidadeId, String cups, Coordenadas coordenadas,
    String referenciaCatastral, String centroTransformacion, String comercializadora,
    Estado estado, String motivoEstado) {

    public enum Estado { PENDENTE, ACTIVO, REVISAR, BAIXA }

    public PuntoSubministro {
        if (comunidadeId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("comunidadeId", "falta"));
        }
        if (cups == null || cups.length() != 22) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("cups", "debe ter 22 caracteres"));
        }
        if (coordenadas == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("coordenadas", "faltan"));
        }
        if (referenciaCatastral != null && !referenciaCatastral.matches("[A-Z0-9]{14}")) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("referenciaCatastral",
                "debe ter 14 caracteres"));
        }
    }

    public static PuntoSubministro novo(UUID comunidadeId, String cups, Coordenadas coordenadas,
        String referenciaCatastral, String centroTransformacion, String comercializadora) {
        return new PuntoSubministro(Identificadores.novo(), comunidadeId, cups, coordenadas,
            referenciaCatastral, centroTransformacion, comercializadora, Estado.PENDENTE, null);
    }

    public PuntoSubministro conEstado(Estado novoEstado, String motivo) {
        return new PuntoSubministro(id, comunidadeId, cups, coordenadas, referenciaCatastral,
            centroTransformacion, comercializadora, novoEstado, motivo);
    }
}
