package gal.preto.liquidacion;

import gal.preto.acceso.ActividadeRepository;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.instalacion.*;
import gal.preto.lecturas.*;
import gal.preto.notificacion.*;
import gal.preto.proximidade.*;
import gal.preto.punto.PuntoRepository;
import gal.preto.reparto.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LiquidacionService {

    private final LiquidacionRepository liquidacions;
    private final RepartoRepository repartos;
    private final SerieLecturaRepository series;
    private final InstalacionRepository instalacions;
    private final ValidacionRepository validacions;
    private final PuntoRepository puntos;
    private final NotificacionRepository notificacions;
    private final Clock reloxo;
    private final Liquidacion.Prezos prezos;
    private final ActividadeRepository actividades;

    public LiquidacionService(LiquidacionRepository liquidacions, RepartoRepository repartos,
        SerieLecturaRepository series, InstalacionRepository instalacions,
        ValidacionRepository validacions, PuntoRepository puntos,
        NotificacionRepository notificacions, Clock reloxo, ActividadeRepository actividades,
        @Value("${preto.tarifa.enerxia-centimos-kwh:18}") int enerxia,
        @Value("${preto.tarifa.excedente-centimos-kwh:8}") int excedente) {
        this.liquidacions = liquidacions;
        this.repartos = repartos;
        this.series = series;
        this.instalacions = instalacions;
        this.validacions = validacions;
        this.puntos = puntos;
        this.notificacions = notificacions;
        this.reloxo = reloxo;
        this.actividades = actividades;
        this.prezos = new Liquidacion.Prezos(enerxia, excedente);
    }

    public Liquidacion crear(UUID repartoId) {
        Reparto reparto = repartos.porId(repartoId);
        if (reparto.estado() != Reparto.Estado.CALCULADO) {
            throw new ErroApi(new ErroDominio.RepartoNonCalculado());
        }
        Liquidacion existente = liquidacions.porReparto(repartoId);
        if (existente != null) { return existente; }
        List<Liquidacion.LiniaLiquidacion> linias = new ArrayList<>();
        for (Reparto.ResultadoSocie socie : reparto.resultado()) {
            int[] consumo = consumo(socie.puntoId(), reparto.periodo());
            long totalConsumo = java.util.Arrays.stream(consumo).asLongStream().sum();
            long autoconsumo = socie.totalAutoconsumo();
            long excedente = socie.totalExcedente();
            long importe = (totalConsumo - autoconsumo) * prezos.enerxiaCentimosKwh() / 1_000
                - excedente * prezos.excedenteCentimosKwh() / 1_000;
            linias.add(new Liquidacion.LiniaLiquidacion(socie.puntoId(),
                new WattHours(totalConsumo), new WattHours(autoconsumo),
                new WattHours(excedente), new EuroCents(importe)));
        }
        Liquidacion liquidacion = Liquidacion.borrador(reparto.comunidadeId(),
            reparto.periodo(), reparto.id(), prezos, linias);
        liquidacions.gardar(liquidacion);
        return liquidacion;
    }

    @Scheduled(cron = "0 0 2 1 * *")
    public void pecharMesAnterior() {
        YearMonth anterior = YearMonth.now(reloxo).minusMonths(1);
        Paxinacion pax = new Paxinacion(0, 100, "id", false);
        for (Liquidacion liquidacion : liquidacions.listar(null, anterior, "BORRADOR", "ORDINARIA", pax, null)) {
            try {
                pechar(liquidacion.id());
            } catch (ErroApi e) { continue; }
        }
    }

    public Liquidacion pechar(UUID id) {
        Liquidacion liquidacion = liquidacions.porId(id);
        if (liquidacion.estado() == Liquidacion.Estado.PECHADA) {
            throw new ErroApi(new ErroDominio.LiquidacionPechada());
        }
        if (liquidacion.tipo() == Liquidacion.Tipo.ORDINARIA) {
            comprobarValidacions(liquidacion);
            comprobarInvariante(liquidacion);
        }
        Liquidacion pechada = liquidacion.pechada(reloxo.instant());
        liquidacions.actualizar(pechada);
        notificacions.gardar(new Notificacion(java.util.UUID.randomUUID(),
            pechada.comunidadeId(), "liquidacion-pechada",
            "Pechouse a liquidación de " + pechada.periodo(), pechada.pechadaEn(), false));
        actividades.rexistrar(pechada.comunidadeId(), "peche",
            "peche da liquidación de " + pechada.periodo());
        return pechada;
    }

    public Liquidacion rectificar(UUID id, String motivo, List<AsentoEntrada> asentos) {
        Liquidacion orixinal = liquidacions.porId(id);
        if (orixinal.tipo() != Liquidacion.Tipo.ORDINARIA || orixinal.estado() != Liquidacion.Estado.PECHADA) {
            throw new ErroApi(new ErroDominio.LiquidacionNonPechada());
        }
        if (asentos == null || asentos.isEmpty()) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("asentos", "faltan"));
        }
        List<Liquidacion.Asento> rexistrados = asentos.stream().map(asento -> {
            long centimos = asento.deltaWh() * orixinal.prezosAplicados()
                .enerxiaCentimosKwh() / 1_000;
            return new Liquidacion.Asento(orixinal.id(), asento.puntoId(),
                new WattHours(asento.deltaWh()), new EuroCents(centimos), motivo);
        }).toList();
        Liquidacion rectificativa = Liquidacion.rectificativa(orixinal, rexistrados);
        liquidacions.gardar(rectificativa);
        return rectificativa;
    }

    public String exportar(UUID id, Map<UUID, String> cups) {
        Liquidacion liquidacion = liquidacions.porId(id);
        StringBuilder saída = new StringBuilder(
            "CUPS;ConsumoWh;AutoconsumoWh;ExcedenteWh;ImporteCentimos\n");
        liquidacion.linias().stream()
            .sorted((a, b) -> cups.get(a.puntoId()).compareTo(cups.get(b.puntoId())))
            .forEach(linia -> saída.append(cups.get(linia.puntoId())).append(';')
                .append(linia.consumo().valor()).append(';')
                .append(linia.autoconsumo().valor()).append(';')
                .append(linia.excedente().valor()).append(';')
                .append(linia.importe().valor()).append('\n'));
        return saída.toString();
    }

    private void comprobarValidacions(Liquidacion liquidacion) {
        Set<String> versions = new HashSet<>();
        List<Map<String, Object>> erros = new ArrayList<>();
        for (Liquidacion.LiniaLiquidacion linia : liquidacion.linias()) {
            try {
                ValidacionProximidade validacion = validacions.ultimaVixente(linia.puntoId());
                if (validacion.veredicto() != ValidacionProximidade.Veredicto.CUMPRE) {
                    erros.add(Map.of("puntoId", linia.puntoId(), "motivo", "non cumpre"));
                } else { versions.add(validacion.versionNorma().name()); }
            } catch (ErroApi e) {
                erros.add(Map.of("puntoId", linia.puntoId(), "motivo", "sen validación vixente"));
            }
        }
        if (!erros.isEmpty() || versions.size() > 1) {
            throw new ErroApi(new ErroDominio.ValidacionRequirida());
        }
    }

    private void comprobarInvariante(Liquidacion liquidacion) {
        Reparto reparto = repartos.porId(liquidacion.repartoId());
        Instalacion instalacion = instalacions
            .primeiraDaComunidade(liquidacion.comunidadeId());
        int[] xeracion = xeracion(instalacion.id(), liquidacion.periodo());
        for (int hora = 0; hora < xeracion.length; hora++) {
            long suma = 0;
            for (Reparto.ResultadoSocie socie : reparto.resultado()) {
                suma += socie.autoconsumoWh()[hora] + socie.excedenteWh()[hora];
            }
            if (suma != xeracion[hora]) {
                throw new ErroApi(new ErroDominio.InvarianteEnerxia(
                    "Hora " + (hora + 1) + ": " + suma + " Wh fronte a " + xeracion[hora]));
            }
        }
    }

    private int[] consumo(UUID puntoId, YearMonth periodo) {
        return serie(SerieLectura.SuxeitoTipo.PUNTO, puntoId, periodo, SerieLectura.Tipo.CONSUMO);
    }

    private int[] xeracion(UUID instalacionId, YearMonth periodo) {
        return serie(SerieLectura.SuxeitoTipo.INSTALACION, instalacionId, periodo, SerieLectura.Tipo.XERACION);
    }

    private int[] serie(SerieLectura.SuxeitoTipo tipo, UUID suxeito, YearMonth periodo, SerieLectura.Tipo lectura) {
        return series.porMes(tipo, suxeito, periodo.getYear(), periodo.getMonthValue(), lectura)
            .valores();
    }

    public record AsentoEntrada(UUID puntoId, long deltaWh) {
    }
}
