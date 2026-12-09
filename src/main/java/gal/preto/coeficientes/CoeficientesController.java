package gal.preto.coeficientes;

import gal.preto.acceso.Autorizacion;
import gal.preto.acordo.*;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.comunidade.*;
import gal.preto.punto.PuntoRepository;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Versións de coeficientes",
    description = "Coeficientes beta por punto, en constante ou por horas, e a súa exportación.")
public class CoeficientesController {

    private final CoeficientesRepository versions;
    private final CoeficientesService coeficientes;
    private final AcordoRepository acordos;
    private final ComunidadeRepository comunidades;
    private final PuntoRepository puntos;
    private final Autorizacion autorizacion;

    public CoeficientesController(CoeficientesRepository versions,
        CoeficientesService coeficientes, AcordoRepository acordos,
        ComunidadeRepository comunidades, PuntoRepository puntos,
        Autorizacion autorizacion) {
        this.versions = versions;
        this.coeficientes = coeficientes;
        this.acordos = acordos;
        this.comunidades = comunidades;
        this.puntos = puntos;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/acordos-reparto/{id}/versions-coeficientes")
    @Operation(summary = "Lista as versións de coeficientes dun acordo")
    HalPage<VersionApi.VersionResumo> listar(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        AcordoReparto acordo = acordos.porId(id);
        autorizacion.exixirVerComunidade(acordo.comunidadeId());
        Paxinacion pax = Paxinacion.de(page, size, sort, Set.of("numero", "id"), "numero");
        List<VersionApi.VersionResumo> items = versions.listarPorAcordo(id, pax).stream()
            .map(VersionApi::resumo).toList();
        return HalPage.de("versions-coeficientes", items, versions.contarPorAcordo(id), pax, peticion.getRequestURI());
    }

    @PostMapping("/acordos-reparto/{id}/versions-coeficientes")
    @Operation(summary = "Crea unha versión de coeficientes completa")
    @Transactional
    ResponseEntity<VersionApi.VersionDetalle> crear(
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Valid @RequestBody VersionApi.VersionCrear corpo) {
        AcordoReparto acordo = acordos.porId(id);
        autorizacion.exixirXestionComunidade(acordo.comunidadeId());
        if (acordo.estado() == AcordoReparto.Estado.REVOGADO) {
            throw new ErroApi(new ErroDominio.TransicionInvalida("REVOGADO", "nova versión"));
        }
        if (acordo.estado() == AcordoReparto.Estado.VIXENTE && corpo.vixenciaDende().isBefore(acordo.dataActivacion())) {
            throw new ErroApi(new ErroDominio.ActivacionRetroactiva());
        }
        VersionCoeficientes version = VersionApi.dominio(id, acordo.comunidadeId(),
            versions.proximoNumero(id), corpo);
        Set<UUID> puntosVivos = new java.util.HashSet<>(
            puntos.activosNaComunidade(acordo.comunidadeId()));
        coeficientes.validar(version, puntosVivos);
        if (versions.existeSolapamento(acordo.comunidadeId(), version.vixenciaDende(), version.vixenciaAta())) {
            throw new ErroApi(new ErroDominio.VixenciaSolapada());
        }
        versions.gardar(version);
        return ResponseEntity.created(URI.create("/versions-coeficientes/" + version.id()))
            .body(VersionApi.detalle(version));
    }

    @GetMapping("/versions-coeficientes/{id}")
    @Operation(summary = "Consulta unha versión de coeficientes")
    VersionApi.VersionDetalle ver(
        @Parameter(description = "Identificador da versión", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        VersionCoeficientes version = versions.porId(id);
        autorizacion.exixirVerComunidade(version.comunidadeId());
        return VersionApi.detalle(version);
    }

    @GetMapping("/versions-coeficientes/{id}/coeficientes")
    @Operation(summary = "Le os coeficientes por mes e punto")
    VersionApi.CoeficientesVista coeficientes(
        @Parameter(description = "Identificador da versión", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Mes, de 1 a 12", example = "3")
        @RequestParam(required = false) Integer mes,
        @Parameter(description = "Identificador do punto", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID puntoId) {
        VersionCoeficientes version = versions.porId(id);
        autorizacion.exixirVerComunidade(version.comunidadeId());
        return VersionApi.coeficientes(version, mes, puntoId);
    }

    @GetMapping("/versions-coeficientes/{id}/exportacion")
    @Operation(summary = "Exporta o ficheiro de coeficientes do Anexo I")
    ResponseEntity<String> exportar(
        @Parameter(description = "Identificador da versión", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        VersionCoeficientes version = versions.porId(id);
        autorizacion.exixirXestionComunidade(version.comunidadeId());
        Comunidade comunidade = comunidades.porId(version.comunidadeId());
        Set<UUID> ids = new HashSet<>();
        version.constantes().forEach(c -> ids.add(c.puntoId()));
        version.meses().forEach(m -> ids.add(m.puntoId()));
        String ficheiro = coeficientes.exportar(version, comunidade.cau(), puntos.cups(ids));
        return ResponseEntity.ok()
            .contentType(MediaType.TEXT_PLAIN)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\""
                + comunidade.cau() + "_" + version.ano() + ".txt\"")
            .body(ficheiro);
    }
}
