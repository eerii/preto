package gal.preto.instalacion;

import gal.preto.comun.*;
import java.time.LocalDate;
import java.util.*;

public record Instalacion(UUID id, UUID comunidadeId, String nome, Tecnoloxia tecnoloxia,
    List<Inversor> inversores, String cupsXeracion, Coordenadas coordenadas,
    String referenciaCatastral, String centroTransformacion, LocalDate postaEnServizoEn,
    Estado estado) {

    public enum Estado { ACTIVA, BAIXA }

    public Instalacion conReferenciaCatastral(String referencia) {
        return new Instalacion(id, comunidadeId, nome, tecnoloxia, inversores, cupsXeracion,
            coordenadas, referencia, centroTransformacion, postaEnServizoEn, estado);
    }

    public record Inversor(UUID id, long potenciaMaximaW, String modelo) {
        public Inversor {
            if (potenciaMaximaW <= 0) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("potenciaMaximaW",
                    "debe ser maior ca cero"));
            }
            if (modelo == null || modelo.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("modelo", "non pode estar baleiro"));
            }
        }
        public static Inversor novo(long potenciaMaximaW, String modelo) {
            return new Inversor(Identificadores.novo(), potenciaMaximaW, modelo);
        }
    }

    public Instalacion {
        if (comunidadeId == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("comunidadeId", "falta"));
        }
        if (nome == null || nome.isBlank()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("nome", "non pode estar baleiro"));
        }
        if (cupsXeracion == null || cupsXeracion.length() != 22) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("cupsXeracion",
                "debe ter 22 caracteres"));
        }
        if (coordenadas == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("coordenadas", "faltan"));
        }
        if (referenciaCatastral != null && !referenciaCatastral.matches("[A-Z0-9]{14}")) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("referenciaCatastral",
                "debe ter 14 díxitos"));
        }
        inversores = List.copyOf(inversores);
        if (tecnoloxia instanceof Tecnoloxia.Fotovoltaica && inversores.isEmpty()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("inversores",
                "unha instalación fotovoltaica esixe polo menos un inversor"));
        }
    }

    public static Instalacion nova(UUID comunidadeId, String nome, Tecnoloxia tecnoloxia,
        List<Inversor> inversores, String cupsXeracion, Coordenadas coordenadas,
        String referenciaCatastral, String centroTransformacion, LocalDate postaEnServizoEn) {
        return new Instalacion(Identificadores.novo(), comunidadeId, nome, tecnoloxia, inversores,
            cupsXeracion, coordenadas, referenciaCatastral, centroTransformacion,
            postaEnServizoEn, Estado.ACTIVA);
    }

    public long potenciaInstaladaW() {
        return inversores.stream().mapToLong(Inversor::potenciaMaximaW).sum();
    }
}
