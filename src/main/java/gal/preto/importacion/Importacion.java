package gal.preto.importacion;

import gal.preto.comun.*;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.*;

public record Importacion(UUID id, Fonte fonte, String orixe, String parametros, String hash,
    Instant descargadoEn, String licenza, String versionDato, Estado estado, int filas,
    List<ErroLiña> erros) {

    public enum Fonte { PVGIS, CATASTRO, CSV_LECTURAS, CSV_COEFICIENTES, CSV_APLICADO }

    public enum Estado { RECIBIDA, PROCESANDO, COMPLETADA, FALLIDA }

    @Schema(description = "Erro dunha liña do ficheiro importado")
    public record ErroLiña(
        @Schema(description = "Número de liña do ficheiro", example = "12") int numeroLinea,
        @Schema(description = "Campo con erro", example = "cups") String campo,
        @Schema(description = "Motivo do erro", example = "CUPS de 22 caracteres") String motivo) {
    }

    public Importacion {
        if (hash == null || hash.isBlank()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("hash", "falta"));
        }
        erros = List.copyOf(erros);
        if (estado == Estado.FALLIDA && erros.isEmpty()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("erros", "FALLIDA esixe detalle"));
        }
    }

    public static Importacion recibida(Fonte fonte, String orixe, String parametros, String hash,
        Instant agora, String licenza, String versionDato) {
        return new Importacion(Identificadores.novo(), fonte, orixe, parametros, hash, agora,
            licenza, versionDato, Estado.RECIBIDA, 0, List.of());
    }

    public Importacion completada(int filas) {
        return new Importacion(id, fonte, orixe, parametros, hash, descargadoEn, licenza,
            versionDato, Estado.COMPLETADA, filas, List.of());
    }

    public Importacion fallida(List<ErroLiña> erros) {
        return new Importacion(id, fonte, orixe, parametros, hash, descargadoEn, licenza,
            versionDato, Estado.FALLIDA, filas, erros);
    }
}
