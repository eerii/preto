package gal.preto.calc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CalculoControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void reparte_autoconsumo_e_excedente() throws Exception {
        UUID un = UUID.randomUUID();
        UUID dous = UUID.randomUUID();
        String corpo = """
            {
              "xeracion": [100000],
              "coeficientes": [
                {"puntoId": "%s", "betas": [400000]},
                {"puntoId": "%s", "betas": [600000]}
              ],
              "consumos": [
                {"puntoId": "%s", "valores": [25000]},
                {"puntoId": "%s", "valores": [0]}
              ]
            }
            """.formatted(un, dous, un, dous);
        mockMvc.perform(post("/calculos").contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.resultados[0].autoconsumoWh[0]").value(25_000))
            .andExpect(jsonPath("$.resultados[0].excedenteWh[0]").value(15_000))
            .andExpect(jsonPath("$.resultados[1].autoconsumoWh[0]").value(0))
            .andExpect(jsonPath("$.resultados[1].excedenteWh[0]").value(60_000));
    }
}
