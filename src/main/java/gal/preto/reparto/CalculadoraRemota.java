package gal.preto.reparto;

import java.net.http.HttpClient;
import java.time.*;
import java.util.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.retry.annotation.*;
import org.springframework.web.client.RestClient;

public class CalculadoraRemota implements CalculadoraCoeficientes {

    private static final int FALLOS_PARA_ABRIR = 3;
    private static final Duration ABERTO = Duration.ofSeconds(30);

    private final RestClient cliente;
    private int fallos;
    private Instant abertoAta = Instant.MIN;

    public CalculadoraRemota(String url) {
        HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(1)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(2));
        this.cliente = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    @Override
    @Retryable(retryFor = CalculadoraNonDisponible.class, maxAttempts = 2, backoff = @Backoff(delay = 100))
    public List<Reparto.ResultadoSocie> calcular(int[] xeracion, List<RepartoService.Entrada> entradas) {
        antes();
        try {
            List<PuntoCoeficientes> coeficientes = entradas.stream()
                .map(e -> new PuntoCoeficientes(e.puntoId(), e.betas())).toList();
            List<Consumo> consumos = entradas.stream()
                .map(e -> new Consumo(e.puntoId(), e.consumo())).toList();
            Respuesta respuesta = cliente.post().uri("/calculos")
                .body(new Peticion(xeracion, coeficientes, consumos))
                .retrieve().body(Respuesta.class);
            if (respuesta == null || respuesta.resultados() == null) {
                throw new CalculadoraNonDisponible("resposta baleira");
            }
            exito();
            return respuesta.resultados().stream()
                .map(r -> new Reparto.ResultadoSocie(r.puntoId(), r.autoconsumoWh(),
                    r.excedenteWh()))
                .toList();
        } catch (CalculadoraNonDisponible e) {
            fallo();
            throw e;
        } catch (RuntimeException e) {
            fallo();
            throw new CalculadoraNonDisponible(e);
        }
    }

    @Override
    public Reparto.Orixe orixe() { return Reparto.Orixe.MICROSERVICIO; }

    private synchronized void antes() {
        if (Instant.now().isBefore(abertoAta)) { throw new CalculadoraNonDisponible("circuíto aberto"); }
    }

    private synchronized void fallo() {
        fallos++;
        if (fallos >= FALLOS_PARA_ABRIR) { abertoAta = Instant.now().plus(ABERTO); }
    }

    private synchronized void exito() { fallos = 0; }

    record Peticion(int[] xeracion, List<PuntoCoeficientes> coeficientes, List<Consumo> consumos) {
    }

    record PuntoCoeficientes(UUID puntoId, int[] betas) {
    }

    record Consumo(UUID puntoId, int[] valores) {
    }

    record Respuesta(List<Resultado> resultados) {
    }

    record Resultado(UUID puntoId, int[] autoconsumoWh, int[] excedenteWh) {
    }
}
