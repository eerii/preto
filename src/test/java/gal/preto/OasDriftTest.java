package gal.preto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OasDriftTest {

    private static final Set<String> PERMITIDOS = Set.of(
        "AcordoCrear",
        "AcordoDetalle",
        "AcordoResumo",
        "Actividade",
        "AdhesionCrear",
        "AdhesionRetirada",
        "AdhesionVista",
        "AsentoEntrada",
        "AsentoVista",
        "Codigos",
        "CoeficienteVista",
        "CoeficientesVista",
        "ComunidadeCrear",
        "ComunidadeDetalle",
        "ComunidadeResumo",
        "Consentimento",
        "CoordenadasApi",
        "EdificioResposta",
        "EdificioVista",
        "ErroLiña",
        "EvidenciaEntrada",
        "EvidenciaVista",
        "HalPageAcordoResumo",
        "HalPageComunidadeResumo",
        "HalPageImportacionResumo",
        "HalPageInstalacionResumo",
        "HalPageLiquidacionResumo",
        "HalPagePuntoResumo",
        "HalPageRepartoResumo",
        "HalPageValidacionResumo",
        "HalPageVersionResumo",
        "ImportacionDetalle",
        "ImportacionResumo",
        "InstalacionDatos",
        "InstalacionDetalle",
        "InstalacionResumo",
        "InversorEntrada",
        "InversorVista",
        "JsonNode",
        "JsonPatchOp",
        "LiniaVista",
        "LiquidacionCrear",
        "LiquidacionDetalle",
        "LiquidacionRectificar",
        "LiquidacionResumo",
        "Lugar",
        "NotificacionVista",
        "PageMetadata",
        "Peticion",
        "Plano",
        "PrezosVista",
        "ProblemaErro",
        "Publico",
        "PuntoDatos",
        "PuntoDetalle",
        "PuntoPlano",
        "PuntoResumo",
        "PuntoSubstituir",
        "PuntoUtm",
        "Pvgis",
        "RepartoCrear",
        "RepartoDetalle",
        "RepartoResumo",
        "Respuesta",
        "ResultadoDetalle",
        "ResultadoVista",
        "Rotacion",
        "SerieGardar",
        "SerieValores",
        "SseEmitter",
        "TotaisVista",
        "ValidacionCrear",
        "ValidacionDetalle",
        "ValidacionResumo",
        "VersionCrear",
        "VersionDetalle",
        "VersionEntrada",
        "VersionResumo",
        "ViaVista");

    private final MockMvc mockMvc;

    OasDriftTest(@Autowired MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void oas_xerado_coincide_co_versionado() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(
            Files.exists(Path.of("docs/api/openapi.yaml")), "sen openapi.yaml local");
        String xerado = yaml();
        String versionado = Files.readString(Path.of("docs/api/openapi.yaml"),
            StandardCharsets.UTF_8);
        assertEquals(versionado.strip(), xerado.strip());
    }

    @Test
    void schemas_publicos_son_os_previstos() throws Exception {
        assertEquals(PERMITIDOS, schemas(yaml()));
    }

    private String yaml() throws Exception {
        return mockMvc.perform(get("/v3/api-docs.yaml"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Set<String> schemas(String yaml) {
        Set<String> nomes = new LinkedHashSet<>();
        boolean dentro = false;
        for (String liña : yaml.split("\\R")) {
            if ("  schemas:".equals(liña)) {
                dentro = true;
                continue;
            }
            if (dentro && liña.startsWith("  responses:")) {
                break;
            }
            if (dentro) {
                Matcher coincidencia = Pattern.compile("^    ([A-Za-z0-9ñ]+):.*$").matcher(liña);
                if (coincidencia.matches()) {
                    nomes.add(coincidencia.group(1));
                }
            }
        }
        return nomes;
    }
}
