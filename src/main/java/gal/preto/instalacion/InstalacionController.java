package gal.preto.instalacion;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.lecturas.*;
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
@Tag(name = "Instalacións", description = "Instalación de xeración, inversores e series de xeración.")
public class InstalacionController {

    private static final Set<String> ORDEN =
        Set.of("nome", "estado", "potenciaInstaladaW", "id");
    private final InstalacionRepository repositorio;
    private final SerieLecturaRepository series;
    private final Autorizacion autorizacion;

    public InstalacionController(InstalacionRepository repositorio,
        SerieLecturaRepository series, Autorizacion autorizacion) {
        this.repositorio = repositorio;
        this.series = series;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/instalacions")
    @Operation(summary = "Lista as instalacións visibles")
    HalPage<InstalacionApi.InstalacionResumo> listar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Filtra por tecnoloxía", example = "FOTOVOLTAICA")
        @RequestParam(required = false) String tecnoloxia,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        return listar(comunidadeId, tecnoloxia, estado, page, size, sort, peticion, null);
    }

    @GetMapping("/comunidades/{comunidadeId}/instalacions")
    @Operation(summary = "Lista as instalacións dunha comunidade")
    HalPage<InstalacionApi.InstalacionResumo> daComunidade(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID comunidadeId,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirVerComunidade(comunidadeId);
        return listar(comunidadeId, null, null, page, size, sort, peticion, comunidadeId);
    }

    @PostMapping("/instalacions")
    @Operation(summary = "Crea unha instalación")
    @Transactional
    ResponseEntity<InstalacionApi.InstalacionDetalle> crear(@Valid @RequestBody InstalacionApi.InstalacionDatos corpo) {
        autorizacion.exixirXestionComunidade(corpo.comunidadeId());
        if (repositorio.existeCups(corpo.cupsXeracion(), null)) {
            throw new ErroApi(new ErroDominio.CupsDuplicado(corpo.cupsXeracion()));
        }
        Instalacion instalacion = InstalacionApi.dominio(corpo);
        repositorio.gardar(instalacion);
        return ResponseEntity.created(URI.create("/instalacions/" + instalacion.id()))
            .body(InstalacionApi.InstalacionDetalle.de(instalacion));
    }

    @GetMapping("/instalacions/{id}")
    @Operation(summary = "Consulta unha instalación")
    InstalacionApi.InstalacionDetalle ver(
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        Instalacion instalacion = repositorio.porId(id);
        autorizacion.exixirVerComunidade(instalacion.comunidadeId());
        return InstalacionApi.InstalacionDetalle.de(instalacion);
    }

    @PutMapping("/instalacions/{id}")
    @Operation(summary = "Substitúe unha instalación")
    @Transactional
    InstalacionApi.InstalacionDetalle substituir(
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Valid @RequestBody InstalacionApi.InstalacionDatos corpo) {
        Instalacion actual = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(actual.comunidadeId());
        if (!actual.comunidadeId().equals(corpo.comunidadeId())) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("comunidadeId",
                "non se move unha instalación de comunidade"));
        }
        if (repositorio.existeCups(corpo.cupsXeracion(), id)) {
            throw new ErroApi(new ErroDominio.CupsDuplicado(corpo.cupsXeracion()));
        }
        Instalacion substituta = montar(id, actual.estado(), corpo);
        repositorio.gardar(substituta);
        return InstalacionApi.InstalacionDetalle.de(substituta);
    }

    @PatchMapping(path = "/instalacions/{id}", consumes = "application/json-patch+json")
    @Operation(summary = "Modifica unha instalación")
    @Transactional
    InstalacionApi.InstalacionDetalle modificar(
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @RequestBody List<JsonPatchOp> operacions) {
        Instalacion actual = repositorio.porId(id);
        autorizacion.exixirXestionComunidade(actual.comunidadeId());
        String nome = actual.nome();
        String referencia = actual.referenciaCatastral();
        String centro = actual.centroTransformacion();
        Tecnoloxia tecnoloxia = actual.tecnoloxia();
        for (JsonPatchOp operacion : operacions) {
            if (!"replace".equals(operacion.op())) {
                throw new ErroApi(new ErroDominio.PeticionInvalida("só se admite replace"));
            }
            switch (operacion.path()) {
                case "/nome" -> nome = operacion.texto();
                case "/referenciaCatastral" -> referencia = operacion.textoOpcional();
                case "/centroTransformacion" -> centro = operacion.textoOpcional();
                case "/tecnoloxia" -> tecnoloxia = Tecnoloxia.deCodigo(operacion.texto());
                default -> throw new ErroApi(new ErroDominio.PeticionInvalida(
                    "path descoñecido: " + operacion.path()));
            }
        }
        Instalacion modificada = new Instalacion(id, actual.comunidadeId(), nome, tecnoloxia,
            actual.inversores(), actual.cupsXeracion(), actual.coordenadas(), referencia, centro,
            actual.postaEnServizoEn(), actual.estado());
        repositorio.gardar(modificada);
        return InstalacionApi.InstalacionDetalle.de(modificada);
    }

    @DeleteMapping("/instalacions/{id}")
    @Operation(summary = "Borra unha instalación sen validacións")
    @Transactional
    ResponseEntity<Void> borrar(
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        if (!autorizacion.esXestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        if (repositorio.tenValidacions(id)) {
            throw new ErroApi(new ErroDominio.InstalacionConValidacions());
        }
        repositorio.borrar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/instalacions/{id}/series-lectura")
    @Operation(summary = "Le a serie mensual de xeración")
    SerieApi.SerieValores serie(
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Ano da serie", example = "2026") @RequestParam int ano,
        @Parameter(description = "Mes da serie, de 1 a 12", example = "3") @RequestParam int mes,
        @Parameter(description = "Tipo de serie", example = "XERACION")
        @RequestParam(defaultValue = "XERACION") String tipo) {
        Instalacion instalacion = repositorio.porId(id);
        autorizacion.exixirVerComunidade(instalacion.comunidadeId());
        SerieLectura serie = series.porMes(SerieLectura.SuxeitoTipo.INSTALACION, id, ano, mes,
            tipo(tipo));
        return new SerieApi.SerieValores(serie.tipo().name(), serie.valores());
    }

    private HalPage<InstalacionApi.InstalacionResumo> listar(UUID comunidadeId, String tecnoloxia,
        String estado, String page, String size, String sort, HttpServletRequest peticion,
        UUID xaComprobada) {
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "nome");
        List<UUID> permitidas = autorizacion.comunidadesVisibles();
        List<InstalacionApi.InstalacionResumo> items = repositorio
            .listar(comunidadeId, tecnoloxia, estado, pax, permitidas)
            .stream().map(InstalacionApi.InstalacionResumo::de).toList();
        return HalPage.de("instalacions", items,
            repositorio.contar(comunidadeId, tecnoloxia, estado, permitidas), pax,
            peticion.getRequestURI());
    }

    private Instalacion montar(UUID id, Instalacion.Estado estado, InstalacionApi.InstalacionDatos corpo) {
        Instalacion nova = InstalacionApi.dominio(corpo);
        return new Instalacion(id, nova.comunidadeId(), nova.nome(), nova.tecnoloxia(),
            nova.inversores(), nova.cupsXeracion(), nova.coordenadas(),
            nova.referenciaCatastral(), nova.centroTransformacion(), nova.postaEnServizoEn(),
            estado);
    }

    private SerieLectura.Tipo tipo(String valor) {
        try {
            return SerieLectura.Tipo.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo",
                "non é CONSUMO nin XERACION"));
        }
    }
}
