package gal.preto.importacion;

import gal.preto.acordo.*;
import gal.preto.coeficientes.*;
import gal.preto.comun.*;
import gal.preto.punto.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class ImportadorCoeficientes {

    private final AcordoRepository acordos;
    private final PuntoRepository puntos;
    private final CoeficientesRepository versions;
    private final CoeficientesService coeficientes;

    public ImportadorCoeficientes(AcordoRepository acordos, PuntoRepository puntos,
        CoeficientesRepository versions, CoeficientesService coeficientes) {
        this.acordos = acordos;
        this.puntos = puntos;
        this.versions = versions;
        this.coeficientes = coeficientes;
    }

    public Resultado importar(UUID acordoId, YearMonth periodo, byte[] contido, UUID importacionId) {
        AcordoReparto acordo = acordos.porId(acordoId);
        List<Importacion.ErroLiña> erros = new ArrayList<>();
        Map<UUID, Integer> constantes = new LinkedHashMap<>();
        Map<UUID, Map<Integer, Integer>> porHora = new LinkedHashMap<>();
        int filas = 0;
        for (String liña : texto(contido).split("\\R")) {
            String limpa = liña.trim();
            if (limpa.isEmpty() || limpa.toLowerCase().startsWith("cups;")) { continue; }
            filas++;
            String[] campos = limpa.split(";", -1);
            if (campos.length != 2 && campos.length != 3) {
                erros.add(new Importacion.ErroLiña(filas, "formato",
                    "agardaban 2 ou 3 campos separados por ;"));
                continue;
            }
            if (campos[0].length() != 22) {
                erros.add(new Importacion.ErroLiña(filas, "cups", "debe ter 22 caracteres"));
                continue;
            }
            PuntoSubministro punto;
            try {
                punto = puntos.porCups(campos[0]);
            } catch (ErroApi e) {
                erros.add(new Importacion.ErroLiña(filas, "cups", "non existe"));
                continue;
            }
            Integer beta = beta(campos[campos.length - 1]);
            if (beta == null) {
                erros.add(new Importacion.ErroLiña(filas, "coeficiente",
                    "non é un decimal con coma entre 0 e 1"));
                continue;
            }
            if (campos.length == 2) {
                if (porHora.containsKey(punto.id())) {
                    erros.add(new Importacion.ErroLiña(filas, "formato",
                        "non se mesturan ficheiros horarios e constantes"));
                }
                constantes.put(punto.id(), beta);
            } else {
                if (constantes.containsKey(punto.id())) {
                    erros.add(new Importacion.ErroLiña(filas, "formato",
                        "non se mesturan ficheiros horarios e constantes"));
                }
                int hora = enteiro(campos[1]);
                if (hora < 1 || hora > horas(periodo.getYear())) {
                    erros.add(new Importacion.ErroLiña(filas, "hora",
                        "fóra de 1 a " + horas(periodo.getYear())));
                    continue;
                }
                Map<Integer, Integer> horasPunto = porHora.computeIfAbsent(punto.id(),
                    chave -> new HashMap<>());
                if (horasPunto.put(hora, beta) != null) {
                    erros.add(new Importacion.ErroLiña(filas, "hora", "repetida"));
                }
            }
            if (erros.size() >= 50) { break; }
        }
        if (!erros.isEmpty()) { return new Resultado(null, erros); }
        VersionCoeficientes version = version(acordo, periodo, importacionId, constantes,
            porHora);
        Set<UUID> vivos = new java.util.HashSet<>(
            puntos.activosNaComunidade(acordo.comunidadeId()));
        try {
            coeficientes.validar(version, vivos);
        } catch (ErroApi e) {
            return new Resultado(null, List.of(new Importacion.ErroLiña(0, "coeficientes", e.getMessage())));
        }
        if (versions.existeSolapamento(acordo.comunidadeId(), version.vixenciaDende(), version.vixenciaAta())) {
            return new Resultado(null, List.of(new Importacion.ErroLiña(0, "vixencia", "outra versión xa cobre ese período")));
        }
        return new Resultado(version, List.of());
    }

    private VersionCoeficientes version(AcordoReparto acordo, YearMonth periodo,
        UUID importacionId, Map<UUID, Integer> constantes,
        Map<UUID, Map<Integer, Integer>> porHora) {
        boolean horario = !porHora.isEmpty();
        if (horario) {
            List<VersionCoeficientes.Mes> meses = new ArrayList<>();
            for (Map.Entry<UUID, Map<Integer, Integer>> entrada : porHora.entrySet()) {
                int[][] betas = meses(periodo.getYear());
                for (Map.Entry<Integer, Integer> hora : entrada.getValue().entrySet()) {
                    int restante = hora.getKey() - 1;
                    for (int mes = 1; mes <= 12; mes++) {
                        int horasMes = betas[mes].length;
                        if (restante < horasMes) {
                            betas[mes][restante] = hora.getValue();
                            break;
                        }
                        restante -= horasMes;
                    }
                }
                for (int mes = 1; mes <= 12; mes++) {
                    meses.add(new VersionCoeficientes.Mes(entrada.getKey(), mes, betas[mes]));
                }
            }
            return new VersionCoeficientes(Identificadores.novo(), acordo.id(),
                acordo.comunidadeId(), versions.proximoNumero(acordo.id()),
                VersionCoeficientes.Tipo.HORARIO, periodo.getYear(), inicio(periodo), null,
                importacionId, List.of(), meses);
        }
        List<VersionCoeficientes.Constante> lista = constantes.entrySet().stream()
            .map(e -> new VersionCoeficientes.Constante(e.getKey(), new Beta(e.getValue())))
            .toList();
        return new VersionCoeficientes(Identificadores.novo(), acordo.id(),
            acordo.comunidadeId(), versions.proximoNumero(acordo.id()),
            VersionCoeficientes.Tipo.CONSTANTE, periodo.getYear(), inicio(periodo), null,
            importacionId, lista, List.of());
    }

    private int[][] meses(int ano) {
        int[][] betas = new int[13][];
        for (int mes = 1; mes <= 12; mes++) {
            betas[mes] = new int[YearMonth.of(ano, mes).lengthOfMonth() * 24];
        }
        return betas;
    }

    private java.time.Instant inicio(YearMonth periodo) {
        return periodo.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private String texto(byte[] contido) {
        return new String(contido, StandardCharsets.UTF_8).replace("\uFEFF", "");
    }

    private Integer beta(String valor) {
        if (valor == null || valor.isBlank() || valor.contains(".")) { return null; }
        try {
            BigDecimal beta = new BigDecimal(valor.trim().replace(',', '.'));
            int millonésimas = beta.movePointRight(6).intValueExact();
            return millonésimas >= 0 && millonésimas <= 1_000_000 ? millonésimas : null;
        } catch (NumberFormatException | ArithmeticException e) { return null; }
    }

    private int enteiro(String valor) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) { return -1; }
    }

    private int horas(int ano) { return java.time.Year.isLeap(ano) ? 8_784 : 8_760; }

    public record Resultado(VersionCoeficientes version, List<Importacion.ErroLiña> erros) {
    }
}
