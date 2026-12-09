package gal.preto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import gal.preto.comun.ErroDominio;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocContratoTest {

    private static final Pattern RUTA_TABOA =
        Pattern.compile("^\\| `(GET|POST|PUT|PATCH|DELETE) (/[^`]+)` \\|");
    private static final Pattern SUBCOLECCION =
        Pattern.compile("`(/comunidades/\\{id\\}/[a-z-]+)`");
    private static final Pattern RUTA_OAS = Pattern.compile("^  (/[^:]+):$");
    private static final Pattern TIPO_ERRO = Pattern.compile("^\\| `(/erros/[^`]+)` \\|");

    private final MockMvc mockMvc;

    DocContratoTest(@Autowired MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void rutas_documentadas_coinciden_co_oas() throws Exception {
        String documentadas = Files.readString(Path.of("docs/api/endpoints.md"),
            StandardCharsets.UTF_8);
        String oas = mockMvc.perform(get("/v3/api-docs.yaml"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(rutasDocumentadas(documentadas), rutasOas(oas));
    }

    @Test
    void tipos_de_erro_documentados_coinciden_co_catalogo() throws Exception {
        String documentadas = Files.readString(Path.of("docs/api/endpoints.md"),
            StandardCharsets.UTF_8);
        Set<String> records = tiposDosRecords();
        assertEquals(records, Set.copyOf(ErroDominio.tipos()));
        assertEquals(records, tiposErro(documentadas));
    }

    private Set<String> tiposDosRecords() {
        Set<String> tipos = new LinkedHashSet<>();
        for (Class<?> record : ErroDominio.class.getPermittedSubclasses()) {
            try {
                var constructor = record.getDeclaredConstructors()[0];
                Object[] args = new Object[constructor.getParameterCount()];
                Class<?>[] tiposParametros = constructor.getParameterTypes();
                for (int i = 0; i < args.length; i++) {
                    args[i] = tiposParametros[i] == String.class ? "exemplo"
                        : tiposParametros[i] == int.class ? 0 : List.of();
                }
                ErroDominio erro = (ErroDominio) constructor.newInstance(args);
                tipos.add(erro.type());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(record.getName(), e);
            }
        }
        return tipos;
    }

    private Set<String> rutasDocumentadas(String texto) {
        Set<String> rutas = new LinkedHashSet<>();
        for (String liña : texto.split("\\R")) {
            Matcher ruta = RUTA_TABOA.matcher(liña);
            if (ruta.find()) {
                rutas.add(normalizar(ruta.group(1) + " " + ruta.group(2)));
            }
            Matcher subcoleccion = SUBCOLECCION.matcher(liña);
            while (subcoleccion.find()) {
                rutas.add(normalizar("GET " + subcoleccion.group(1)));
            }
        }
        return rutas;
    }

    private Set<String> rutasOas(String yaml) {
        Set<String> rutas = new LinkedHashSet<>();
        boolean dentro = false;
        for (String liña : yaml.split("\\R")) {
            if ("paths:".equals(liña)) {
                dentro = true;
                continue;
            }
            if (dentro && liña.startsWith("components:")) {
                break;
            }
            if (dentro) {
                Matcher ruta = RUTA_OAS.matcher(liña);
                if (ruta.matches() && !ruta.group(1).startsWith("/scalar")) {
                    rutas.add(ruta.group(1));
                }
            }
        }
        Set<String> metodos = new LinkedHashSet<>();
        for (String ruta : rutas) {
            for (String metodo : metodos(yaml, ruta)) {
                metodos.add(normalizar(metodo + " " + ruta));
            }
        }
        return metodos;
    }

    private Set<String> metodos(String yaml, String ruta) {
        Set<String> metodos = new LinkedHashSet<>();
        String bloque = yaml.substring(yaml.indexOf("  " + ruta + ":"));
        int fin = bloque.indexOf("\n  /", 1);
        if (fin < 0) {
            fin = bloque.indexOf("\ncomponents:");
        }
        for (String liña : bloque.substring(0, fin < 0 ? bloque.length() : fin).split("\\R")) {
            if (liña.startsWith("    ") && !liña.startsWith("     ")
                && liña.trim().endsWith(":")) {
                String metodo = liña.trim().replace(":", "").toUpperCase();
                if (Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(metodo)) {
                    metodos.add(metodo);
                }
            }
        }
        return metodos;
    }

    private Set<String> tiposErro(String texto) {
        Set<String> tipos = new LinkedHashSet<>();
        boolean dentro = false;
        for (String liña : texto.split("\\R")) {
            if (liña.startsWith("## Erros")) {
                dentro = true;
                continue;
            }
            if (dentro && liña.startsWith("## ")) {
                break;
            }
            if (dentro) {
                Matcher tipo = TIPO_ERRO.matcher(liña);
                if (tipo.find()) {
                    tipos.add(tipo.group(1));
                }
            }
        }
        return tipos;
    }

    private String normalizar(String ruta) {
        return ruta.replaceAll("\\{[^}]+\\}", "{}");
    }
}
