package gal.preto.coeficientes;

import gal.preto.comun.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class CoeficientesService {

    private static final int UNIDADE = 1_000_000;

    public Instant activacion(Instant recepcion) {
        YearMonth mes = YearMonth.from(recepcion.atZone(ZoneOffset.UTC));
        int dia = recepcion.atZone(ZoneOffset.UTC).getDayOfMonth();
        YearMonth destino = dia <= 10 ? mes.plusMonths(1) : mes.plusMonths(2);
        return destino.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public void validar(VersionCoeficientes version, Set<UUID> puntosEsperados) {
        Set<UUID> puntos = new HashSet<>();
        if (version.tipo() == VersionCoeficientes.Tipo.CONSTANTE) {
            for (VersionCoeficientes.Constante constante : version.constantes()) {
                puntos.add(constante.puntoId());
            }
        } else {
            for (VersionCoeficientes.Mes mes : version.meses()) { puntos.add(mes.puntoId()); }
        }
        if (!puntos.equals(puntosEsperados)) { throw new ErroApi(new ErroDominio.FicheiroIncompleto()); }
        if (version.tipo() == VersionCoeficientes.Tipo.CONSTANTE) {
            int suma = version.constantes().stream()
                .mapToInt(c -> c.beta().millonésimas()).sum();
            if (suma != UNIDADE) {
                throw new ErroApi(new ErroDominio.CoeficientesNonSuman(List.of(
                    Map.of("hora", 0, "suma", suma))));
            }
            return;
        }
        validarMeses(version, puntos);
    }

    public String exportar(VersionCoeficientes version, String cau, Map<UUID, String> cups) {
        StringBuilder saída = new StringBuilder();
        if (version.tipo() == VersionCoeficientes.Tipo.CONSTANTE) {
            version.constantes().stream()
                .sorted((a, b) -> cups.get(a.puntoId()).compareTo(cups.get(b.puntoId())))
                .forEach(constante -> saída.append(cups.get(constante.puntoId())).append(';')
                    .append(decimal(constante.beta().millonésimas())).append('\n'));
        } else {
            int hora = 1;
            for (int mes = 1; mes <= 12; mes++) {
                for (UUID punto : cups.keySet().stream() .sorted((a, b) -> cups.get(a).compareTo(cups.get(b))).toList()) {
                    int[] betas = version.betasDoMes(punto, mes);
                    for (int beta : betas) {
                        saída.append(cups.get(punto)).append(';').append(hora++).append(';')
                            .append(decimal(beta)).append('\n');
                    }
                }
            }
        }
        return saída.toString();
    }

    public void validarMes(VersionCoeficientes version, int mes, int[] betas) {
        int esperadas = YearMonth.of(version.ano(), mes).lengthOfMonth() * 24;
        if (betas.length != esperadas) {
            throw new ErroApi(new ErroDominio.SerieHorariaIncompleta(version.ano(), esperadas));
        }
    }

    public static String decimal(int beta) { return "%d,%06d".formatted(beta / UNIDADE, beta % UNIDADE); }

    public int horasDoAno(int ano) { return Year.isLeap(ano) ? 8_784 : 8_760; }

    private void validarMeses(VersionCoeficientes version, Set<UUID> puntos) {
        Map<Integer, Map<UUID, int[]>> porMes = new HashMap<>();
        for (VersionCoeficientes.Mes mes : version.meses()) {
            validarMes(version, mes.mes(), mes.betas());
            Map<UUID, int[]> doMes = porMes.computeIfAbsent(mes.mes(), m -> new HashMap<>());
            if (doMes.putIfAbsent(mes.puntoId(), mes.betas()) != null) {
                throw new ErroApi(new ErroDominio.DatosInvalidos("coeficientes",
                    "mes duplicado para o punto"));
            }
        }
        for (int mes = 1; mes <= 12; mes++) {
            Map<UUID, int[]> doMes = porMes.get(mes);
            if (doMes == null || !doMes.keySet().equals(puntos)) {
                throw new ErroApi(new ErroDominio.SerieHorariaIncompleta(version.ano(),
                    horasDoAno(version.ano())));
            }
        }
        List<Map<String, Object>> erros = new ArrayList<>();
        for (int mes = 1; mes <= 12 && erros.size() < 20; mes++) {
            Map<UUID, int[]> doMes = porMes.get(mes);
            int horas = YearMonth.of(version.ano(), mes).lengthOfMonth() * 24;
            int[] sumas = new int[horas];
            for (int[] betas : doMes.values()) {
                for (int hora = 0; hora < horas; hora++) { sumas[hora] += betas[hora]; }
            }
            for (int hora = 0; hora < horas && erros.size() < 20; hora++) {
                if (sumas[hora] != UNIDADE) {
                    erros.add(Map.of("mes", mes, "hora", hora + 1, "suma", sumas[hora]));
                }
            }
        }
        if (!erros.isEmpty()) { throw new ErroApi(new ErroDominio.CoeficientesNonSuman(erros)); }
    }
}
