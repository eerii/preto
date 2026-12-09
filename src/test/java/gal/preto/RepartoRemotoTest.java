package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.context.*;
import tools.jackson.databind.*;

class RepartoRemotoTest extends IntegracionTest {

    private static HttpServer servidor;

    @DynamicPropertySource
    static void calc(DynamicPropertyRegistry rexistro) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(0), 0);
        servidor.createContext("/calculos", intercambio -> {
            JsonNode peticion = new ObjectMapper().readTree(
                new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int horas = peticion.get("xeracion").size();
            String puntoId = peticion.get("coeficientes").get(0).get("puntoId").asString();
            String resposta = "{\"resultados\":[{\"puntoId\":\"" + puntoId
                + "\",\"autoconsumoWh\":" + Arrays.toString(new int[horas])
                + ",\"excedenteWh\":" + Arrays.toString(new int[horas]) + "}]}";
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        rexistro.add("preto.calc.url", () -> "http://localhost:"
            + servidor.getAddress().getPort());
    }

    @AfterAll
    static void parar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void con_calc_aceso_calcula_no_servizo() throws Exception {
        mockMvc.perform(post("/repartos")
                .header("Authorization", auth())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("comunidadeId", comunidade().id().toString(),
                    "periodo", YearMonth.now(ZoneOffset.UTC).toString()))))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.estado").value("CALCULADO"))
            .andExpect(jsonPath("$.calculadoPor").value("MICROSERVICIO"));
    }
}
