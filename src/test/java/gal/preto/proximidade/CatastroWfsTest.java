package gal.preto.proximidade;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class CatastroWfsTest {

    @Test
    void escolle_o_edificio_mais_próximo_e_le_poslist_xy() throws Exception {
        String gml = Files.readString(Path.of("src/test/resources/catastro-dous-edificios.gml"));
        List<CatastroEdificios.Edificio> edificios = CatastroWfs.parse(gml, 507527, 4743417);
        assertEquals(2, edificios.size());
        assertEquals("15053001800001", edificios.getFirst().rc());
        assertEquals(7, edificios.getFirst().distanciaMetros());
        assertTrue(edificios.getFirst().aneis().getFirst().get(0).x() > 507000);
    }
}
