package gal.preto.proximidade;

import gal.preto.coeficientes.*;
import gal.preto.comun.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.instalacion.*;
import gal.preto.liquidacion.*;
import gal.preto.punto.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class PlanoService {

    private static final List<LugarUtm> LUGARES = List.of(
        new LugarUtm("Outes", 507020.7, 4743669.4),
        new LugarUtm("Esteiro", 508452.4, 4740931.5),
        new LugarUtm("Roo", 505476.7, 4741206.1),
        new LugarUtm("Cando", 511570.5, 4743623.4),
        new LugarUtm("O Freixo de Sabardes", 503867.2, 4739783.7),
        new LugarUtm("Noia", 510393.6, 4738358.0),
        new LugarUtm("Valadares", 502981.1, 4746979.0));
    private final InstalacionRepository instalacions;
    private final PuntoRepository puntos;
    private final ValidacionRepository validacions;
    private final CoeficientesRepository versions;
    private final LiquidacionRepository liquidacions;
    private final CatastroCacheRepository catastro;
    private final CatastroEdificios edificios;
    private final ProximidadeService proximidade;
    private final Clock reloxo;

    public PlanoService(InstalacionRepository instalacions, PuntoRepository puntos,
        ValidacionRepository validacions, CoeficientesRepository versions,
        LiquidacionRepository liquidacions, CatastroCacheRepository catastro,
        CatastroEdificios edificios, ProximidadeService proximidade, Clock reloxo) {
        this.instalacions = instalacions;
        this.puntos = puntos;
        this.validacions = validacions;
        this.versions = versions;
        this.liquidacions = liquidacions;
        this.catastro = catastro;
        this.edificios = edificios;
        this.proximidade = proximidade;
        this.reloxo = reloxo;
    }

    public PlanoApi.Plano plano(UUID comunidadeId) {
        Instalacion instalacion = instalacions.primeiraDaComunidade(comunidadeId);
        double[] utm = proximidade.utm(instalacion.coordenadas());
        VersionCoeficientes version = version(comunidadeId);
        Liquidacion pechada = liquidacions.ultimaPechada(comunidadeId);
        Map<UUID, Liquidacion.LiniaLiquidacion> linias = new HashMap<>();
        long dias = 30;
        if (pechada != null) {
            pechada.linias().forEach(linia -> linias.put(linia.puntoId(), linia));
            dias = pechada.periodo().lengthOfMonth();
        }
        List<PlanoApi.PuntoPlano> puntosPlano = new ArrayList<>();
        for (PuntoRepository.PuntoLista lista : puntos.listar(comunidadeId, "ACTIVO", null, null,
            new Paxinacion(0, 100, "id", false))) {
            PuntoSubministro punto = puntos.porCups(lista.cups());
            double[] puntoUtm = proximidade.utm(punto.coordenadas());
            Liquidacion.LiniaLiquidacion linia = linias.get(punto.id());
            long consumo = linia == null ? 0 : linia.consumo().valor() / dias;
            long autoconsumo = linia == null ? 0 : linia.autoconsumo().valor() / dias;
            puntosPlano.add(new PlanoApi.PuntoPlano(punto.cups(),
                punto.referenciaCatastral(), aneis(punto.referenciaCatastral()),
                new PlanoApi.PuntoUtm(puntoUtm[0], puntoUtm[1]),
                (int) Math.ceil(Math.hypot(utm[0] - puntoUtm[0], utm[1] - puntoUtm[1])),
                punto.estado().name(), veredicto(punto.id()), beta(version, punto.id()),
                consumo, autoconsumo));
        }
        List<PlanoApi.Lugar> lugares = LUGARES.stream()
            .map(l -> new PlanoApi.Lugar(l.nome(),
                new PlanoApi.PuntoUtm(l.x(), l.y()),
                (int) Math.ceil(Math.hypot(utm[0] - l.x(), utm[1] - l.y()))))
            .toList();
        return new PlanoApi.Plano(new PlanoApi.EdificioVista(utm[0], utm[1],
            instalacion.referenciaCatastral(), aneis(instalacion.referenciaCatastral())),
            List.copyOf(puntosPlano), lugares, fondo(utm[0], utm[1]));
    }

    private List<List<List<PlanoApi.PuntoUtm>>> fondo(double utmX, double utmY) {
        List<List<List<PlanoApi.PuntoUtm>>> edificios = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (int[] tesela : CatastroEdificios.teselasFondo(utmX, utmY)) {
            String clave = CatastroEdificios.claveFondo(tesela[0], tesela[1], tesela[2],
                tesela[3]);
            for (CatastroEdificios.Edificio edificio : catastro.fondo(clave)) {
                if (vistos.add(edificio.rc())) { edificios.add(aneis(edificio)); }
            }
        }
        return edificios;
    }

    public PlanoApi.EdificioResposta edificio(UUID comunidadeId, int utmX, int utmY) {
        CatastroEdificios.Edificio edificio = edificios.edificioMaisProximo(utmX, utmY);
        if (edificio == null) { throw new ErroApi(new ErroDominio.NonAtopado("O edificio do Catastro")); }
        return vista(edificio, comunidadeId);
    }

    public CatastroEdificios.Edificio resolverEdificio(int utmX, int utmY) {
        CatastroEdificios.Edificio edificio = edificios.edificioMaisProximo(utmX, utmY);
        if (edificio == null) { throw new ErroApi(new ErroDominio.NonAtopado("O edificio do Catastro")); }
        return edificio;
    }

    private PlanoApi.EdificioResposta vista(CatastroEdificios.Edificio edificio, UUID comunidadeId) {
        return new PlanoApi.EdificioResposta(edificio.rc(), aneis(edificio),
            new PlanoApi.PuntoUtm(edificio.centroide().x(), edificio.centroide().y()),
            edificio.distanciaMetros(), puntos.existeRc(comunidadeId, edificio.rc()));
    }

    private VersionCoeficientes version(UUID comunidadeId) {
        try {
            return versions.vixenteEn(comunidadeId, reloxo.instant());
        } catch (ErroApi e) { return null; }
    }

    private int beta(VersionCoeficientes version, UUID puntoId) {
        if (version == null) { return 0; }
        int mes = YearMonth.now(reloxo).getMonthValue();
        int[] betas = version.betasDoMes(puntoId, mes);
        long suma = 0;
        for (int beta : betas) { suma += beta; }
        return betas.length == 0 ? 0 : (int) (suma / betas.length);
    }

    private String veredicto(UUID puntoId) {
        try {
            return validacions.ultimaVixente(puntoId).veredicto().name();
        } catch (ErroApi e) { return "PENDENTE"; }
    }

    private List<List<PlanoApi.PuntoUtm>> aneis(String rc) {
        CatastroEdificios.Edificio edificio = rc == null ? null : catastro.porRc(rc);
        return aneis(edificio);
    }

    private List<List<PlanoApi.PuntoUtm>> aneis(CatastroEdificios.Edificio edificio) {
        if (edificio == null) { return List.of(); }
        return edificio.aneis().stream().map(anel -> anel.stream()
            .map(p -> new PlanoApi.PuntoUtm(p.x(), p.y())).toList()).toList();
    }

    private record LugarUtm(String nome, double x, double y) {
    }
}
