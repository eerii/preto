package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import gal.preto.comun.Coordenadas;
import gal.preto.punto.PuntoSubministro;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ContratoTest extends IntegracionTest {

    @Test
    void liquidacion_non_admite_put() throws Exception {
        mockMvc.perform(put("/liquidacions/" + UUID.randomUUID())
                .header("Authorization", auth()))
            .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void corpo_malformado_devolve_problem_400() throws Exception {
        mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.type").value("/erros/corpo-malformado"));
    }

    @Test
    void v1_rexeita_e_v2_acepta_a_4600m() throws Exception {
        String cups = "ES0021%014dAB".formatted(940);
        PuntoSubministro punto = PuntoSubministro.novo(comunidade().id(), cups,
            Coordenadas.deGraos(42.843_300_164 + 4_600 / 111_320.0, -8.907_880_025),
            "15053001800002", "CT-OUTRO", "Comercializadora");
        puntos.gardar(punto);
        mockMvc.perform(post("/puntos-subministro/" + cups + "/validacions")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("API-Version", "v1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.type").value("/erros/proximidade-non-cumprida"));
        mockMvc.perform(post("/puntos-subministro/" + cups + "/validacions")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("API-Version", "v2")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.veredicto").value("CUMPRE"));
    }

    @Test
    void version_api_desconecida_devolve_400() throws Exception {
        mockMvc.perform(get("/comunidades")
                .header("Authorization", auth())
                .header("API-Version", "v9"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.type").value("/erros/version-api-descoñecida"));
    }

    @Test
    void idempotencia_repite_resposta_e_conflicta_con_corpo_distinto() throws Exception {
        String corpo = json(Map.of("comunidadeId", comunidade().id().toString(),
            "periodo", YearMonth.now(ZoneOffset.UTC).toString()));
        String clave = UUID.randomUUID().toString();
        String primeiro = mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", clave)
                .contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String segundo = mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", clave)
                .contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(primeiro, segundo);
        String outro = json(Map.of("comunidadeId", comunidade().id().toString(),
            "periodo", YearMonth.now(ZoneOffset.UTC).minusMonths(1).toString()));
        mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", clave)
                .contentType(MediaType.APPLICATION_JSON).content(outro))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.type").value("/erros/idempotencia-conflicto"));
    }
}
