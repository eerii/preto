package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class SeriesTest extends IntegracionTest {

    @Test
    void etag_devolve_304() throws Exception {
        int ano = YearMonth.now(ZoneOffset.UTC).getYear();
        String cups = cups().getFirst();
        MvcResult primeira = mockMvc.perform(get("/puntos-subministro/" + cups
                + "/series-lectura?ano=" + ano + "&mes=1")
                .header("Authorization", auth()))
            .andExpect(status().isOk()).andReturn();
        String etag = primeira.getResponse().getHeader("ETag");
        org.junit.jupiter.api.Assertions.assertNotNull(etag);
        mockMvc.perform(get("/puntos-subministro/" + cups + "/series-lectura?ano=" + ano + "&mes=1")
                .header("Authorization", auth())
                .header("If-None-Match", etag))
            .andExpect(status().isNotModified());
    }

    @Test
    void put_serie_e_409_cando_o_mes_esta_pechado() throws Exception {
        String cups = cups().getFirst();
        int ano = YearMonth.now(ZoneOffset.UTC).getYear();
        YearMonth xaneiro = YearMonth.of(ano, 1);
        int[] valores = new int[xaneiro.lengthOfMonth() * 24];
        Arrays.fill(valores, 100);
        mockMvc.perform(put("/puntos-subministro/" + cups + "/series-lectura/" + xaneiro)
                .header("Authorization", auth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("tipo", "CONSUMO", "valores", valores))))
            .andExpect(status().isNoContent());

        YearMonth mes = YearMonth.now(ZoneOffset.UTC);
        String periodo = mes.toString();
        String keyReparto = UUID.randomUUID().toString();
        MvcResult reparto = mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", keyReparto)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("comunidadeId", comunidade().id().toString(),
                    "periodo", periodo))))
            .andExpect(status().isAccepted()).andReturn();
        String repartoId = json.readTree(reparto.getResponse().getContentAsString())
            .get("id").asString();
        MvcResult liquidacion = mockMvc.perform(post("/liquidacions")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("repartoId", repartoId))))
            .andExpect(status().isCreated()).andReturn();
        String liquidacionId = json.readTree(liquidacion.getResponse().getContentAsString())
            .get("id").asString();
        mockMvc.perform(post("/liquidacions/" + liquidacionId + "/peche")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString()))
            .andExpect(status().isOk());


        int[] valoresPechados = new int[mes.lengthOfMonth() * 24];
        mockMvc.perform(put("/puntos-subministro/" + cups + "/series-lectura/" + periodo)
                .header("Authorization", auth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("tipo", "CONSUMO", "valores", valoresPechados))))
            .andExpect(status().isConflict());
    }
}
