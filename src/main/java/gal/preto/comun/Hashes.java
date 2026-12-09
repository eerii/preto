package gal.preto.comun;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;

public final class Hashes {

    private Hashes() {
    }

    public static String sha256(String texto) { return sha256(texto.getBytes(StandardCharsets.UTF_8)); }

    public static String sha256(byte[] contido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contido));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 non dispoñible", e); }
    }
}
