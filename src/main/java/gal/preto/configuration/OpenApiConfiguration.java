package gal.preto.configuration;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.*;
import io.swagger.v3.oas.models.responses.*;
import java.util.*;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI preto() {
        return new OpenAPI().info(new Info()
            .title("Preto")
            .version("v1")
            .description("Xestión de grupos de autoconsumo colectivo de proximidade. "
                + "Fins educativos, non é asesoramento xurídico."));
    }

    @Bean
    OpenApiCustomizer respostasComuns() {
        return openApi -> {
            Components componentes = openApi.getComponents() == null
                ? new Components() : openApi.getComponents();
            componenteErro(componentes);
            componenteRespostas(componentes);
            componentes.addSecuritySchemes("codigoAcceso", new io.swagger.v3.oas.models.security.SecurityScheme()
                .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.APIKEY)
                .in(io.swagger.v3.oas.models.security.SecurityScheme.In.HEADER)
                .name("Authorization")
                .description("Codigo <codigo> ou Bearer <token>"));
            componentes.getSecuritySchemes().get("codigoAcceso")
                .addExtension("x-scalar-token-prefix", "Codigo");
            openApi.addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement()
                .addList("codigoAcceso"));
            openApi.setComponents(componentes);
            if (openApi.getPaths() == null) { return; }
            openApi.getPaths().forEach((ruta, item) -> item.readOperationsMap()
                .forEach((metodo, operacion) -> completar(ruta, operacion, metodo)));
        };
    }

    private void completar(String ruta, Operation operacion, PathItem.HttpMethod metodo) {
        ApiResponses respostas = operacion.getResponses() == null
            ? new ApiResponses() : operacion.getResponses();
        for (String codigo : List.of("400", "401", "403", "404", "409", "422")) {
            if (!respostas.containsKey(codigo)) {
                respostas.addApiResponse(codigo, referencia("Problem" + codigo));
            }
        }
        operacion.setResponses(respostas);
        if (metodo == PathItem.HttpMethod.POST) {
            operacion.addParametersItem(cabeceira("Idempotency-Key",
                "Clave para repetir un POST sen duplicar o efecto"));
        }
        if (metodo == PathItem.HttpMethod.PUT || metodo == PathItem.HttpMethod.PATCH) {
            operacion.addParametersItem(cabeceira("If-Match", "ETag da versión coñecida"));
        }
        if (metodo == PathItem.HttpMethod.GET) {
            operacion.addParametersItem(cabeceira("If-None-Match", "ETag en caché"));
            ApiResponse ok = respostas.get("200");
            if (ok != null) {
                ok.addHeaderObject("ETag", new io.swagger.v3.oas.models.headers.Header()
                    .description("Versión do recurso"));
            }
        }
        ApiResponse aceptada = respostas.get("202");
        if (aceptada != null) {
            aceptada.addHeaderObject("Retry-After", new io.swagger.v3.oas.models.headers.Header()
                .description("Segundos antes de reintentar"));
        }
        if (metodo == PathItem.HttpMethod.POST && ruta.endsWith("/validacions")) {
            operacion.addExtension("x-badges", List.of(OpenApiExemplos.mapa("name", "v2", "position", "before")));
        }
    }

    private Parameter cabeceira(String nome, String descricion) {
        return new HeaderParameter().name(nome).description(descricion)
            .schema(new Schema<String>().type("string"));
    }

    @Bean
    OpenApiCustomizer extensiones() {
        return openApi -> {
            openApi.addExtension("x-tagGroups", List.of(
                OpenApiExemplos.mapa("name", "Acceso", "tags", List.of("Códigos de acceso")),
                OpenApiExemplos.mapa("name", "Comunidade", "tags", List.of("Comunidades",
                    "Puntos de subministro", "Instalacións", "Series de lectura", "Plano")),
                OpenApiExemplos.mapa("name", "Normativa", "tags",
                    List.of("Validacións de proximidade")),
                OpenApiExemplos.mapa("name", "Reparto", "tags", List.of("Acordos de reparto",
                    "Versións de coeficientes", "Repartos", "Liquidacións")),
                OpenApiExemplos.mapa("name", "Datos", "tags", List.of("Importacións"))));
            Map<String, Object> local = new java.util.LinkedHashMap<>();
            local.put("name", "Local");
            local.put("variables", List.of(OpenApiExemplos.mapa("name", "baseUrl", "default",
                "http://localhost:8080")));
            openApi.addExtension("x-scalar-environments", List.of(local));
        };
    }

    private void componenteErro(Components componentes) {
        ObjectSchema erro = new ObjectSchema();
        erro.description("Erro en application/problem+json");
        erro.addProperty("type", new StringSchema().format("uri")
            .description("Tipo do erro").example("/erros/datos-invalidos"));
        erro.addProperty("title", new StringSchema()
            .description("Título do erro").example("Datos inválidos"));
        erro.addProperty("status", new IntegerSchema()
            .description("Código HTTP").example(422));
        erro.addProperty("detail", new StringSchema()
            .description("Explicación do erro").example("cups: CUPS de 22 caracteres"));
        erro.addProperty("instance", new StringSchema().format("uri")
            .description("Ruta que fallou").example("/puntos-subministro"));
        ArraySchema erros = new ArraySchema();
        erros.setItems(new ObjectSchema());
        erros.description("Erros por campo");
        erros.setExample(List.of(OpenApiExemplos.mapa("campo", "cups",
            "motivo", "CUPS de 22 caracteres")));
        erro.addProperty("errors", erros);
        componentes.addSchemas("ProblemaErro", erro);
    }

    private void componenteRespostas(Components componentes) {
        for (Map.Entry<String, String> entrada : new java.util.TreeMap<>(Map.of(
            "400", "Petición inválida",
            "401", "Sen autenticación",
            "403", "Sen permiso",
            "404", "Recurso non atopado",
            "409", "Conflicto co estado actual",
            "422", "Datos inválidos")).entrySet()) {
            componentes.addResponses("Problem" + entrada.getKey(), new ApiResponse()
                .description(entrada.getValue())
                .content(new Content().addMediaType("application/problem+json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemaErro")))));
        }
    }

    private ApiResponse referencia(String nome) {
        return new ApiResponse().$ref("#/components/responses/" + nome);
    }
}
