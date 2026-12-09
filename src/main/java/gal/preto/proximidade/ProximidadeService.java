package gal.preto.proximidade;

import gal.preto.comun.*;
import gal.preto.instalacion.*;
import gal.preto.punto.PuntoSubministro;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class ProximidadeService {

    private static final double A = 6_378_137.0;
    private static final double F = 1 / 298.257223563;
    private static final double K0 = 0.9996;
    private static final double LONXITUDE_FUSO = Math.toRadians(-9);
    private static final double FALSO_ESTE = 500_000.0;
    private static final Duration VIXENCIA = Duration.ofDays(30);

    private final Clock reloxo;
    private final ValidacionRepository validacions;
    private final InstalacionRepository instalacions;

    public ProximidadeService(Clock reloxo, ValidacionRepository validacions, InstalacionRepository instalacions) {
        this.reloxo = reloxo;
        this.validacions = validacions;
        this.instalacions = instalacions;
    }

    public PuntoSubministro.Estado estadoTraloCambio(PuntoSubministro actual,
        Coordenadas coordenadas, String referencia, String centro) {
        return estadoTraloCambio(actual, coordenadas, referencia, centro, actual.estado());
    }

    public PuntoSubministro.Estado estadoTraloCambio(PuntoSubministro actual,
        Coordenadas coordenadas, String referencia, String centro,
        PuntoSubministro.Estado desexado) {
        boolean cambiaEntrada = !coordenadas.equals(actual.coordenadas())
            || !java.util.Objects.equals(referencia, actual.referenciaCatastral())
            || !java.util.Objects.equals(centro, actual.centroTransformacion());
        if (desexado == PuntoSubministro.Estado.ACTIVO && !tenValidacionVixente(actual)) {
            throw new ErroApi(new ErroDominio.ValidacionRequirida());
        }
        if (cambiaEntrada && desexado == PuntoSubministro.Estado.ACTIVO) {
            return PuntoSubministro.Estado.REVISAR;
        }
        return desexado;
    }

    public boolean tenValidacionVixente(PuntoSubministro punto) {
        try {
            Instalacion instalacion = instalacions.primeiraDaComunidade(punto.comunidadeId());
            Set<String> hashes = Set.of(
                hash(instalacion, punto, ValidacionProximidade.VersionNorma.V1),
                hash(instalacion, punto, ValidacionProximidade.VersionNorma.V2));
            return validacions.vivaConHash(punto.id(), hashes);
        } catch (ErroApi e) { return false; }
    }

    public ValidacionProximidade avaliar(Instalacion instalacion, PuntoSubministro punto,
        ValidacionProximidade.VersionNorma version, List<ValidacionProximidade.Evidencia> evidencias) {
        Instant instante = reloxo.instant();
        Meters distancia = distancia(instalacion.coordenadas(), punto.coordenadas());
        List<ValidacionProximidade.ViaComprobada> vias = new ArrayList<>();
        vias.add(redInterior(evidencias));
        vias.add(centroTransformacion(instalacion, punto, evidencias));
        vias.add(distancia(instalacion, distancia, version));
        vias.add(referenciaCatastral(instalacion, punto));
        ValidacionProximidade.CriterioProximidade aplicada = vias.stream()
            .filter(ValidacionProximidade.ViaComprobada::resultado)
            .map(ValidacionProximidade.ViaComprobada::criterio)
            .findFirst().orElse(null);
        ValidacionProximidade.Veredicto veredicto = aplicada == null
            ? ValidacionProximidade.Veredicto.NON_CUMPRE
            : ValidacionProximidade.Veredicto.CUMPRE;
        if (aplicada == null) { throw new ErroApi(new ErroDominio.ProximidadeNonCumprida(motivo(vias))); }
        return ValidacionProximidade.creada(punto.id(), instalacion.id(), version, veredicto, vias,
            aplicada, distancia.valor(), evidencias, hash(instalacion, punto, version), instante,
            instante.plus(VIXENCIA));
    }

    public Meters distancia(Coordenadas orixe, Coordenadas destino) {
        double[] utmOrixe = utm(orixe);
        double[] utmDestino = utm(destino);
        double metros = Math.hypot(utmOrixe[0] - utmDestino[0], utmOrixe[1] - utmDestino[1]);
        return new Meters((int) Math.ceil(metros));
    }

    public double[] utm(Coordenadas coordenadas) {
        double latitude = Math.toRadians(coordenadas.latitude());
        double lonxitude = Math.toRadians(coordenadas.lonxitude());
        double e2 = F * (2 - F);
        double ep2 = e2 / (1 - e2);
        double senLat = Math.sin(latitude);
        double cosLat = Math.cos(latitude);
        double tanLat = Math.tan(latitude);
        double n = A / Math.sqrt(1 - e2 * senLat * senLat);
        double t = tanLat * tanLat;
        double c = ep2 * cosLat * cosLat;
        double a = cosLat * (lonxitude - LONXITUDE_FUSO);
        double m = A * ((1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * Math.pow(e2, 3) / 256) * latitude
            - (3 * e2 / 8 + 3 * e2 * e2 / 32 + 45 * Math.pow(e2, 3) / 1024) * Math.sin(2 * latitude)
            + (15 * e2 * e2 / 256 + 45 * Math.pow(e2, 3) / 1024) * Math.sin(4 * latitude)
            - (35 * Math.pow(e2, 3) / 3072) * Math.sin(6 * latitude));
        double este = K0 * n * (a + (1 - t + c) * Math.pow(a, 3) / 6
            + (5 - 18 * t + t * t + 72 * c - 58 * ep2) * Math.pow(a, 5) / 120) + FALSO_ESTE;
        double norte = K0 * (m + n * tanLat * (a * a / 2
            + (5 - t + 9 * c + 4 * c * c) * Math.pow(a, 4) / 24
            + (61 - 58 * t + t * t + 600 * c - 330 * ep2) * Math.pow(a, 6) / 720));
        return new double[]{este, norte};
    }

    public Coordenadas coordenadasDesdeUtm(double este, double norte) {
        double e2 = F * (2 - F);
        double ep2 = e2 / (1 - e2);
        double x = este - FALSO_ESTE;
        double m = norte / K0;
        double e1 = (1 - Math.sqrt(1 - e2)) / (1 + Math.sqrt(1 - e2));
        double mu = m / (A * (1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * Math.pow(e2, 3) / 256));
        double phi1 = mu + (3 * e1 / 2 - 27 * Math.pow(e1, 3) / 32) * Math.sin(2 * mu)
            + (21 * e1 * e1 / 16 - 55 * Math.pow(e1, 4) / 32) * Math.sin(4 * mu)
            + (151 * Math.pow(e1, 3) / 96) * Math.sin(6 * mu)
            + (1097 * Math.pow(e1, 4) / 512) * Math.sin(8 * mu);
        double seno = Math.sin(phi1);
        double coseno = Math.cos(phi1);
        double tan = Math.tan(phi1);
        double n1 = A / Math.sqrt(1 - e2 * seno * seno);
        double t1 = tan * tan;
        double c1 = ep2 * coseno * coseno;
        double r1 = A * (1 - e2) / Math.pow(1 - e2 * seno * seno, 1.5);
        double d = x / (n1 * K0);
        double latitude = phi1 - (n1 * tan / r1) * (d * d / 2
            - (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * ep2) * Math.pow(d, 4) / 24
            + (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * ep2 - 3 * c1 * c1)
                * Math.pow(d, 6) / 720);
        double lonxitude = LONXITUDE_FUSO + (d
            - (1 + 2 * t1 + c1) * Math.pow(d, 3) / 6
            + (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * ep2 + 24 * t1 * t1)
                * Math.pow(d, 5) / 120) / coseno;
        return Coordenadas.deGraos(Math.toDegrees(latitude), Math.toDegrees(lonxitude));
    }

    private ValidacionProximidade.ViaComprobada redInterior( List<ValidacionProximidade.Evidencia> evidencias) {
        boolean tenEvidencia = evidencias.stream().anyMatch(e -> "RED_INTERIOR".equals(e.tipo()));
        return new ValidacionProximidade.ViaComprobada(
            new ValidacionProximidade.CriterioProximidade.RedInterior(), tenEvidencia,
            tenEvidencia ? "Evidencia de red interior" : "Sen evidencia de red interior");
    }

    private ValidacionProximidade.ViaComprobada centroTransformacion(Instalacion instalacion,
        PuntoSubministro punto, List<ValidacionProximidade.Evidencia> evidencias) {
        String centroInstalacion = instalacion.centroTransformacion();
        String centroPunto = punto.centroTransformacion();
        boolean mesmos = centroInstalacion != null && centroInstalacion.equals(centroPunto);
        boolean tenEvidencia = evidencias.stream()
            .anyMatch(e -> "CENTRO_TRANSFORMACION".equals(e.tipo()));
        return new ValidacionProximidade.ViaComprobada(
            new ValidacionProximidade.CriterioProximidade.MesmoCentroTransformacion(),
            mesmos && tenEvidencia,
            !mesmos ? "Centros de transformación distintos"
                : tenEvidencia ? "Mesmo centro de transformación con evidencia"
                    : "Mesmo centro de transformación sen evidencia");
    }

    private ValidacionProximidade.ViaComprobada distancia(Instalacion instalacion, Meters distancia,
        ValidacionProximidade.VersionNorma version) {
        int limite = version == ValidacionProximidade.VersionNorma.V1 ? 500 : 5_000;
        String detalle;
        boolean cumpre;
        if (version == ValidacionProximidade.VersionNorma.V2
            && !(instalacion.tecnoloxia() instanceof Tecnoloxia.Fotovoltaica)
            && !(instalacion.tecnoloxia() instanceof Tecnoloxia.Eolica)) {
            cumpre = false;
            detalle = "Tecnoloxía " + instalacion.tecnoloxia().codigo() + " non admitida en v2";
        } else if (version == ValidacionProximidade.VersionNorma.V2
            && instalacion.potenciaInstaladaW() > 5_000_000) {
            cumpre = false;
            detalle = "Potencia " + instalacion.potenciaInstaladaW() + " W excede 5 MW";
        } else {
            cumpre = distancia.valor() < limite;
            detalle = distancia.valor() + " m, límite " + limite + " m";
        }
        return new ValidacionProximidade.ViaComprobada(
            new ValidacionProximidade.CriterioProximidade.Distancia(), cumpre, detalle);
    }

    private ValidacionProximidade.ViaComprobada referenciaCatastral(Instalacion instalacion, PuntoSubministro punto) {
        String instalacionRef = instalacion.referenciaCatastral();
        String puntoRef = punto.referenciaCatastral();
        boolean iguais = instalacionRef != null && instalacionRef.equals(puntoRef);
        return new ValidacionProximidade.ViaComprobada(
            new ValidacionProximidade.CriterioProximidade.ReferenciaCatastral(), iguais,
            iguais ? "Mesma referencia catastral" : "Referencias catastrais distintas");
    }

    private String motivo(List<ValidacionProximidade.ViaComprobada> vias) {
        return vias.stream().map(v -> v.criterio().codigo() + ": " + v.detalle())
            .reduce((a, b) -> a + "; " + b).orElse("Sen vías comprobadas");
    }

    public String hash(Instalacion instalacion, PuntoSubministro punto, ValidacionProximidade.VersionNorma version) {
        String entrada = String.join("|",
            String.valueOf(instalacion.coordenadas().latitudeMicrogrados()),
            String.valueOf(instalacion.coordenadas().lonxitudeMicrogrados()),
            String.valueOf(punto.coordenadas().latitudeMicrogrados()),
            String.valueOf(punto.coordenadas().lonxitudeMicrogrados()),
            instalacion.tecnoloxia().codigo(),
            String.valueOf(instalacion.potenciaInstaladaW()),
            nullSeguro(instalacion.referenciaCatastral()),
            nullSeguro(punto.referenciaCatastral()),
            nullSeguro(instalacion.centroTransformacion()),
            nullSeguro(punto.centroTransformacion()),
            version.name());
        return Hashes.sha256(entrada);
    }

    private String nullSeguro(String valor) { return valor == null ? "" : valor; }
}
