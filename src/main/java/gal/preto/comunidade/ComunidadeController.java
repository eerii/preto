package gal.preto.comunidade;

import gal.preto.acceso.*;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.liquidacion.*;
import gal.preto.notificacion.*;
import gal.preto.punto.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Comunidades", description = "Alta, consulta e modificación da comunidade e os seus agregados públicos.")
public class ComunidadeController {

    private static final Set<String> ORDEN = Set.of("nome", "estado", "creadaEn", "id");
    private static final Set<String> ORDEN_PUNTOS = Set.of("estado", "comunidadeId", "id");

    private final ComunidadeRepository repositorio;
    private final PuntoRepository puntos;
    private final LiquidacionRepository liquidacions;
    private final ConsentimentoRepository consentimentos;
    private final CodigoRepository codigos;
    private final NotificacionRepository notificacions;
    private final Autorizacion autorizacion;

    public ComunidadeController(ComunidadeRepository repositorio, PuntoRepository puntos,
        LiquidacionRepository liquidacions, ConsentimentoRepository consentimentos,
        CodigoRepository codigos, NotificacionRepository notificacions,
        Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.puntos = puntos;
        this.liquidacions = liquidacions;
        this.consentimentos = consentimentos;
        this.codigos = codigos;
        this.notificacions = notificacions;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/comunidades")
    @Operation(summary = "Lista as comunidades visibles para a sesión")
    HalPage<ComunidadeApi.ComunidadeResumo> listar(
        @Parameter(description = "Filtra polo nome da comunidade")
        @RequestParam(required = false) String nome,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "nome");
        List<UUID> permitidas = autorizacion.comunidadesVisibles();
        List<ComunidadeApi.ComunidadeResumo> items = repositorio.listar(nome, estado, pax, permitidas)
            .stream().map(ComunidadeApi.ComunidadeResumo::de).toList();
        return HalPage.de("comunidades", items, repositorio.contar(nome, estado, permitidas), pax, peticion.getRequestURI());
    }

