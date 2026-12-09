package gal.preto.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.*;
import java.nio.file.*;
import java.util.*;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class OpenApiExemplos {

    @Bean
    OpenApiCustomizer exemplos() {
        return openApi -> {
            Map<String, Object> exemplos = new java.util.HashMap<>();
            ObjectMapper json = new ObjectMapper();
            Map<String, String> ficheiros = Map.of(
                "ComunidadeDetalle", "comunidade.json",
                "PuntoDetalle", "punto.json",
                "VersionDetalle", "version-coeficientes.json",
                "RepartoDetalle", "reparto.json",
                "LiquidacionDetalle", "liquidacion.json");
            exemplos.put("EvidenciaEntrada", mapa("tipo", "CENTRO_TRANSFORMACION",
                "referencia", "CT-MEIXIDE", "instante", "2026-03-01T00:00:00Z"));
            ficheiros.forEach((schema, ficheiro) -> {
                Path ruta = Path.of("docs/api/fixtures", ficheiro);
                if (!Files.exists(ruta)) { return; }
                try {
                    exemplos.put(schema, json.readValue(Files.readString(ruta), Object.class));
                } catch (RuntimeException | java.io.IOException e) { return; }
            });
            if (openApi.getComponents() != null && openApi.getComponents().getSchemas() != null) {
                openApi.getComponents().getSchemas().forEach((nome, schema) -> {
                    if (schema.getExample() == null) { schema.setExample(exemplo(schema, openApi, 0)); }
                });
            }
            if (openApi.getPaths() == null) { return; }
            openApi.getPaths().forEach((ruta, item) -> item.readOperationsMap().forEach(
                (metodo, operacion) -> {
                    if (operacion.getRequestBody() != null) {
                        operacion.getRequestBody().getContent().forEach(
                            (tipo, media) -> completarExemplo(media, openApi, exemplos));
                    }
                    operacion.getResponses().forEach((codigo, resposta) -> {
                        if (resposta.getContent() != null) {
                            resposta.getContent().forEach(
                                (tipo, media) -> completarExemplo(media, openApi, exemplos));
                        }
                    });
                }));
        };
    }

    private void completarExemplo(MediaType media, OpenAPI openApi, Map<String, Object> exemplos) {
        if (media.getExample() != null || media.getSchema() == null) { return; }
        String nome = nomeSchema(media.getSchema(), openApi);
        if (nome != null && exemplos.containsKey(nome)) {
            media.setExample(exemplos.get(nome));
        } else { media.setExample(exemplo(media.getSchema(), openApi, 0)); }
    }

    private String nomeSchema(Schema<?> schema, OpenAPI openApi) {
        if (schema.get$ref() == null) { return null; }
        return schema.get$ref().substring(schema.get$ref().lastIndexOf('/') + 1);
    }

    private Object exemplo(Schema<?> schema, OpenAPI openApi, int profundidade) {
        if (schema == null || profundidade > 5) { return null; }
        String nome = nomeSchema(schema, openApi);
        Schema<?> real = nome == null ? schema
            : openApi.getComponents().getSchemas().get(nome);
        if (real == null) { return null; }
        if ("array".equals(real.getType())) {
            if (real.getItems() == null) { return List.of(); }
            Object item = exemplo(real.getItems(), openApi, profundidade + 1);
            return item == null ? List.of() : List.of(item);
        }
        if (real.getItems() != null) {
            Object item = exemplo(real.getItems(), openApi, profundidade + 1);
            return item == null ? List.of() : List.of(item);
        }
        if (real.getProperties() == null || real.getProperties().isEmpty()) {
            return exemploPrimitivo(real, "exemplo");
        }
        Map<String, Object> obxecto = new java.util.LinkedHashMap<>();
        real.getProperties().forEach((campo, prop) -> {
            Object valor = exemploCampo(campo, prop, openApi, profundidade + 1);
            obxecto.put(campo, valor == null ? "" : valor);
        });
        return obxecto;
    }

    private Object exemploCampo(String campo, Schema<?> prop, OpenAPI openApi, int profundidade) {
        if (prop.getExample() != null && !String.valueOf(prop.getExample()).isBlank()) {
            return prop.getExample();
        }
        String nome = campo.toLowerCase();
        if (nome.endsWith("id")) { return "0192f7c0-0000-7000-8000-000000000001"; }
        if (nome.equals("cups") || nome.equals("cupsxeracion")) { return "ES0021000012345678AB12"; }
        if (nome.equals("beta")) { return 135464; }
        if (nome.equals("betas")) { return java.util.Collections.nCopies(744, 135464); }
        if (nome.equals("valores")) { return java.util.Collections.nCopies(744, 1000); }
        if (nome.equals("hora")) { return 1; }
        if (nome.startsWith("delta")) { return -120; }
        if (nome.equals("periodo")) { return "2026-03"; }
        if (nome.equals("ano")) { return 2026; }
        if (nome.equals("mes")) { return 3; }
        if (java.util.Set.of("dende", "instante", "creadaen", "solicitadoen",
            "datarecepcion", "dataactivacion", "revogadoen", "pechadaen", "asinadaen",
            "caducidade", "vixenciadende", "vixenciaata", "descargadoen", "actualizadoen")
            .contains(nome)) {
            return "2026-03-01T00:00:00Z";
        }
        if (nome.equals("nif")) { return "B12345678"; }
        if (nome.equals("cau")) { return "CAU001"; }
        if (nome.equals("latitude")) { return 42.88; }
        if (nome.equals("lonxitude")) { return -8.54; }
        if (nome.equals("referenciacatastral")) { return "15053001800001"; }
        if (nome.equals("centrotransformacion")) { return "CT-MEIXIDE"; }
        if (nome.equals("comercializadora")) { return "Comercializadora Veciña"; }
        if (nome.equals("nome") || nome.equals("modelo") || nome.equals("motivo")) { return "Exemplo"; }
        if (nome.endsWith("links")) { return mapa("self", mapa("href", "/exemplo")); }
        if (nome.equals("referencia")) { return "CT-MEIXIDE"; }
        if (nome.equals("tipo")) { return "CONSTANTE"; }
        if (nome.equals("versionnorma")) { return "v1"; }
        if (nome.equals("fonte")) { return "CSV_LECTURAS"; }
        if (nome.equals("rol")) { return "SOCIE"; }
        if (nome.equals("estado")) { return "ACTIVO"; }
        if (nome.equals("tecnoloxia")) { return "FOTOVOLTAICA"; }
        if (nome.equals("coeficientes")) {
            return List.of(mapa("puntoId", "0192f7c0-0000-7000-8000-000000000001", "beta", 135464));
        }
        if (nome.equals("evidencias")) {
            return List.of(mapa("tipo", "CENTRO_TRANSFORMACION", "referencia", "CT-MEIXIDE", "instante", "2026-03-01T00:00:00Z"));
        }
        if (nome.equals("asentos")) {
            return List.of(mapa("puntoId", "0192f7c0-0000-7000-8000-000000000001", "deltaWh", -120));
        }
        if (nome.equals("inversores")) {
            return List.of(mapa("potenciaMaximaW", 2_000_000, "modelo", "Inversor de proba"));
        }
        return exemplo(prop, openApi, profundidade + 1);
    }

    private Object exemploPrimitivo(Schema<?> schema, String campo) {
        if (schema.getEnum() != null && !schema.getEnum().isEmpty()) { return schema.getEnum().getFirst(); }
        if (schema.getAdditionalProperties() != null) { return new java.util.LinkedHashMap<>(); }
        return switch (schema.getType() == null ? "string" : schema.getType()) {
            case "integer" -> 1;
            case "number" -> 1.0;
            case "boolean" -> true;
            case "array" -> List.of();
            default -> campo;
        };
    }

    static Map<String, Object> mapa(Object... pares) {
        Map<String, Object> mapa = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) { mapa.put((String) pares[i], pares[i + 1]); }
        return mapa;
    }
}
