package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import gal.preto.proximidade.CatastroEdificios;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;

@Import(PlanoTest.CatastroFalso.class)
class PlanoTest extends IntegracionTest {

    @TestConfiguration
    static class CatastroFalso {
        @Bean
        @Primary
        CatastroEdificios catastroEdificios() {
            return (x, y) -> new CatastroEdificios.Edificio("15053001800009",
                List.of(List.of(new CatastroEdificios.Punto(x - 10, y - 10),
                    new CatastroEdificios.Punto(x + 10, y - 10),
                    new CatastroEdificios.Punto(x + 10, y + 10),
                    new CatastroEdificios.Punto(x - 10, y + 10))),
                new CatastroEdificios.Punto(x, y), 10);
        }
    }

    @Test
    void plano_devolve_utm_e_lugares() throws Exception {
        mockMvc.perform(get("/comunidades/" + comunidade().id() + "/plano")
                .header("Authorization", auth()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.instalacion.utmX").isNumber())
            .andExpect(jsonPath("$.puntos").isArray())
            .andExpect(jsonPath("$.lugares[0].nome").value("Outes"));
    }

    @Test
    void edificio_devolve_rc_e_non_reclamado() throws Exception {
        mockMvc.perform(get("/comunidades/" + comunidade().id()
                + "/edificio?utmX=507527&utmY=4743417")
                .header("Authorization", auth()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rc").value("15053001800009"))
            .andExpect(jsonPath("$.xaReclamado").value(false));
    }

    @Test
    void alta_por_utm_e_409_co_rc_repetido() throws Exception {
        String corpo = json(Map.of("comunidadeId", comunidade().id().toString(),
            "cups", "ES0021%014dAB".formatted(960),
            "utmX", 507527, "utmY", 4743417));
        mockMvc.perform(post("/puntos-subministro")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.referenciaCatastral").value("15053001800009"));
        mockMvc.perform(post("/puntos-subministro")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("comunidadeId", comunidade().id().toString(),
                    "cups", "ES0021%014dAB".formatted(961),
                    "utmX", 507527, "utmY", 4743417))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.type").value("/erros/rc-duplicado"));
    }
}
