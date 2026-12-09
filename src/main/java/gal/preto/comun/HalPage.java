package gal.preto.comun;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Schema(description = "Páxina HAL dunha colección")
public record HalPage<T>(
    @Schema(description = "Elementos da páxina, co nome da colección")
    @JsonProperty("_embedded") Map<String, List<T>> embedded,
    @Schema(description = "Ligazóns de paxinación")
    @JsonProperty("_links") Map<String, Map<String, String>> links,
    @Schema(description = "Metadatos da páxina") PageMetadata page
) {

    @Schema(description = "Metadatos da páxina")
    public record PageMetadata(
        @Schema(description = "Tamaño da páxina", example = "20") int size,
        @Schema(description = "Total de elementos", example = "25") long totalElements,
        @Schema(description = "Total de páxinas", example = "2") int totalPages,
        @Schema(description = "Páxina actual, comeza en 0", example = "0") int number) {
    }

    public record Paxinacion(int page, int size, String campo, boolean descendente) {

        public static Paxinacion de(String page, String size, String sort, Set<String> permitidos, String porDefecto) {
            int numero = enteiro(page, 0, "page");
            int tamano = enteiro(size, 20, "size");
            if (numero < 0) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("page non pode ser negativa"));
            }
            if (tamano < 1 || tamano > 100) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("size debe estar entre 1 e 100"));
            }
            String campo = porDefecto;
            boolean descendente = false;
            if (sort != null && !sort.isBlank()) {
                descendente = sort.startsWith("-");
                campo = descendente ? sort.substring(1) : sort;
                if (!permitidos.contains(campo)) {
                    throw new ErroApi(new ErroDominio.PeticionInvalida(
                        "sort fóra da lista: " + campo));
                }
            }
            return new Paxinacion(numero, tamano, campo, descendente);
        }
        private static int enteiro(String valor, int porDefecto, String nome) {
            if (valor == null || valor.isBlank()) { return porDefecto; }
            try {
                return Integer.parseInt(valor);
            } catch (NumberFormatException e) {
                throw new ErroApi(new ErroDominio.PeticionInvalida(nome + " non é un enteiro"));
            }
        }
    }

    public static <T> HalPage<T> de(String nome, List<T> items, long total, Paxinacion pax, String uri) {
        int totalPages = pax.size() == 0 ? 0 : (int) ((total + pax.size() - 1) / pax.size());
        Map<String, Map<String, String>> links = new LinkedHashMap<>();
        links.put("self", link(uri, pax, pax.page()));
        if (pax.page() + 1 < totalPages) { links.put("next", link(uri, pax, pax.page() + 1)); }
        if (pax.page() > 0) { links.put("prev", link(uri, pax, pax.page() - 1)); }
        if (totalPages > 0) {
            links.put("first", link(uri, pax, 0));
            links.put("last", link(uri, pax, totalPages - 1));
        }
        return new HalPage<>(Map.of(nome, items), links, new PageMetadata(pax.size(), total, totalPages, pax.page()));
    }

    public static Map<String, String> link(String href) { return Map.of("href", href); }

    private static Map<String, String> link(String uri, Paxinacion pax, int page) {
        StringBuilder href = new StringBuilder(uri)
            .append("?page=").append(page)
            .append("&size=").append(pax.size());
        if (!"id".equals(pax.campo())) {
            href.append("&sort=").append(URLEncoder.encode(
                (pax.descendente() ? "-" : "") + pax.campo(), StandardCharsets.UTF_8));
        }
        return link(href.toString());
    }
}
