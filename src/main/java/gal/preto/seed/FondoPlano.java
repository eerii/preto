package gal.preto.seed;

import gal.preto.comun.ErroApi;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.comunidade.*;
import gal.preto.instalacion.*;
import gal.preto.proximidade.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Garda unha vez os edificios do Catastro que van de fondo no plano. O WFS tarda
 * 30 s por tesela, así que corre ao arrancar e queda na caché.
 */
@Component
@Profile({"dev", "test"})
@Order(2)
public class FondoPlano implements ApplicationRunner {

    private final ComunidadeRepository comunidades;
    private final InstalacionRepository instalacions;
    private final ProximidadeService proximidade;
    private final CatastroEdificios catastro;
    private final boolean usarCatastro;

    public FondoPlano(ComunidadeRepository comunidades, InstalacionRepository instalacions,
        ProximidadeService proximidade, CatastroEdificios catastro,
        @Value("${preto.seed.catastro:false}") boolean usarCatastro) {
        this.comunidades = comunidades;
        this.instalacions = instalacions;
        this.proximidade = proximidade;
        this.catastro = catastro;
        this.usarCatastro = usarCatastro;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!usarCatastro) { return; }
        List<Comunidade> visibles = comunidades.listar(null, null,
            new Paxinacion(0, 20, "id", false), null);
        if (visibles.isEmpty()) { return; }
        for (Comunidade comunidade : visibles) {
            Instalacion instalacion;
            try {
                instalacion = instalacions.primeiraDaComunidade(comunidade.id());
            } catch (ErroApi e) { continue; }
            double[] utm = proximidade.utm(instalacion.coordenadas());
            for (int[] tesela : CatastroEdificios.teselasFondo(utm[0], utm[1])) {
                long inicio = System.currentTimeMillis();
                List<CatastroEdificios.Edificio> edificios = catastro.fondo(tesela[0],
                    tesela[1], tesela[2], tesela[3]);
                System.out.println("Fondo do plano: " + edificios.size() + " edificios en "
                    + (System.currentTimeMillis() - inicio) + " ms");
            }
        }
    }
}
