package gal.preto.reparto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class RepartoConfiguracion {

    @Bean
    CalculadoraCoeficientes calculadora(@Value("${preto.calc.url:}") String url) {
        return url == null || url.isBlank() ? new CalculadoraLocal() : new CalculadoraRemota(url);
    }
}
