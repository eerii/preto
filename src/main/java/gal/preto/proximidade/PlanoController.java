package gal.preto.proximidade;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Plano", description = "Plano UTM 29N da comunidade e busca do edificio máis próximo.")
public class PlanoController {

    private final PlanoService planos;
    private final Autorizacion autorizacion;

    public PlanoController(PlanoService planos, Autorizacion autorizacion) {
        this.planos = planos;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/comunidades/{id}/plano")
    @Operation(summary = "Le o plano dunha comunidade en UTM 29N")
    PlanoApi.Plano plano(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        autorizacion.exixirVerComunidade(id);
        PlanoApi.Plano plano = planos.plano(id);
        if (!autorizacion.actual().consulta()) { return plano; }
        var puntos = plano.puntos().stream().map(p -> new PlanoApi.PuntoPlano(null, p.rc(),
            p.aneis(), p.centroide(), p.distanciaMetros(), p.estado(), p.veredicto(), p.beta(),
            p.consumoMedioWhDia(), p.autoconsumoMedioWhDia())).toList();
        return new PlanoApi.Plano(plano.instalacion(), puntos, plano.lugares(), plano.fondo());
    }

    @GetMapping("/comunidades/{id}/edificio")
    @Operation(summary = "Atopa o edificio do Catastro máis próximo a un punto UTM")
    PlanoApi.EdificioResposta edificio(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Coordenada X en UTM 29N, en metros", example = "507727")
        @RequestParam int utmX,
        @Parameter(description = "Coordenada Y en UTM 29N, en metros", example = "4743417")
        @RequestParam int utmY) {
        autorizacion.exixirVerComunidade(id);
        try {
            return planos.edificio(id, utmX, utmY);
        } catch (CatastroNonDisponible e) { throw new ErroApi(new ErroDominio.CatastroNonDisponible()); }
    }
}
