package gal.preto.comunidade;

import gal.preto.comun.*;
import java.time.Instant;
import java.util.UUID;

public record Comunidade(UUID id, String nome, String cau, String nif, Instant creadaEn, Estado estado) {

    public enum Estado { ACTIVA, ARQUIVADA }

    public Comunidade {
        if (nome == null || nome.isBlank()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("nome", "non pode estar baleiro"));
        }
        if (nif == null || !nif.matches("[A-Z0-9][0-9]{7}[A-Z0-9]")) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("nif", "non ten 9 caracteres válidos"));
        }
        if (cau == null || cau.isBlank() || cau.length() > 10) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("cau", "falta ou excede 10 caracteres"));
        }
    }

    public static Comunidade nova(String nome, String cau, String nif, Instant agora) {
        return new Comunidade(Identificadores.novo(), nome, cau, nif, agora, Estado.ACTIVA);
    }
}
