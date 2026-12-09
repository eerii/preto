package gal.preto;

import gal.preto.acordo.*;
import gal.preto.coeficientes.*;
import gal.preto.comun.HalPage.Paxinacion;
import gal.preto.comunidade.*;
import gal.preto.punto.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class IntegracionTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ComunidadeRepository comunidades;

    @Autowired
    protected PuntoRepository puntos;

    @Autowired
    protected AcordoRepository acordos;

    @Autowired
    protected CoeficientesRepository versions;

    @Autowired
    protected NamedParameterJdbcOperations jdbc;

    @Autowired
    protected ObjectMapper json;

    protected String auth() {
        return "Codigo xestion-demo";
    }

    protected Comunidade comunidade() {
        return comunidades.listar(null, null, paxinacion(), null).getFirst();
    }

    protected PuntoSubministro punto(String cups) {
        return puntos.porCups(cups);
    }

    protected AcordoReparto acordoVixente() {
        return acordos.listar(comunidade().id(), "VIXENTE", paxinacion(), null).getFirst();
    }

    protected VersionCoeficientes versionVixente() {
        return versions.listarPorAcordo(acordoVixente().id(), paxinacion()).getFirst();
    }

    protected Paxinacion paxinacion() {
        return new Paxinacion(0, 100, "id", false);
    }

    protected String json(Object valor) throws Exception {
        return json.writeValueAsString(valor);
    }

    protected List<String> cups() {
        return puntos.listar(null, null, null, null, paxinacion()).stream()
            .map(PuntoRepository.PuntoLista::cups).toList();
    }
}
