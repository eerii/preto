package gal.preto.proximidade;

import io.swagger.v3.oas.annotations.Hidden;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.view.RedirectView;

@Controller
@Hidden
public class MapaController {

    private static final MediaType HTML = new MediaType("text", "html", StandardCharsets.UTF_8);

    @GetMapping("/mapa")
    RedirectView mapa() { return new RedirectView("/mapa/"); }

    @GetMapping("/mapa/")
    ResponseEntity<Resource> indice() {
        return ResponseEntity.ok().contentType(HTML)
            .body(new ClassPathResource("static/mapa/index.html"));
    }
}
