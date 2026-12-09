package gal.preto.importacion;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Importacións", description = "Carga de ficheiros de lectura e descargas de PVGIS.")
public class ImportacionController {

    private static final Set<String> ORDEN = Set.of("descargadoEn", "estado", "id");

    private final ImportacionService servizo;
    private final ImportacionRepository repositorio;
    private final Autorizacion autorizacion;

    public ImportacionController(ImportacionService servizo, ImportacionRepository repositorio,
        Autorizacion autorizacion) {
        this.servizo = servizo;
        this.repositorio = repositorio;
        this.autorizacion = autorizacion;
    }

    @PostMapping(value = "/importacions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Importa un CSV de lecturas ou de coeficientes")
    ResponseEntity<ImportacionApi.ImportacionDetalle> importar(
        @Parameter(description = "Fonte do ficheiro", example = "CSV_LECTURAS")
        @RequestParam String fonte,
        @Parameter(description = "Identificador do acordo", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID acordoId,
        @Parameter(description = "Identificador da instalación", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID instalacionId,
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @RequestParam(required = false) UUID comunidadeId,
        @Parameter(description = "Período dos datos", example = "2026-03")
        @RequestParam(required = false) String periodo,
        @Parameter(description = "Ficheiro CSV de lecturas") @RequestParam MultipartFile ficheiro)
        throws IOException {
        autorizacion.exixirXestion();
        Importacion.Fonte orixe;
        try {
            orixe = Importacion.Fonte.valueOf(fonte);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("fonte",
                "non é unha fonte de ficheiro"));
        }
        Importacion importacion = servizo.ficheiro(orixe, ficheiro.getOriginalFilename(),
            ficheiro.getBytes(), "ficheiro local", "1", acordoId, instalacionId, comunidadeId,
            periodo == null ? null : gal.preto.comun.Periodo.de(periodo));
        return ResponseEntity.accepted()
            .location(URI.create("/importacions/" + importacion.id()))
            .header(HttpHeaders.RETRY_AFTER, "1")
            .body(ImportacionApi.ImportacionDetalle.de(importacion));
    }

    @PostMapping("/importacions/pvgis")
    @Operation(summary = "Rexistra unha importación PVGIS")
    ResponseEntity<ImportacionApi.ImportacionDetalle> pvgis(@Valid
        @RequestBody ImportacionApi.Pvgis corpo) {
        autorizacion.exixirXestion();
        String parametros = "{\"latitude\":\"" + corpo.latitude() + "\",\"lonxitude\":\""
            + corpo.lonxitude() + "\",\"potenciaKwp\":" + corpo.potenciaKwp()
            + ",\"ano\":" + corpo.ano() + "}";
        Importacion importacion = servizo.pvgis(parametros, "PVGIS");
        return ResponseEntity.accepted()
            .location(URI.create("/importacions/" + importacion.id()))
            .header(HttpHeaders.RETRY_AFTER, "1")
            .body(ImportacionApi.ImportacionDetalle.de(importacion));
    }

    @GetMapping("/importacions")
    @Operation(summary = "Lista as importacións")
    HalPage<ImportacionApi.ImportacionResumo> listar(
        @Parameter(description = "Filtra por fonte", example = "CSV_LECTURAS")
        @RequestParam(required = false) String fonte,
        @Parameter(description = "Filtra por estado") @RequestParam(required = false) String estado,
        @Parameter(description = "Páxina, comeza en 0") @RequestParam(required = false) String page,
        @Parameter(description = "Tamaño da páxina, 20 por defecto")
        @RequestParam(required = false) String size,
        @Parameter(description = "Campo de ordenación; prefixo - para descendente")
        @RequestParam(required = false) String sort,
        HttpServletRequest peticion) {
        autorizacion.exixirXestion();
        Paxinacion pax = Paxinacion.de(page, size, sort, ORDEN, "descargadoEn");
        List<ImportacionApi.ImportacionResumo> items = repositorio.listar(fonte, estado, pax).stream()
            .map(ImportacionApi.ImportacionResumo::de).toList();
        return HalPage.de("importacions", items, repositorio.contar(fonte, estado), pax, peticion.getRequestURI());
    }

    @GetMapping("/importacions/{id}")
    @Operation(summary = "Consulta unha importación")
    ImportacionApi.ImportacionDetalle ver(
        @Parameter(description = "Identificador da importación", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id) {
        autorizacion.exixirXestion();
        return ImportacionApi.ImportacionDetalle.de(repositorio.porId(id));
    }
}
