package gal.preto.importacion;

import gal.preto.comun.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ImportacionService {

    private final ImportacionRepository repositorio;
    private final ProcesadorImportacion procesador;
    private final Clock reloxo;
    private final boolean asincrona;

    public ImportacionService(ImportacionRepository repositorio,
        ProcesadorImportacion procesador, Clock reloxo,
        @Value("${preto.importacion.async:true}") boolean asincrona) {
        this.repositorio = repositorio;
        this.procesador = procesador;
        this.reloxo = reloxo;
        this.asincrona = asincrona;
    }

    public Importacion ficheiro(Importacion.Fonte fonte, String nome, byte[] contido,
        String licenza, String version, UUID acordoId, UUID instalacionId, UUID comunidadeId,
        YearMonth periodo) {
        if (fonte != Importacion.Fonte.CSV_LECTURAS && fonte != Importacion.Fonte.CSV_COEFICIENTES) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("fonte",
                "só CSV_LECTURAS ou CSV_COEFICIENTES"));
        }
        if (periodo == null) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("periodo", "é obrigatorio"));
        }
        String hash = Hashes.sha256(contido);
        if (repositorio.porHash(hash) != null) { throw new ErroApi(new ErroDominio.ImportacionDuplicada()); }
        Importacion importacion = Importacion.recibida(fonte, nome, "{}", hash,
            reloxo.instant(), licenza, version);
        repositorio.gardar(importacion);
        int filas = filas(contido);
        if (asincrona) {
            procesador.procesarAsync(importacion.id(), fonte, contido, acordoId, instalacionId,
                comunidadeId, periodo, filas);
        } else {
            procesador.procesar(importacion.id(), fonte, contido, acordoId, instalacionId,
                comunidadeId, periodo, filas);
        }
        return repositorio.porId(importacion.id());
    }

    public Importacion pvgis(String parametros, String orixe) {
        String hash = Hashes.sha256(parametros);
        if (repositorio.porHash(hash) != null) { throw new ErroApi(new ErroDominio.ImportacionDuplicada()); }
        Importacion importacion = Importacion.recibida(Importacion.Fonte.PVGIS, orixe, parametros,
            hash, reloxo.instant(), "PVGIS", "v5_3");
        repositorio.gardar(importacion);
        Importacion completada = importacion.completada(0);
        repositorio.actualizar(completada);
        return completada;
    }

    public Importacion porId(UUID id) { return repositorio.porId(id); }

    private int filas(byte[] contido) {
        String texto = new String(contido, StandardCharsets.UTF_8).replace("\uFEFF", "");
        return (int) texto.lines().filter(l -> !l.isBlank() && !l.toLowerCase().startsWith("cups;"))
            .count();
    }

}
