package gal.preto.seed;

import gal.preto.acceso.CodigoRepository;
import gal.preto.acordo.*;
import gal.preto.coeficientes.*;
import gal.preto.comun.*;
import gal.preto.comunidade.*;
import gal.preto.importacion.*;
import gal.preto.instalacion.*;
import gal.preto.lecturas.*;
import gal.preto.proximidade.*;
import gal.preto.punto.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"dev", "test"})
@org.springframework.core.annotation.Order(1)
public class Seed implements ApplicationRunner {

    private static final int PUNTOS = 25;
    private static final double[][] UTM_PUNTOS = {
        {507727.6, 4743417.9}, {507527.6, 4743617.9}, {507327.6, 4743417.9},
        {507527.6, 4743217.9}, {507687.6, 4743577.9}, {507367.6, 4743257.9},
        {507687.6, 4743257.9}, {507367.6, 4743577.9}, {507627.6, 4743317.9},
        {507427.6, 4743517.9}, {507653.8, 4743062.7}, {507120.7, 4743397.5},
        {508432.4, 4740931.5}, {508472.4, 4740931.5}, {505456.7, 4741206.1},
        {505496.7, 4741206.1}, {511550.5, 4743623.4}, {511590.5, 4743623.4},
        {507000.7, 4743669.4}, {507040.7, 4743669.4}, {503847.2, 4739783.7},
        {503887.2, 4739783.7}, {510373.6, 4738358.0}, {510413.6, 4738358.0},
        {502961.1, 4746979.0}};
    private static final double LATITUDE = 42.843_300_164;
    private static final double LONXITUDE = -8.907_880_025;

    private final ComunidadeRepository comunidades;
    private final ConsentimentoRepository consentimentos;
    private final InstalacionRepository instalacions;
    private final PuntoRepository puntos;
    private final SerieLecturaRepository series;
    private final ImportacionRepository importacions;
    private final AcordoRepository acordos;
    private final CoeficientesRepository versions;
    private final CoeficientesService coeficientes;
    private final ProximidadeService proximidade;
    private final ValidacionRepository validacions;
    private final CodigoRepository codigos;
    private final Clock reloxo;
    private final CatastroEdificios catastro;
    private final boolean usarCatastro;

