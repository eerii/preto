package gal.preto.reparto;

import java.util.List;

public interface CalculadoraCoeficientes {

    List<Reparto.ResultadoSocie> calcular(int[] xeracion, List<RepartoService.Entrada> entradas);

    Reparto.Orixe orixe();
}
