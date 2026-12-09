package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import gal.preto.coeficientes.VersionCoeficientes;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class ImportacionTest extends IntegracionTest {

    @Test
    void exportar_importar_e_exportar_sen_perdas() throws Exception {
        VersionCoeficientes orixinal = versionVixente();
        String texto = exportar(orixinal.id());
        YearMonth seguinte = YearMonth.from(orixinal.vixenciaDende().atZone(ZoneOffset.UTC))
            .plusMonths(1);
        jdbc.update("UPDATE version_coeficientes SET vixencia_ata = :ata WHERE id = :id",
            Map.of("ata", Timestamp.from(seguinte.atDay(1).atStartOfDay(ZoneOffset.UTC)
                .toInstant()), "id", orixinal.id()));

        MockMultipartFile ficheiro = new MockMultipartFile("ficheiro", "coef.txt", "text/csv",
            texto.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/importacions").file(ficheiro)
                .param("fonte", "CSV_COEFICIENTES")
                .param("acordoId", acordoVixente().id().toString())
                .param("periodo", seguinte.toString())
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString()))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.estado").value("COMPLETADA"));

        VersionCoeficientes importada = versions
            .listarPorAcordo(acordoVixente().id(),
                new gal.preto.comun.HalPage.Paxinacion(0, 100, "numero", true))
            .getFirst();
        org.junit.jupiter.api.Assertions.assertEquals(texto, exportar(importada.id()));
    }

    @Test
    void ficheiro_repetido_devolve_409() throws Exception {
        String texto = exportar(versionVixente().id());
        byte[] contido = texto.getBytes(StandardCharsets.UTF_8);
        MockMultipartFile ficheiro = new MockMultipartFile("ficheiro", "coef.txt", "text/csv",
            contido);
        String acordoId = acordoVixente().id().toString();
        String periodo = YearMonth.now(ZoneOffset.UTC).toString();
        mockMvc.perform(multipart("/importacions").file(ficheiro)
                .param("fonte", "CSV_COEFICIENTES")
                .param("acordoId", acordoId)
                .param("periodo", periodo)
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString()))
            .andExpect(status().isAccepted());
        mockMvc.perform(multipart("/importacions").file(new MockMultipartFile("ficheiro",
                    "coef.txt", "text/csv", contido))
                .param("fonte", "CSV_COEFICIENTES")
                .param("acordoId", acordoId)
                .param("periodo", periodo)
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.type").value("/erros/importacion-duplicada"));
    }

    @Test
    void tipo_de_contido_non_admitido_devolve_415() throws Exception {
        mockMvc.perform(post("/importacions")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.type").value("/erros/tipo-non-admitido"));
    }

    private String exportar(UUID versionId) throws Exception {
        MvcResult resultado = mockMvc.perform(get("/versions-coeficientes/" + versionId
                + "/exportacion")
                .header("Authorization", auth()))
            .andExpect(status().isOk()).andReturn();
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
