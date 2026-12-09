package gal.preto.lecturas;

import gal.preto.acceso.Autorizacion;
import gal.preto.comun.*;
import gal.preto.punto.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.YearMonth;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Series de lectura", description = "Series horarias de consumo e xeración por punto ou instalación.")
public class SerieLecturaController {

    private final PuntoRepository puntos;
    private final SerieLecturaRepository series;
    private final Autorizacion autorizacion;

    public SerieLecturaController(PuntoRepository puntos, SerieLecturaRepository series, Autorizacion autorizacion) {
        this.puntos = puntos;
        this.series = series;
        this.autorizacion = autorizacion;
    }

    @GetMapping("/puntos-subministro/{cups}/series-lectura")
    @Operation(summary = "Le a serie mensual de consumo")
    SerieApi.SerieValores serie(
        @Parameter(description = "CUPS de 22 caracteres") @PathVariable String cups,
        @Parameter(description = "Ano da serie", example = "2026") @RequestParam int ano,
        @Parameter(description = "Mes da serie, de 1 a 12", example = "3") @RequestParam int mes,
        @Parameter(description = "Tipo de serie", example = "CONSUMO")
        @RequestParam(defaultValue = "CONSUMO") String tipo) {
        PuntoSubministro punto = puntos.porCups(cups);
        autorizacion.exixirVerPunto(punto.id());
        SerieLectura serie = series.porMes(SerieLectura.SuxeitoTipo.PUNTO, punto.id(), ano, mes,
            tipo(tipo));
        return new SerieApi.SerieValores(serie.tipo().name(), serie.valores());
    }

    @PutMapping("/puntos-subministro/{cups}/series-lectura/{anoMes}")
    @Operation(summary = "Substitúe un mes da serie de consumo")
    @Transactional
    ResponseEntity<Void> gardarSerie(
        @Parameter(description = "CUPS de 22 caracteres") @PathVariable String cups,
        @Parameter(description = "Ano e mes da serie", example = "2026-03")
        @PathVariable String anoMes,
        @Valid @RequestBody SerieApi.SerieGardar corpo) {
        PuntoSubministro punto = puntos.porCups(cups);
        autorizacion.exixirXestionComunidade(punto.comunidadeId());
        YearMonth mes = mes(anoMes);
        SerieLectura.Tipo tipo = tipo(corpo.tipo());
        if (series.usadaEnPechada(SerieLectura.SuxeitoTipo.PUNTO, punto.id(), mes.getYear(), mes.getMonthValue())) {
            throw new ErroApi(new ErroDominio.SeriePechada());
        }
        series.gardar(SerieLectura.manual(SerieLectura.SuxeitoTipo.PUNTO, punto.id(),
            mes.getYear(), mes.getMonthValue(), tipo, corpo.valores()));
        return ResponseEntity.noContent().build();
    }

    private SerieLectura.Tipo tipo(String valor) {
        try {
            return SerieLectura.Tipo.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo",
                "non é CONSUMO nin XERACION"));
        }
    }

    private YearMonth mes(String valor) {
        try {
            return YearMonth.parse(valor);
        } catch (RuntimeException e) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("ano-mes", "non é AAAA-MM"));
        }
    }
}
