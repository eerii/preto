package gal.preto.reparto;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@Tag(name = "Repartos", description = "Cálculo do reparto dun período e seguimento do seu estado.")
public class RepartoController {

    private static final Set<String> ORDEN = Set.of("periodo", "estado", "solicitadoEn", "id");

    private final RepartoRepository repositorio;
    private final RepartoService servizo;
    private final RepartoEventos eventos;
    private final Autorizacion autorizacion;

    public RepartoController(RepartoRepository repositorio, RepartoService servizo,
        RepartoEventos eventos, Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.servizo = servizo;
        this.eventos = eventos;
        this.autorizacion = autorizacion;
    }

    @PostMapping("/repartos")
    @Operation(summary = "Solicita o reparto mensual dunha comunidade")
    @Transactional
    ResponseEntity<RepartoApi.RepartoDetalle> crear(@Valid @RequestBody RepartoApi.RepartoCrear corpo) {
        autorizacion.exixirXestionComunidade(corpo.comunidadeId());
        Reparto reparto = servizo.solicitar(corpo.comunidadeId(),
            Periodo.de(corpo.periodo()), corpo.versionCoeficientesId());
        return ResponseEntity.accepted()
            .location(URI.create("/repartos/" + reparto.id()))
            .header(HttpHeaders.RETRY_AFTER, "1")
            .body(RepartoApi.RepartoDetalle.de(reparto));
    }

    @GetMapping("/repartos")
    @Operation(summary = "Lista os repartos visibles")
    HalPage<RepartoApi.RepartoResumo> listar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Filtra por período", example = "2026-03")
        @RequestParam(required = false) String periodo,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "solicitadoEn");
        YearMonth mes = periodo == null ? null : Periodo.de(periodo);
        List<UUID> permitidas = autorizacion.comunidadesVisibles();
        List<RepartoApi.RepartoResumo> items = repositorio.listar(comunidadeId, mes, estado, pax,
                permitidas)
            .stream().map(RepartoApi.RepartoResumo::de).toList();
        return HalPage.de("repartos", items, repositorio.contar(comunidadeId, mes, estado,
            permitidas), pax, peticion.getRequestURI());
    }

    @GetMapping("/comunidades/{comunidadeId}/repartos")
    @Operation(summary = "Lista os repartos dunha comunidade")
    HalPage<RepartoApi.RepartoResumo> daComunidade(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID comunidadeId,
        @Parameter(description = "Filtra por período", example = "2026-03")
        @RequestParam(required = false) String periodo,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirVerComunidade(comunidadeId);
        return listar(comunidadeId, periodo, estado, page, size, sort, peticion);
    }

    @GetMapping("/repartos/{id}")
    @Operation(summary = "Consulta un reparto")
    RepartoApi.RepartoDetalle ver(
        @Parameter(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Reparto reparto = repositorio.porId(id);
        autorizacion.exixirVerComunidade(reparto.comunidadeId());
        return RepartoApi.RepartoDetalle.de(reparto);
    }

    @GetMapping(value = "/repartos/{id}/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Segue o estado dun reparto por SSE")
    SseEmitter eventos(
        @Parameter(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Reparto reparto = repositorio.porId(id);
        autorizacion.exixirVerComunidade(reparto.comunidadeId());
        SseEmitter emisor = eventos.rexistrar(id);
        try {
            emisor.send(SseEmitter.event().name("estado").data(java.util.Map.of(
                "id", id, "estado", reparto.estado().name())));
        } catch (java.io.IOException e) { emisor.completeWithError(e); }
        return emisor;
    }

    @GetMapping("/repartos/{id}/resultado")
    @Operation(summary = "Le os totais do reparto por socie")
    List<RepartoApi.ResultadoVista> resultado(
        @Parameter(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        return RepartoApi.resultado(calculado(id));
    }

    @GetMapping("/repartos/{id}/resultado/detalle")
    @Operation(summary = "Le o detalle horario do reparto por socie")
    List<RepartoApi.ResultadoDetalle> resultadoDetalle(
        @Parameter(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        return calculado(id).resultado().stream().map(RepartoApi.ResultadoDetalle::de).toList();
    }

    @DeleteMapping("/repartos/{id}")
    @Operation(summary = "Borra un reparto en cola ou fallido")
    @Transactional
    ResponseEntity<Void> borrar(
        @Parameter(description = "Identificador do reparto", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Reparto reparto = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(reparto.comunidadeId());
        if (reparto.estado() != Reparto.Estado.EN_COLA && reparto.estado() != Reparto.Estado.FALLIDO) {
            throw new ErroApi(new ErroDominio.RepartoCalculado());
        }
        repositorio.borrar(id);
        return ResponseEntity.noContent().build();
    }

    private Reparto calculado(UUID id) {
        Reparto reparto = repositorio.porId(id);
        autorizacion.exixirVerComunidade(reparto.comunidadeId());
        if (reparto.estado() != Reparto.Estado.CALCULADO) {
            throw new ErroApi(new ErroDominio.RepartoNonCalculado());
        }
        return reparto;
    }
}