    public Seed(ComunidadeRepository comunidades, ConsentimentoRepository consentimentos,
        InstalacionRepository instalacions, PuntoRepository puntos,
        SerieLecturaRepository series, ImportacionRepository importacions,
        AcordoRepository acordos, CoeficientesRepository versions,
        CoeficientesService coeficientes, ProximidadeService proximidade,
        ValidacionRepository validacions, CodigoRepository codigos, Clock reloxo,
        CatastroEdificios catastro,
        @Value("${preto.seed.catastro:false}") boolean usarCatastro) {
        this.comunidades = comunidades;
        this.consentimentos = consentimentos;
        this.instalacions = instalacions;
        this.puntos = puntos;
        this.series = series;
        this.importacions = importacions;
        this.acordos = acordos;
        this.versions = versions;
        this.coeficientes = coeficientes;
        this.proximidade = proximidade;
        this.validacions = validacions;
        this.codigos = codigos;
        this.reloxo = reloxo;
        this.catastro = catastro;
        this.usarCatastro = usarCatastro;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!comunidades.baleira()) { return; }
        Comunidade comunidade = Comunidade.nova("Aldea de Meixide", "CAU001", "B12345678",
            reloxo.instant());
        comunidades.gardar(comunidade);
        codigos.gardar(comunidade.id(), "XESTION", "xestion-demo");
        codigos.gardar(comunidade.id(), "CONSULTA", "consulta-demo");
        codigos.gardar(comunidade.id(), "RECUPERACION", "recuperacion-demo");
        System.out.println("Codigos do seed: xestion-demo, consulta-demo, recuperacion-demo");
        System.out.println("Codigos dos puntos: punto01 ... punto25");
        Instalacion instalacion = Instalacion.nova(comunidade.id(), "Cuberta da biblioteca",
            new Tecnoloxia.Fotovoltaica(),
            List.of(Instalacion.Inversor.novo(2_000_000, "Huawei SUN2000-100KTL"),
                Instalacion.Inversor.novo(2_000_000, "Huawei SUN2000-100KTL")),
            "ES0021000012345678AB12", Coordenadas.deGraos(LATITUDE, LONXITUDE),
            "15053001800001", "CT-MEIXIDE", LocalDate.of(2024, 3, 15));
        instalacions.gardar(instalacion);
        if (usarCatastro) { instalacion = conEdificio(instalacion); }
        Importacion pvgis = importacionPvgis();
        Instant inicio = LocalDate.of(reloxo.instant().atZone(ZoneOffset.UTC).getYear(), 1, 1)
            .atStartOfDay(ZoneOffset.UTC).toInstant();
        List<PuntoSubministro> puntosCreados = new ArrayList<>();
        int activos = 0;
        int senEdificio = 0;
        HashSet<String> rcs = new HashSet<>();
        for (int i = 0; i < PUNTOS; i++) {
            Coordenadas coordenadas = usarCatastro
                ? proximidade.coordenadasDesdeUtm(UTM_PUNTOS[i][0], UTM_PUNTOS[i][1])
                : Coordenadas.deGraos(LATITUDE + (i / 5) * 0.000_40,
                    LONXITUDE + (i % 5) * 0.000_45);
            String referencia = "15053001800001";
            String motivo = null;
            if (usarCatastro) {
                CatastroEdificios.Edificio edificio = catastro.edificioMaisProximo(
                    (int) UTM_PUNTOS[i][0], (int) UTM_PUNTOS[i][1]);
                if (edificio == null) {
                    referencia = null;
                    motivo = "sen edificio a 240 m";
                    senEdificio++;
                } else if (!rcs.add(edificio.rc())) {
                    referencia = null;
                    motivo = "RC xa usado";
                } else {
                    referencia = edificio.rc();
                    coordenadas = proximidade.coordenadasDesdeUtm(edificio.centroide().x(),
                        edificio.centroide().y());
                }
            }
            PuntoSubministro punto = PuntoSubministro.novo(comunidade.id(),
                "ES0021%014dAB".formatted(i + 1), coordenadas, referencia, "CT-MEIXIDE",
                "Comercializadora Veciña");
            puntos.gardar(punto);
            if (motivo != null) {
                punto = punto.conEstado(PuntoSubministro.Estado.PENDENTE, motivo);
            } else {
                try {
                    ValidacionProximidade validacion = proximidade.avaliar(instalacion, punto,
                        ValidacionProximidade.VersionNorma.V2,
                        List.of(new ValidacionProximidade.Evidencia("CENTRO_TRANSFORMACION",
                            "CT-MEIXIDE", inicio)));
                    validacions.gardar(validacion);
                    punto = punto.conEstado(PuntoSubministro.Estado.ACTIVO, null);
                    activos++;
                } catch (ErroApi e) {
                    punto = punto.conEstado(PuntoSubministro.Estado.PENDENTE,
                        "proximidade non cumprida");
                }
            }
            puntos.actualizar(punto);
            codigos.gardarPunto(punto.id(), "punto%02d".formatted(i + 1));
            consentimentos.gardar(punto.id(), comunidade.id(), true);
            puntosCreados.add(punto);
        }
        System.out.println(activos + " de " + PUNTOS + " activos, " + senEdificio
            + " sen edificio a 240 m");
        series(instalacion, puntosCreados, pvgis);
        acordo(comunidade, puntosCreados);
    }

    private Instalacion conEdificio(Instalacion instalacion) {
        double[] utm = proximidade.utm(instalacion.coordenadas());
        CatastroEdificios.Edificio edificio = catastro.edificioMaisProximo((int) utm[0],
            (int) utm[1]);
        if (edificio == null) { throw new IllegalStateException("Catastro non atopou a biblioteca"); }
        Instalacion conAnel = instalacion.conReferenciaCatastral(edificio.rc());
        instalacions.gardar(conAnel);
        return conAnel;
    }

    private Importacion importacionPvgis() {
        String parametros = "{\"latitude\":\"42.8433\",\"lonxitude\":\"-8.9079\",\"ano\":2025}";
        String hash = Hashes.sha256(parametros);
        Importacion existente = importacions.porHash(hash);
        if (existente != null) { return existente; }
        Importacion importacion = Importacion.recibida(Importacion.Fonte.PVGIS, "PVGIS",
            parametros, hash, reloxo.instant(), "PVGIS", "v5_3").completada(8_760);
        importacions.gardar(importacion);
        return importacion;
    }

    private void series(Instalacion instalacion, List<PuntoSubministro> puntosCreados, Importacion pvgis) {
        Random aleatorio = new Random(42);
        int ano = reloxo.instant().atZone(ZoneOffset.UTC).getYear();
        for (int mes = 1; mes <= 12; mes++) {
            int horas = YearMonth.of(ano, mes).lengthOfMonth() * 24;
            int[] xeracion = new int[horas];
            for (int hora = 0; hora < horas; hora++) { xeracion[hora] = xeracion(hora, mes); }
            series.gardar(new SerieLectura(Identificadores.novo(),
                SerieLectura.SuxeitoTipo.INSTALACION, instalacion.id(), ano, mes,
                SerieLectura.Tipo.XERACION, xeracion,
                new SerieLectura.Orixe.Importada(pvgis.id())));
            for (PuntoSubministro punto : puntosCreados) {
                int[] consumo = new int[horas];
                for (int hora = 0; hora < horas; hora++) { consumo[hora] = consumo(hora, aleatorio); }
                series.gardar(SerieLectura.manual(SerieLectura.SuxeitoTipo.PUNTO, punto.id(),
                    ano, mes, SerieLectura.Tipo.CONSUMO, consumo));
            }
        }
    }

    private int xeracion(int hora, int mes) {
        int doDia = hora % 24;
        if (doDia < 7 || doDia > 19) { return 0; }
        double solar = Math.sin(Math.PI * (doDia - 6.5) / 12.5);
        double estacion = 0.65 + 0.35 * Math.cos(2 * Math.PI * (mes - 6) / 12.0);
        return (int) Math.max(0, 3_400_000 * solar * estacion);
    }

    private int consumo(int hora, Random aleatorio) {
        int doDia = hora % 24;
        int base = 180 + aleatorio.nextInt(140);
        if (doDia >= 7 && doDia <= 9) { base += 450; }
        if (doDia >= 18 && doDia <= 23) { base += 600; }
        return base;
    }

    private void acordo(Comunidade comunidade, List<PuntoSubministro> puntosComunidade) {
        Instant recepcion = reloxo.instant().minusSeconds(90L * 24 * 3600);
        AcordoReparto acordo = AcordoReparto.novo(comunidade.id(), recepcion);
        for (PuntoSubministro punto : puntosComunidade) {
            acordo = acordo.conAdhesion(new AcordoReparto.Adhesion(punto.id(), recepcion,
                "seed", null, null));
        }
        acordo = acordo.conEstado(AcordoReparto.Estado.COMPLETO, recepcion, null, null);
        acordos.gardar(acordo);
        Instant activacion = coeficientes.activacion(recepcion);
        int base = 1_000_000 / Math.max(1, puntosComunidade.size());
        int resto = 1_000_000 - base * puntosComunidade.size();
        List<VersionCoeficientes.Constante> constantes = new ArrayList<>();
        for (int i = 0; i < puntosComunidade.size(); i++) {
            constantes.add(new VersionCoeficientes.Constante(puntosComunidade.get(i).id(),
                new Beta(base + (i < resto ? 1 : 0))));
        }
        int ano = reloxo.instant().atZone(ZoneOffset.UTC).getYear();
        VersionCoeficientes version = new VersionCoeficientes(Identificadores.novo(),
            acordo.id(), comunidade.id(), 1, VersionCoeficientes.Tipo.CONSTANTE, ano, activacion,
            null, null, constantes, List.of());
        versions.gardar(version);
        acordos.actualizar(acordo.conEstado(AcordoReparto.Estado.VIXENTE, recepcion, activacion,
            null));
    }

}
