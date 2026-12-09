package gal.preto.calc;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class CalculoController {

    @PostMapping("/calculos")
    ResultadoCalculo calcular(@RequestBody PeticionCalculo peticion) {
        if (peticion.xeracion() == null || peticion.coeficientes() == null || peticion.consumos() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
        }
        int horas = peticion.xeracion().length;
        if (peticion.coeficientes().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
        }
        for (PuntoCoeficientes coeficientes : peticion.coeficientes()) {
            if (coeficientes.betas() == null || coeficientes.betas().length != horas) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }
        int puntos = peticion.coeficientes().size();
        int[][] betas = new int[puntos][];
        int[][] consumos = new int[puntos][];
        int[][] autoconsumo = new int[puntos][horas];
        int[][] excedente = new int[puntos][horas];
        for (int i = 0; i < puntos; i++) {
            betas[i] = peticion.coeficientes().get(i).betas();
            Consumo consumo = null;
            for (Consumo posible : peticion.consumos()) {
                if (posible.puntoId().equals(peticion.coeficientes().get(i).puntoId())) {
                    consumo = posible;
                    break;
                }
            }
            if (consumo == null) { throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY); }
            if (consumo.valores() == null || consumo.valores().length != horas) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
            }
            consumos[i] = consumo.valores();
        }
        long[] individuais = new long[puntos];
        for (int hora = 0; hora < horas; hora++) {
            long suma = 0;
            for (int i = 0; i < puntos; i++) {
                individuais[i] = (long) peticion.xeracion()[hora] * betas[i][hora] / 1_000_000;
                suma += individuais[i];
            }
            for (int i = 0; suma < peticion.xeracion()[hora]; i = (i + 1) % puntos, suma++) {
                individuais[i]++;
            }
            for (int i = 0; i < puntos; i++) {
                autoconsumo[i][hora] = (int) Math.min(consumos[i][hora], individuais[i]);
                excedente[i][hora] = (int) (individuais[i] - autoconsumo[i][hora]);
            }
        }
        List<ResultadoPunto> resultados = new ArrayList<>();
        for (int i = 0; i < puntos; i++) {
            resultados.add(new ResultadoPunto(peticion.coeficientes().get(i).puntoId(),
                autoconsumo[i], excedente[i]));
        }
        comprobarInvariante(resultados, peticion.xeracion());
        return new ResultadoCalculo(resultados);
    }

    private ResultadoPunto repartir(PuntoCoeficientes coeficientes, Consumo consumo, int[] xeracion) {
        int[] autoconsumo = new int[xeracion.length];
        int[] excedente = new int[xeracion.length];
        for (int hora = 0; hora < xeracion.length; hora++) {
            long individual = (long) xeracion[hora] * coeficientes.betas()[hora] / 1_000_000;
            autoconsumo[hora] = (int) Math.min(consumo.valores()[hora], individual);
            excedente[hora] = (int) (individual - autoconsumo[hora]);
        }
        return new ResultadoPunto(coeficientes.puntoId(), autoconsumo, excedente);
    }

    private void comprobarInvariante(List<ResultadoPunto> resultados, int[] xeracion) {
        for (int hora = 0; hora < xeracion.length; hora++) {
            long suma = 0;
            for (ResultadoPunto resultado : resultados) {
                suma += resultado.autoconsumoWh()[hora] + resultado.excedenteWh()[hora];
            }
            if (suma != xeracion[hora]) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }
    }

    record PeticionCalculo(int[] xeracion, List<PuntoCoeficientes> coeficientes, List<Consumo> consumos) {
    }

    record PuntoCoeficientes(UUID puntoId, int[] betas) {
    }

    record Consumo(UUID puntoId, int[] valores) {
    }

    record ResultadoCalculo(List<ResultadoPunto> resultados) {
    }

    record ResultadoPunto(UUID puntoId, int[] autoconsumoWh, int[] excedenteWh) {
    }
}
