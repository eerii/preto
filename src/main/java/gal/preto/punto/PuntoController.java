package gal.preto.punto;

import gal.preto.acceso.*;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.proximidade.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Puntos de subministro",
    description = "Puntos dados de alta na comunidade, co seu código e os datos de Catastro.")
public class PuntoController {

    private static final Set<String> ORDEN = Set.of("estado", "comunidadeId", "id");

    private final PuntoRepository repositorio;
    private final ProximidadeService proximidade;
    private final PlanoService planos;
    private final CodigoRepository codigos;
    private final ActividadeRepository actividades;
    private final Autorizacion autorizacion;

    public PuntoController(PuntoRepository repositorio, ProximidadeService proximidade,
        PlanoService planos, CodigoRepository codigos, ActividadeRepository actividades,
        Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.proximidade = proximidade;
        this.planos = planos;
        this.codigos = codigos;
        this.actividades = actividades;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/puntos-subministro")
    @Operation(summary = "Lista os puntos de subministro visibles")
    HalPage<PuntoApi.PuntoResumo> listar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Filtra por CUPS", example = "ES0021000000000001AB")
        @RequestParam(required = false) String cups,
        @Parameter(description = "Busca libre por CUPS ou referencia catastral")
        @RequestParam(required = false) String q,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirXestionComunidade(
            comunidadeId == null ? autorizacion.actual().comunidadeId() : comunidadeId);
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "id");
        List<PuntoApi.PuntoResumo> items = repositorio.listar(comunidadeId, estado, cups, q, pax)
            .stream().map(PuntoApi.PuntoResumo::de).toList();
        return HalPage.de("puntos-subministro", items,
            repositorio.contar(comunidadeId, estado, cups, q), pax, peticion.getRequestURI());
    }

    @PostMapping("/puntos-subministro")
    @Operation(summary = "Crea un punto de subministro")
    @Transactional
    ResponseEntity<PuntoApi.PuntoDetalle> crear(@Valid @RequestBody PuntoApi.PuntoDatos corpo) {
        autorizacion.exixirXestionComunidade(corpo.comunidadeId());
        if (repositorio.existeCups(corpo.cups())) {
            throw new ErroApi(new ErroDominio.CupsDuplicado(corpo.cups()));
        }
        Coordenadas coordenadas;
        String referencia = corpo.referenciaCatastral();
        if (corpo.utmX() != null || corpo.utmY() != null) {
            if (corpo.utmX() == null || corpo.utmY() == null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("utm",
                    "utmX e utmY van xuntos"));
            }
            var edificio = planos.resolverEdificio(corpo.utmX(), corpo.utmY());
            if (repositorio.existeRc(corpo.comunidadeId(), edificio.rc())) {
                throw new ErroApi(new ErroDominio.RcDuplicado(edificio.rc()));
            }
            coordenadas = proximidade.coordenadasDesdeUtm(edificio.centroide().x(),
                edificio.centroide().y());
            referencia = edificio.rc();
        } else {
            if (corpo.coordenadas() == null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("coordenadas", "faltan"));
            }
            coordenadas = corpo.coordenadas().aDominio();
        }
        PuntoSubministro punto = PuntoSubministro.novo(corpo.comunidadeId(), corpo.cups(),
            coordenadas, referencia, corpo.centroTransformacion(), corpo.comercializadora());
        repositorio.gardar(punto);
        String codigo = codigos.crearPunto(punto.id()).codigo();
        actividades.rexistrar(punto.comunidadeId(), "alta", "alta do punto " + punto.cups());
        return ResponseEntity.created(URI.create("/puntos-subministro/" + punto.cups()))
            .body(PuntoApi.PuntoDetalle.de(punto, codigo));
    }

    @GetMapping("/puntos-subministro/{cups}")
    @Operation(summary = "Consulta un punto de subministro")
    PuntoApi.PuntoDetalle ver(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups) {
        PuntoSubministro punto = repositorio.porCups(cups);
        autorizacion.exixirVerPunto(punto.id());
        return PuntoApi.PuntoDetalle.de(punto);
    }

    @PutMapping("/puntos-subministro/{cups}")
    @Operation(summary = "Substitúe os datos dun punto de subministro")
    @Transactional
    PuntoApi.PuntoDetalle substituir(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups,
        @Valid @RequestBody PuntoApi.PuntoSubstituir corpo) {
        PuntoSubministro actual = repositorio.porCups(cups);
        autorizacion.exixirXestionComunidade(actual.comunidadeId());
        PuntoSubministro substituto = new PuntoSubministro(actual.id(), actual.comunidadeId(),
            cups, corpo.coordenadas().aDominio(), corpo.referenciaCatastral(),
            corpo.centroTransformacion(), corpo.comercializadora(),
            proximidade.estadoTraloCambio(actual, corpo.coordenadas().aDominio(),
                corpo.referenciaCatastral(), corpo.centroTransformacion()),
            actual.motivoEstado());
        repositorio.actualizar(substituto);
        return PuntoApi.PuntoDetalle.de(substituto);
    }

    @PatchMapping(path = "/puntos-subministro/{cups}", consumes = "application/json-patch+json")
    @Operation(summary = "Modifica un punto de subministro")
    @Transactional
    PuntoApi.PuntoDetalle modificar(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups,
        @RequestBody List<JsonPatchOp> operacions) {
        PuntoSubministro actual = repositorio.porCups(cups);
        autorizacion.exixirXestionComunidade(actual.comunidadeId());
        Coordenadas coordenadas = actual.coordenadas();
        String referencia = actual.referenciaCatastral();
        String centro = actual.centroTransformacion();
        String comercializadora = actual.comercializadora();
        PuntoSubministro.Estado estado = actual.estado();
        for (JsonPatchOp operacion : operacions) {
            if (!"replace".equals(operacion.op())) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("só se admite replace"));
            }
            switch (operacion.path()) {
                case "/coordenadas" -> coordenadas = coordenadas(operacion);
                case "/referenciaCatastral" -> referencia = operacion.textoOpcional();
                case "/centroTransformacion" -> centro = operacion.textoOpcional();
                case "/comercializadora" -> comercializadora = operacion.textoOpcional();
                case "/estado" -> estado = estado(operacion.texto(), actual);
                default -> throw new ErroApi(new ErroDominio.PeticionInvalida(
                    "path descoñecido: " + operacion.path()));
            }
        }
        PuntoSubministro modificado = new PuntoSubministro(actual.id(), actual.comunidadeId(),
            cups, coordenadas, referencia, centro, comercializadora,
            proximidade.estadoTraloCambio(actual, coordenadas, referencia, centro, estado),
            actual.motivoEstado());
        repositorio.actualizar(modificado);
        return PuntoApi.PuntoDetalle.de(modificado);
    }

    @DeleteMapping("/puntos-subministro/{cups}")
    @Operation(summary = "Borra un punto sen historia")
    @Transactional
    ResponseEntity<Void> borrar(
        @Parameter(description = "CUPS de 22 caracteres", example = "ES0021000000000001AB") @PathVariable String cups) {
        if (!autorizacion.esXestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        PuntoSubministro punto = repositorio.porCups(cups);
        if (repositorio.tenHistoria(punto.id())) { throw new ErroApi(new ErroDominio.PuntoConHistoria()); }
        repositorio.borrar(punto.id());
        return ResponseEntity.noContent().build();
    }

    private PuntoSubministro.Estado estado(String valor, PuntoSubministro actual) {
        try {
            return PuntoSubministro.Estado.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("estado", "non é un estado válido"));
        }
    }

    private Coordenadas coordenadas(JsonPatchOp operacion) {
        if (operacion.value() == null || !operacion.value().isObject()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("coordenadas", "non é un obxecto"));
        }
        return Coordenadas.deGraos(operacion.value().get("latitude").asDouble(),
            operacion.value().get("lonxitude").asDouble());
    }

}
