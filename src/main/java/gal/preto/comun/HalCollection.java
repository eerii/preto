package gal.preto.comun;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.*;

public record HalCollection<T>(
    @JsonProperty("_embedded") Map<String, List<T>> embedded,
    @JsonProperty("_links") Map<String, Map<String, String>> links
) {

    public static <T> HalCollection<T> de(String nome, List<T> items, Map<String, Map<String, String>> links) {
        return new HalCollection<>(Map.of(nome, items), links);
    }
}
