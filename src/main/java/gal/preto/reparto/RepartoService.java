package gal.preto.reparto;

import gal.preto.acordo.*;
import gal.preto.coeficientes.*;
import gal.preto.comun.*;
import gal.preto.instalacion.*;
import gal.preto.lecturas.*;
import gal.preto.punto.PuntoRepository;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class RepartoService {

    private final RepartoRepository repartos;
    private final CoeficientesRepository versions;
    private final AcordoRepository acordos;
    private final PuntoRepository puntos;
    private final InstalacionRepository instalacions;
    private final SerieLecturaRepository series;
    private final Clock reloxo;
    private final CalculadoraCoeficientes calculadora;
    private final RepartoEventos eventos;

    public RepartoService(RepartoRepository repartos, CoeficientesRepository versions,
        AcordoRepository acordos, PuntoRepository puntos,
        InstalacionRepository instalacions, SerieLecturaRepository series, Clock reloxo,
        CalculadoraCoeficientes calculadora, RepartoEventos eventos) {
        this.repartos = repartos;
        this.versions = versions;
        this.acordos = acordos;
        this.puntos = puntos;
        this.instalacions = instalacions;
        this.series = series;
        this.reloxo = reloxo;
        this.calculadora = calculadora;
        this.eventos = eventos;
    }

    public Reparto solicitar(UUID comunidadeId, YearMonth periodo, UUID versionId) {
        AcordoReparto acordo = acordos.vixente(comunidadeId);
        Instant inicio = periodo.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        if (acordo.dataActivacion() != null && inicio.isBefore(acordo.dataActivacion())) {
            throw new ErroApi(new ErroDominio.ActivacionRetroactiva());
        }
        VersionCoeficientes version = versionId == null
            ? versions.vixenteEn(comunidadeId, inicio) : versions.porId(versionId);
        if (!version.comunidadeId().equals(comunidadeId)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("versionCoeficientesId",
                "non pertence á comunidade"));
        }
        java.time.Instant finExclusivo = periodo.plusMonths(1).atDay(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant();
        if (version.vixenciaDende().isAfter(inicio)
            || (version.vixenciaAta() != null && version.vixenciaAta().isBefore(finExclusivo))) {
            throw new ErroApi(new ErroDominio.VersionNonCobre(periodo.toString()));
        }
        List<UUID> vivas = puntos.activosNaComunidade(comunidadeId);
        if (vivas.isEmpty()) { throw new ErroApi(new ErroDominio.SenParticipacions()); }
        Instalacion instalacion = instalacions.primeiraDaComunidade(comunidadeId);
        int[] xeracion = serie(SerieLectura.SuxeitoTipo.INSTALACION, instalacion.id(), periodo,
            SerieLectura.Tipo.XERACION);
        List<Entrada> entradas = vivas.stream().distinct()
            .sorted().map(punto -> new Entrada(punto,
                version.betasDoMes(punto, periodo.getMonthValue()),
                serie(SerieLectura.SuxeitoTipo.PUNTO, punto, periodo,
                    SerieLectura.Tipo.CONSUMO)))
            .toList();
        String hashEntrada = hashEntrada(comunidadeId, periodo, version.id(), entradas, xeracion);
        Reparto existente = repartos.porChave(comunidadeId, periodo, version.id(), hashEntrada);
        if (existente != null) { return existente; }
        Reparto reparto = Reparto.enCola(comunidadeId, periodo, version.id(), hashEntrada,
            reloxo.instant());
        repartos.gardar(reparto);
        try {
            List<Reparto.ResultadoSocie> resultado = calculadora.calcular(xeracion, entradas);
            Reparto calculado = reparto.calculado(resultado, hashResultado(resultado),
                calculadora.orixe());
            repartos.actualizar(calculado);
            eventos.publicar(calculado);
            return calculado;
        } catch (CalculadoraNonDisponible e) {
            List<Reparto.ResultadoSocie> fallback = CalculoReparto.calcular(xeracion, entradas);
            Reparto pendente = reparto.enColaConFallback(fallback, hashResultado(fallback));
            repartos.actualizar(pendente);
            eventos.publicar(pendente);
            return pendente;
        }
    }

    private int[] serie(SerieLectura.SuxeitoTipo tipo, UUID suxeito, YearMonth periodo, SerieLectura.Tipo lectura) {
        try {
            SerieLectura serie = series.porMes(tipo, suxeito, periodo.getYear(),
                periodo.getMonthValue(), lectura);
            return serie.valores();
        } catch (ErroApi e) {
            throw new ErroApi(new ErroDominio.SerieHorariaIncompleta(periodo.getYear(),
                periodo.lengthOfMonth() * 24));
        }
    }

    private String hashEntrada(UUID comunidadeId, YearMonth periodo, UUID versionId,
        List<Entrada> entradas, int[] xeracion) {
        StringBuilder texto = new StringBuilder(comunidadeId.toString())
            .append('|').append(Periodo.texto(periodo)).append('|').append(versionId);
        entradas.stream().sorted(Comparator.comparing(Entrada::puntoId)).forEach(entrada -> texto
            .append('|').append(entrada.puntoId()).append(':')
            .append(Arrays.toString(entrada.betas())).append(':')
            .append(Arrays.toString(entrada.consumo())));
        texto.append('|').append(Arrays.toString(xeracion));
        return Hashes.sha256(texto.toString());
    }

    private String hashResultado(List<Reparto.ResultadoSocie> resultado) {
        StringBuilder texto = new StringBuilder();
        resultado.forEach(socie -> texto.append(socie.puntoId()).append(':')
            .append(Arrays.toString(socie.autoconsumoWh())).append(':')
            .append(Arrays.toString(socie.excedenteWh())));
        return Hashes.sha256(texto.toString());
    }

    public record Entrada(UUID puntoId, int[] betas, int[] consumo) {
        public Entrada {
            betas = betas.clone();
            consumo = consumo.clone();
        }
        @Override
        public int[] betas() { return betas.clone(); }
        @Override
        public int[] consumo() { return consumo.clone(); }
    }
}
