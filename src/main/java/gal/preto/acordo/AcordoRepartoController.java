package gal.preto.acordo;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.comunidade.*;
import gal.preto.punto.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Acordos de reparto", description = "Acordo asinado polas socias e as súas adhesións por punto.")
public class AcordoRepartoController {

    private static final Set<String> ORDEN = Set.of("estado", "dataRecepcion", "id");

    private final AcordoRepository repositorio;
    private final AcordoTransicions transicions;
    private final ComunidadeRepository comunidades;
    private final PuntoRepository puntos;
    private final Autorizacion autorizacion;

    public AcordoRepartoController(AcordoRepository repositorio,
        AcordoTransicions transicions, ComunidadeRepository comunidades,
        PuntoRepository puntos, Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.transicions = transicions;
        this.comunidades = comunidades;
        this.puntos = puntos;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/acordos-reparto")
    @Operation(summary = "Lista os acordos de reparto visibles")
    HalPage<AcordoApi.AcordoResumo> listar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "id");
        List<UUID> permitidas = autorizacion.comunidadesVisibles();
        List<AcordoApi.AcordoResumo> items = repositorio.listar(comunidadeId, estado, pax, permitidas)
            .stream().map(AcordoApi.AcordoResumo::de).toList();
        return HalPage.de("acordos-reparto", items,
            repositorio.contar(comunidadeId, estado, permitidas), pax, peticion.getRequestURI());
    }

    @GetMapping("/comunidades/{comunidadeId}/acordos-reparto")
    @Operation(summary = "Lista os acordos dunha comunidade")
    HalPage<AcordoApi.AcordoResumo> daComunidade(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID comunidadeId,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirVerComunidade(comunidadeId);
        return listar(comunidadeId, null, page, size, sort, peticion);
    }

    @PostMapping("/acordos-reparto")
    @Operation(summary = "Crea un acordo de reparto en borrador")
    @Transactional
    ResponseEntity<AcordoApi.AcordoDetalle> crear(@Valid @RequestBody AcordoApi.AcordoCrear corpo) {
        autorizacion.exixirXestionComunidade(corpo.comunidadeId());
        Comunidade comunidade = comunidades.porId(corpo.comunidadeId());
        if (comunidade.estado() != Comunidade.Estado.ACTIVA) {
            throw new ErroApi(new ErroDominio.ComunidadeArquivada());
        }
        if (repositorio.existeVixente(corpo.comunidadeId())) {
            throw new ErroApi(new ErroDominio.AcordoVixente());
        }
        AcordoReparto acordo = AcordoReparto.novo(corpo.comunidadeId(), corpo.dataRecepcion());
        repositorio.gardar(acordo);
        return ResponseEntity.created(URI.create("/acordos-reparto/" + acordo.id()))
            .body(AcordoApi.AcordoDetalle.de(acordo));
    }

    @GetMapping("/acordos-reparto/{id}")
    @Operation(summary = "Consulta un acordo de reparto")
    AcordoApi.AcordoDetalle ver(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        AcordoReparto acordo = repositorio.porId(id);
        autorizacion.exixirVerComunidade(acordo.comunidadeId());
        return AcordoApi.AcordoDetalle.de(acordo);
    }

    @PatchMapping(path = "/acordos-reparto/{id}", consumes = "application/json-patch+json")
    @Operation(summary = "Cambia o estado dun acordo de reparto")
    @Transactional
    AcordoApi.AcordoDetalle modificar(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @RequestBody List<JsonPatchOp> operacions) {
        AcordoReparto actual = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(actual.comunidadeId());
        AcordoReparto modificado = actual;
        for (JsonPatchOp operacion : operacions) {
            if (!"replace".equals(operacion.op())) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("só se admite replace"));
            }
            switch (operacion.path()) {
                case "/dataRecepcion" -> {
                    if (actual.estado() != AcordoReparto.Estado.BORRADOR) {
                        throw new ErroApi(new ErroDominio.TransicionInvalida(
                            actual.estado().name(), "cambio de recepción"));
                    }
                    modificado = conRecepcion(actual, instante(operacion));
                }
                case "/estado" -> modificado = transicions.aplicar(modificado, operacion.texto());
                default -> throw new ErroApi(new ErroDominio.PeticionInvalida(
                    "path descoñecido: " + operacion.path()));
            }
        }
        repositorio.actualizar(modificado);
        return AcordoApi.AcordoDetalle.de(modificado);
    }

    @DeleteMapping("/acordos-reparto/{id}")
    @Operation(summary = "Borra un acordo en borrador sen versións")
    @Transactional
    ResponseEntity<Void> borrar(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        if (!autorizacion.esXestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        AcordoReparto acordo = repositorio.porId(id);
        if (acordo.estado() != AcordoReparto.Estado.BORRADOR || repositorio.tenVersions(id)) {
            throw new ErroApi(new ErroDominio.AcordoConVersions());
        }
        repositorio.borrar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/acordos-reparto/{id}/adhesions")
    @Operation(summary = "Asina o acordo por un punto")
    @Transactional
    ResponseEntity<AcordoApi.AdhesionVista> asinar(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Valid @RequestBody AcordoApi.AdhesionCrear corpo) {
        AcordoReparto acordo = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(acordo.comunidadeId());
        if (acordo.estado() != AcordoReparto.Estado.BORRADOR) {
            throw new ErroApi(new ErroDominio.TransicionInvalida(acordo.estado().name(),
                "adhesión"));
        }
        PuntoSubministro punto = puntos.porId(corpo.puntoId());
        if (!punto.comunidadeId().equals(acordo.comunidadeId())) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("puntoId",
                "non pertence á comunidade"));
        }
        boolean repetida = acordo.adhesions().stream()
            .anyMatch(a -> a.puntoId().equals(corpo.puntoId()) && a.viva());
        if (repetida) { throw new ErroApi(new ErroDominio.AdhesionDuplicada()); }
        AcordoReparto.Adhesion adhesion = new AcordoReparto.Adhesion(corpo.puntoId(),
            Instant.now(), corpo.evidencia(), null, null);
        AcordoReparto modificado = acordo.conAdhesion(adhesion);
        repositorio.actualizar(modificado);
        return ResponseEntity.created(URI.create( "/acordos-reparto/" + id + "/adhesions/" + corpo.puntoId()))
            .body(AcordoApi.AdhesionVista.de(adhesion));
    }

    @PostMapping("/acordos-reparto/{id}/adhesions/{puntoId}/retirada")
    @Operation(summary = "Retira unha adhesión dun acordo en borrador")
    @Transactional
    AcordoApi.AcordoDetalle retirar(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Identificador do punto de subministro", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID puntoId,
        @Valid @RequestBody AcordoApi.AdhesionRetirada corpo) {
        AcordoReparto acordo = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(acordo.comunidadeId());
        if (acordo.estado() != AcordoReparto.Estado.BORRADOR) {
            throw new ErroApi(new ErroDominio.TransicionInvalida(acordo.estado().name(),
                "retirada"));
        }
        AcordoReparto.Adhesion adhesion = acordo.adhesions().stream()
            .filter(a -> a.puntoId().equals(puntoId)).findFirst()
            .orElseThrow(() -> new ErroApi(new ErroDominio.NonAtopado("A adhesión")));
        if (!adhesion.viva()) { throw new ErroApi(new ErroDominio.AdhesionRetirada()); }
        AcordoReparto modificado = acordo.conAdhesion(
            adhesion.retirada(Instant.now(), corpo.motivo()));
        repositorio.actualizar(modificado);
        return AcordoApi.AcordoDetalle.de(modificado);
    }

    private AcordoReparto conRecepcion(AcordoReparto actual, Instant recepcion) {
        return new AcordoReparto(actual.id(), actual.comunidadeId(), actual.estado(),
            actual.adhesions(), recepcion, actual.dataActivacion(), actual.revogadoEn());
    }

    private Instant instante(JsonPatchOp operacion) {
        try {
            return Instant.parse(operacion.texto());
        } catch (RuntimeException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos(operacion.path(),
                "non é un instante ISO"));
        }
    }
}
