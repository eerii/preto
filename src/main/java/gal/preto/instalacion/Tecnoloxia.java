package gal.preto.instalacion;

import gal.preto.comun.*;

public sealed interface Tecnoloxia {

    record Fotovoltaica() implements Tecnoloxia {
    }

    record Eolica() implements Tecnoloxia {
    }

    record Hidraulica() implements Tecnoloxia {
    }

    record Outra(String nome) implements Tecnoloxia {
        public Outra {
            if (nome == null || nome.isBlank()) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("tecnoloxia", "falta o nome"));
            }
        }
    }

    static Tecnoloxia deCodigo(String codigo) {
        if (codigo == null) { throw new ErroApi(new ErroDominio.DatosInvalidos("tecnoloxia", "falta")); }
        if (codigo.startsWith("OUTRA:")) { return new Outra(codigo.substring(6)); }
        return switch (codigo) {
            case "FOTOVOLTAICA" -> new Fotovoltaica();
            case "EOLICA" -> new Eolica();
            case "HIDRAULICA" -> new Hidraulica();
            default -> throw new ErroApi(new ErroDominio.DatosInvalidos("tecnoloxia",
                "non é FOTOVOLTAICA, EOLICA, HIDRAULICA nin OUTRA"));
        };
    }

    default String codigo() {
        return switch (this) {
            case Fotovoltaica fotovoltaica -> "FOTOVOLTAICA";
            case Eolica eolica -> "EOLICA";
            case Hidraulica hidraulica -> "HIDRAULICA";
            case Outra outra -> "OUTRA:" + outra.nome();
        };
    }

    default String nome() { return codigo().split(":")[0]; }
}
