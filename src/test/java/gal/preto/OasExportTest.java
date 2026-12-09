package gal.preto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OasExportTest {

    private final MockMvc mockMvc;

    OasExportTest(@Autowired MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    @EnabledIfSystemProperty(named = "preto.exportOas", matches = "true")
    void exportar() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Files.createDirectories(Path.of("docs/api"));
        Files.writeString(Path.of("docs/api/openapi.yaml"), yaml, StandardCharsets.UTF_8);
    }
}
