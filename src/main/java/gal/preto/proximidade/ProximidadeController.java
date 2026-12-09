package gal.preto.proximidade;

import gal.preto.acceso.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.comun.HalPage;
import gal.preto.instalacion.*;
import gal.preto.punto.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Validacións de proximidade", description = "Comprobación normativa da distancia do punto á instalación.")
public class ProximidadeController {

    private final PuntoRepository puntos;
    private final ValidacionRepository validacions;
    private final ProximidadeService proximidade;
    private final InstalacionRepository instalacions;
    private final ActividadeRepository actividades;
    private final Autorizacion autorizacion;

    public ProximidadeController(PuntoRepository puntos, ValidacionRepository validacions,
        ProximidadeService proximidade, InstalacionRepository instalacions,
        ActividadeRepository actividades, Autorizacion autorizacion) {
        this.puntos = puntos;
        this.validacions = validacions;
        this.proximidade = proximidade;
        this.instalacions = instalacions;
        this.actividades = actividades;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/puntos-subministro/{cups}/validacions")
    @Operation(summary = "Lista as validacións de proximidade dun punto")
    HalPage<ValidacionApi.ValidacionResumo> listar(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        PuntoSubministro punto = puntos.porCups(cups);
        autorizacion.exixirVerPunto(punto.id());
        Paxinacion pax = Paxinacion.de(page, size, sort, Set.of("instante", "id"), "instante");
        if (sort == null) { pax = new Paxinacion(pax.page(), pax.size(), "instante", true); }
        List<ValidacionApi.ValidacionResumo> items = validacions.listar(punto.id(), pax).stream()
            .map(ValidacionApi.ValidacionResumo::de).toList();
        return HalPage.de("validacions", items, validacions.contar(punto.id()), pax, peticion.getRequestURI());
    }

    @PostMapping("/puntos-subministro/{cups}/validacions")
    @Operation(summary = "Valida a proximidade dun punto contra a instalación")
    @Transactional
    ResponseEntity<ValidacionApi.ValidacionDetalle> validar(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups,
        @Parameter(description = "Versión da norma, v1 ou v2", example = "v2")
        @RequestHeader(name = "API-Version", required = false) String apiVersion,
        @RequestBody(required = false) ValidacionApi.ValidacionCrear corpo) {
        PuntoSubministro punto = puntos.porCups(cups);
        autorizacion.exixirXestionComunidade(punto.comunidadeId());
        Instalacion instalacion = instalacions.primeiraDaComunidade(punto.comunidadeId());
        ValidacionProximidade.VersionNorma version = ValidacionApi.version(
            corpo == null ? null : corpo.versionNorma(), apiVersion);
        List<ValidacionProximidade.Evidencia> evidencias = ValidacionApi.evidencias(
            corpo == null ? List.of() : corpo.evidencias(), Instant.now());
        ValidacionProximidade validacion = proximidade.avaliar(instalacion, punto, version,
            evidencias);
        validacions.gardar(validacion);
        actividades.rexistrar(punto.comunidadeId(), "validacion",
            "validación " + punto.cups());
        if (punto.estado() == PuntoSubministro.Estado.PENDENTE || punto.estado() == PuntoSubministro.Estado.REVISAR) {
            puntos.actualizar(new PuntoSubministro(punto.id(), punto.comunidadeId(),
                punto.cups(), punto.coordenadas(), punto.referenciaCatastral(),
                punto.centroTransformacion(), punto.comercializadora(),
                PuntoSubministro.Estado.ACTIVO, null));
        }
        return ResponseEntity.created(URI.create("/validacions/" + validacion.id()))
            .body(ValidacionApi.ValidacionDetalle.de(validacion, cups));
    }

    @GetMapping("/validacions/{id}")
    @Operation(summary = "Consulta unha validación de proximidade")
    ValidacionApi.ValidacionDetalle ver(
        @Parameter(description = "Identificador da validación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        ValidacionProximidade validacion = validacions.porId(id);
        PuntoSubministro punto = puntos.porId(validacion.puntoId());
        autorizacion.exixirVerPunto(punto.id());
        return ValidacionApi.ValidacionDetalle.de(validacion, punto.cups());
    }
}
