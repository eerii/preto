package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "preto.calc.url=http://localhost:1")
class RepartoEnColaTest extends IntegracionTest {

    @Test
    void con_calc_apagado_queda_en_cola() throws Exception {
        mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("comunidadeId", comunidade().id().toString(),
                    "periodo", YearMonth.now(ZoneOffset.UTC).toString()))))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.estado").value("EN_COLA"))
            .andExpect(jsonPath("$.calculadoPor").value("MONOLITO"));
    }
}