    @GetMapping("/comunidades/{comunidadeId}/puntos-subministro")
    @Operation(summary = "Lista os puntos de subministro dunha comunidade")
    HalPage<PuntoApi.PuntoResumo> puntos(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID comunidadeId,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirXestionComunidade(comunidadeId);
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN_PUNTOS, "id");
        List<PuntoApi.PuntoResumo> items = puntos.listar(comunidadeId, null, null, null, pax)
            .stream().map(PuntoApi.PuntoResumo::de).toList();
        return HalPage.de("puntos-subministro", items,
            puntos.contar(comunidadeId, null, null, null), pax, peticion.getRequestURI());
    }

    @GetMapping("/comunidades/{id}/publico")
    @Operation(summary = "Le o agregado público da comunidade")
    ComunidadeApi.Publico publico(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Liquidacion pechada = liquidacions.ultimaPechada(id);
        if (pechada == null) { throw new ErroApi(new ErroDominio.NonAtopado("O agregado público")); }
        long autoconsumo = 0;
        long excedente = 0;
        int socias = 0;
        for (Liquidacion.LiniaLiquidacion linia : pechada.linias()) {
            if (consentimentos.publico(linia.puntoId(), id)) {
                autoconsumo += linia.autoconsumo().valor();
                excedente += linia.excedente().valor();
                socias++;
            }
        }
        if (socias < 5) { throw new ErroApi(new ErroDominio.NonAtopado("O agregado público")); }
        return new ComunidadeApi.Publico(id, pechada.periodo().toString(),
            autoconsumo + excedente, autoconsumo, excedente, socias);
    }

    @PutMapping("/comunidades/{id}/consentimento")
    @Operation(summary = "Cambia a visibilidade pública dos puntos da comunidade")
    ComunidadeApi.Consentimento consentimento(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @RequestBody ComunidadeApi.Consentimento corpo) {
        autorizacion.exixirXestionComunidade(id);
        for (UUID puntoId : corpo.puntos()) {
            if (!puntos.porId(puntoId).comunidadeId().equals(id)) {
                throw new ErroApi(new ErroDominio.NonAtopado("O punto de subministro"));
            }
            consentimentos.gardar(puntoId, id, corpo.publico());
        }
        return corpo;
    }

    @GetMapping("/comunidades/{id}/notificacions")
    @Operation(summary = "Lista as notificacións dunha comunidade")
    java.util.List<NotificacionApi.NotificacionVista> notificacions(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        autorizacion.exixirVerComunidade(id);
        return notificacions.deComunidade(id).stream().map(NotificacionApi.NotificacionVista::de)
            .toList();
    }

    @org.springframework.web.bind.annotation.PatchMapping("/comunidades/{id}/notificacions/{notificacionId}")
    @Operation(summary = "Marca unha notificación como lida")
    NotificacionApi.NotificacionVista leida(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Identificador da notificación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID notificacionId) {
        autorizacion.exixirVerComunidade(id);
        return NotificacionApi.NotificacionVista.de( notificacions.marcarLeida(notificacionId, id));
    }

    @PostMapping("/comunidades")
    @Operation(summary = "Crea unha comunidade")
    ResponseEntity<ComunidadeApi.ComunidadeDetalle> crear(@Valid @RequestBody ComunidadeApi.ComunidadeCrear corpo) {
        if (repositorio.existeNif(corpo.nif(), null)) {
            throw new ErroApi(new ErroDominio.NifDuplicado(corpo.nif()));
        }
        Comunidade comunidade = Comunidade.nova(corpo.nome(), corpo.cau(), corpo.nif(),
            Instant.now());
        repositorio.gardar(comunidade);
        var xestion = codigos.crear(comunidade.id(), "XESTION").codigo();
        var consulta = codigos.crear(comunidade.id(), "CONSULTA").codigo();
        var recuperacion = codigos.crear(comunidade.id(), "RECUPERACION").codigo();
        return ResponseEntity.created(URI.create("/comunidades/" + comunidade.id()))
            .body(ComunidadeApi.ComunidadeDetalle.de(comunidade,
                new ComunidadeApi.Codigos(xestion, consulta, recuperacion)));
    }

    @GetMapping("/comunidades/{id}")
    @Operation(summary = "Consulta unha comunidade")
    ComunidadeApi.ComunidadeDetalle ver(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        autorizacion.exixirVerComunidade(id);
        return ComunidadeApi.ComunidadeDetalle.de(repositorio.porId(id));
    }

    @PatchMapping(path = "/comunidades/{id}", consumes = "application/json-patch+json")
    @Operation(summary = "Modifica unha comunidade")
    ComunidadeApi.ComunidadeDetalle modificar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @RequestBody List<JsonPatchOp> operacions) {
        autorizacion.exixirXestionComunidade(id);
        Comunidade actual = repositorio.porId(id);
        String nome = actual.nome();
        String nif = actual.nif();
        Comunidade.Estado estado = actual.estado();
        for (JsonPatchOp operacion : operacions) {
            if (!"replace".equals(operacion.op())) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("só se admite replace"));
            }
            switch (operacion.path()) {
                case "/nome" -> nome = operacion.texto();
                case "/nif" -> nif = operacion.texto();
                case "/estado" -> estado = Comunidade.Estado.valueOf(operacion.texto());
                default -> throw new ErroApi(new ErroDominio.PeticionInvalida(
                    "path descoñecido: " + operacion.path()));
            }
        }
        if (!nif.equals(actual.nif()) && repositorio.existeNif(nif, id)) {
            throw new ErroApi(new ErroDominio.NifDuplicado(nif));
        }
        Comunidade modificada = new Comunidade(id, nome, actual.cau(), nif, actual.creadaEn(),
            estado);
        repositorio.actualizar(modificada);
        return ComunidadeApi.ComunidadeDetalle.de(modificada);
    }

    @DeleteMapping("/comunidades/{id}")
    @Operation(summary = "Borra unha comunidade baleira")
    ResponseEntity<Void> borrar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        if (!autorizacion.esXestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        if (repositorio.tenElementos(id)) { throw new ErroApi(new ErroDominio.ComunidadeConElementos()); }
        repositorio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
