package gal.preto.reparto;

import java.util.List;

public class CalculadoraLocal implements CalculadoraCoeficientes {

    @Override
    public List<Reparto.ResultadoSocie> calcular(int[] xeracion, List<RepartoService.Entrada> entradas) {
        return CalculoReparto.calcular(xeracion, entradas);
    }

    @Override
    public Reparto.Orixe orixe() { return Reparto.Orixe.MONOLITO; }
}
