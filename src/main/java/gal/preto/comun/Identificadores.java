package gal.preto.comun;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class Identificadores {

    private Identificadores() {
    }

    public static UUID novo() {
        long tempo = System.currentTimeMillis();
        long aleatorio = ThreadLocalRandom.current().nextLong();
        long alto = (tempo << 16) | 0x7000L | (aleatorio & 0x0FFFL);
        long baixo = (aleatorio & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new UUID(alto, baixo);
    }
}
