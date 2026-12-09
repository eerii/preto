package gal.preto.liquidacion;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.punto.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.YearMonth;
import java.util.*;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Liquidacións", description = "Liquidación económica do período, peche, rectificación e exportación.")
public class LiquidacionController {

    private static final Set<String> ORDEN = Set.of("periodo", "estado", "tipo", "id");

    private final LiquidacionRepository repositorio;
    private final LiquidacionService servizo;
    private final PuntoRepository puntos;
    private final Autorizacion autorizacion;

    public LiquidacionController(LiquidacionRepository repositorio, LiquidacionService servizo,
        PuntoRepository puntos, Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.servizo = servizo;
        this.puntos = puntos;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/liquidacions")
    @Operation(summary = "Lista as liquidacións visibles")
    HalPage<LiquidacionApi.LiquidacionResumo> listar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Filtra por período", example = "2026-03")
        @RequestParam(required = false) String periodo,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Filtra por tipo") @RequestParam(required = false) String tipo,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "periodo");
        YearMonth mes = periodo == null ? null : Periodo.de(periodo);
        List<UUID> permitidas = autorizacion.comunidadesVisibles();
        List<LiquidacionApi.LiquidacionResumo> items = repositorio
            .listar(comunidadeId, mes, estado, tipo, pax, permitidas)
            .stream().map(LiquidacionApi.LiquidacionResumo::de).toList();
        return HalPage.de("liquidacions", items,
            repositorio.contar(comunidadeId, mes, estado, tipo, permitidas), pax,
            peticion.getRequestURI());
    }

    @GetMapping("/comunidades/{comunidadeId}/liquidacions")
    @Operation(summary = "Lista as liquidacións dunha comunidade")
    HalPage<LiquidacionApi.LiquidacionResumo> daComunidade(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID comunidadeId,
        @Parameter(description = "Filtra por período", example = "2026-03")
        @RequestParam(required = false) String periodo,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Filtra por tipo") @RequestParam(required = false) String tipo,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirVerComunidade(comunidadeId);
        return listar(comunidadeId, periodo, estado, tipo, page, size, sort, peticion);
    }

    @PostMapping("/liquidacions")
    @Operation(summary = "Crea a liquidación dun reparto calculado")
    @Transactional
    ResponseEntity<LiquidacionApi.LiquidacionDetalle> crear(@Valid
        @RequestBody LiquidacionApi.LiquidacionCrear corpo) {
        Liquidacion liquidacion = servizo.crear(corpo.repartoId());
        autorizacion.exixirXestionComunidade(liquidacion.comunidadeId());
        return ResponseEntity.created(URI.create("/liquidacions/" + liquidacion.id()))
            .body(LiquidacionApi.LiquidacionDetalle.de(liquidacion));
    }

    @GetMapping("/liquidacions/{id}")
    @Operation(summary = "Consulta unha liquidación")
    LiquidacionApi.LiquidacionDetalle ver(
        @Parameter(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        return LiquidacionApi.LiquidacionDetalle.de(verConPermiso(id));
    }

    @PostMapping("/liquidacions/{id}/peche")
    @Operation(summary = "Pecha unha liquidación en borrador")
    @Transactional
    LiquidacionApi.LiquidacionDetalle pechar(
        @Parameter(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Liquidacion liquidacion = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(liquidacion.comunidadeId());
        return LiquidacionApi.LiquidacionDetalle.de(servizo.pechar(id));
    }

    @DeleteMapping("/liquidacions/{id}")
    @Operation(summary = "Borra unha liquidación en borrador")
    @Transactional
    ResponseEntity<Void> borrar(
        @Parameter(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        if (!autorizacion.esXestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        Liquidacion liquidacion = repositorio.porId(id);
        if (liquidacion.estado() == Liquidacion.Estado.PECHADA) {
            throw new ErroApi(new ErroDominio.LiquidacionPechada());
        }
        repositorio.borrar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/liquidacions/{id}/rectificacions")
    @Operation(summary = "Crea unha rectificativa con asentos compensatorios")
    @Transactional
    ResponseEntity<LiquidacionApi.LiquidacionDetalle> rectificar(
        @Parameter(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Valid @RequestBody LiquidacionApi.LiquidacionRectificar corpo) {
        Liquidacion orixinal = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(orixinal.comunidadeId());
        List<LiquidacionService.AsentoEntrada> asentos = corpo.asentos().stream()
            .map(a -> new LiquidacionService.AsentoEntrada(a.puntoId(), a.deltaWh())).toList();
        Liquidacion rectificativa = servizo.rectificar(id, corpo.motivo(), asentos);
        return ResponseEntity.created(URI.create("/liquidacions/" + rectificativa.id()))
            .body(LiquidacionApi.LiquidacionDetalle.de(rectificativa));
    }

    @GetMapping("/liquidacions/{id}/exportacion")
    @Operation(summary = "Exporta o resumo da liquidación en CSV")
    ResponseEntity<String> exportar(
        @Parameter(description = "Identificador da liquidación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Liquidacion liquidacion = verConPermiso(id);
        Set<UUID> ids = new HashSet<>();
        liquidacion.linias().forEach(l -> ids.add(l.puntoId()));
        String ficheiro = servizo.exportar(id, puntos.cups(ids));
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "csv"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reparto-"
                + liquidacion.periodo() + ".csv\"")
            .body(ficheiro);
    }

    @GetMapping("/puntos-subministro/{cups}/liquidacions")
    @Operation(summary = "Lista as liquidacións dun punto de subministro")
    HalPage<LiquidacionApi.LiquidacionResumo> doPunto(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        PuntoSubministro punto = puntos.porCups(cups);
        autorizacion.exixirVerPunto(punto.id());
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "periodo");
        List<LiquidacionApi.LiquidacionResumo> items = repositorio.porPunto(punto.id(), pax).stream()
            .map(LiquidacionApi.LiquidacionResumo::de).toList();
        return HalPage.de("liquidacions", items, repositorio.contarPorPunto(punto.id()), pax, peticion.getRequestURI());
    }

    private Liquidacion verConPermiso(UUID id) {
        Liquidacion liquidacion = repositorio.porId(id);
        autorizacion.exixirVerLiquidacion(liquidacion.comunidadeId(),
            liquidacion.linias().stream().map(Liquidacion.LiniaLiquidacion::puntoId).toList());
        return liquidacion;
    }
}
