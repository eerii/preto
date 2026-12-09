package gal.preto.importacion;

import gal.preto.coeficientes.CoeficientesRepository;
import gal.preto.comun.ErroApi;
import gal.preto.lecturas.*;
import java.time.YearMonth;
import java.util.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class ProcesadorImportacion {

    private final ImportacionRepository repositorio;
    private final ImportadorCoeficientes coeficientes;
    private final ImportadorLecturas lecturas;
    private final SerieLecturaRepository series;
    private final CoeficientesRepository versions;

    public ProcesadorImportacion(ImportacionRepository repositorio,
        ImportadorCoeficientes coeficientes, ImportadorLecturas lecturas,
        SerieLecturaRepository series, CoeficientesRepository versions) {
        this.repositorio = repositorio;
        this.coeficientes = coeficientes;
        this.lecturas = lecturas;
        this.series = series;
        this.versions = versions;
    }

    @Async
    public void procesarAsync(UUID id, Importacion.Fonte fonte, byte[] contido, UUID acordoId,
        UUID instalacionId, UUID comunidadeId, YearMonth periodo, int filas) {
        procesar(id, fonte, contido, acordoId, instalacionId, comunidadeId, periodo, filas);
    }

    public void procesar(UUID id, Importacion.Fonte fonte, byte[] contido, UUID acordoId,
        UUID instalacionId, UUID comunidadeId, YearMonth periodo, int filas) {
        Importacion importacion = repositorio.porId(id);
        if (importacion.estado() != Importacion.Estado.RECIBIDA) { return; }
        Importacion procesada = importacion;
        try {
            if (fonte == Importacion.Fonte.CSV_COEFICIENTES) {
                if (acordoId == null) {
                    procesada = importacion.fallida(List.of(new Importacion.ErroLiña(0,
                        "acordoId", "é obrigatorio para coeficientes")));
                } else {
                    ImportadorCoeficientes.Resultado resultado = coeficientes.importar(acordoId,
                        periodo, contido, id);
                    if (!resultado.erros().isEmpty()) {
                        procesada = importacion.fallida(resultado.erros());
                    } else {
                        versions.gardar(resultado.version());
                        procesada = importacion.completada(filas);
                    }
                }
            } else {
                List<SerieLectura> lidas = new ArrayList<>();
                List<Importacion.ErroLiña> erros = lecturas.importar(periodo, contido, id,
                    instalacionId, comunidadeId, lidas);
                if (!erros.isEmpty()) {
                    procesada = importacion.fallida(erros);
                } else {
                    lidas.forEach(series::gardar);
                    procesada = importacion.completada(filas);
                }
            }
        } catch (ErroApi e) {
            procesada = importacion.fallida(List.of(new Importacion.ErroLiña(0, "importacion",
                e.getMessage())));
        }
        repositorio.actualizar(procesada);
    }
}
