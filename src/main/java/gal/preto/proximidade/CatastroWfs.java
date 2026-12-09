package gal.preto.proximidade;

import java.io.StringReader;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

@Component
public class CatastroWfs implements CatastroEdificios {

    private static final int FALLOS_PARA_ABRIR = 3;
    private static final Duration ABERTO = Duration.ofSeconds(30);

    private final String base;
    private final CatastroCacheRepository cache;
    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5)).build();
    private int fallos;
    private Instant abertoAta = Instant.MIN;

    public CatastroWfs(@Value("${preto.catastro.url:https://ovc.catastro.meh.es/INSPIRE/wfsBU.aspx}")
        String base, CatastroCacheRepository cache) {
        this.base = base;
        this.cache = cache;
    }

    @Override
    public Edificio edificioMaisProximo(int utmX, int utmY) {
        String bbox = bboxKey(utmX, utmY);
        Edificio cacheado = cache.porBbox(bbox);
        if (cacheado != null) { return conDistancia(cacheado, utmX, utmY); }
        Edificio atopado = buscar(utmX, utmY, 120);
        if (atopado == null) { atopado = buscar(utmX, utmY, 240); }
        if (atopado != null) { cache.gardar(bbox, atopado); }
        return atopado;
    }

    private Edificio buscar(int utmX, int utmY, int ancho) {
        antes();
        for (int intento = 0; intento < 2; intento++) {
            try {
                List<Edificio> edificios = parse(fetch(utmX, utmY, ancho), utmX, utmY);
                exito();
                return edificios.stream()
                    .min((a, b) -> Integer.compare(a.distanciaMetros(), b.distanciaMetros()))
                    .orElse(null);
            } catch (RuntimeException e) {
                if (intento == 1) {
                    fallo();
                    throw new CatastroNonDisponible(e);
                }
            }
        }
        return null;
    }

    private String fetch(int utmX, int utmY, int ancho) {
        int metade = ancho / 2;
        return fetch((utmX - metade) + "," + (utmY - metade) + "," + (utmX + metade) + "," + (utmY + metade), 20, 5);
    }

    private String fetch(String bbox, int conta, int segundos) {
        String url = base + "?service=wfs&version=2.0.0&request=getfeature"
            + "&typenames=bu:Building&srsname=EPSG:25829&count=" + conta + "&bbox=" + bbox;
        try {
            HttpRequest peticion = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(segundos)).GET().build();
            HttpResponse<String> resposta = http.send(peticion,
                HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() != 200) {
                throw new CatastroNonDisponible("HTTP " + resposta.statusCode());
            }
            return resposta.body();
        } catch (java.io.IOException | InterruptedException e) {
            if (e instanceof InterruptedException) { Thread.currentThread().interrupt(); }
            throw new CatastroNonDisponible(e);
        }
    }

    @Override
    public List<Edificio> fondo(int minX, int minY, int maxX, int maxY) {
        String clave = CatastroEdificios.claveFondo(minX, minY, maxX, maxY);
        List<Edificio> cacheados = cache.fondo(clave);
        if (!cacheados.isEmpty()) { return cacheados; }
        try {
            List<Edificio> atopados = parse(fetch(minX + "," + minY + "," + maxX + ","
                + maxY, 1000, 60), minX, minY);
            if (atopados.isEmpty()) { return List.of(); }
            cache.gardarFondo(clave, atopados);
            return atopados;
        } catch (RuntimeException e) { return List.of(); }
    }

    public static List<Edificio> parse(String xml, double utmX, double utmY) {
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setNamespaceAware(true);
            NodeList buildings = fabrica.newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)))
                .getElementsByTagNameNS("*", "Building");
            List<Edificio> edificios = new ArrayList<>();
            for (int i = 0; i < buildings.getLength(); i++) {
                Element building = (Element) buildings.item(i);
                String localId = texto(building, "localId");
                if (localId == null || localId.length() < 14) { continue; }
                List<List<Punto>> aneis = aneis(building);
                if (aneis.isEmpty() || aneis.getFirst().size() < 3) { continue; }
                Punto centroide = centroide(aneis.getFirst());
                edificios.add(new Edificio(localId.substring(0, 14), aneis, centroide,
                    distanciaAoAnel(utmX, utmY, aneis.getFirst())));
            }
            return edificios;
        } catch (Exception e) { throw new CatastroNonDisponible(e); }
    }

    private static String texto(Element pai, String nome) {
        NodeList nodos = pai.getElementsByTagNameNS("*", nome);
        return nodos.getLength() == 0 ? null : nodos.item(0).getTextContent().trim();
    }

    private static List<List<Punto>> aneis(Element building) {
        NodeList posLists = building.getElementsByTagNameNS("*", "posList");
        List<List<Punto>> aneis = new ArrayList<>();
        for (int i = 0; i < posLists.getLength(); i++) {
            String[] valores = posLists.item(i).getTextContent().trim().split("\\s+");
            List<Punto> puntos = new ArrayList<>();
            for (int j = 0; j + 1 < valores.length; j += 2) {
                puntos.add(new Punto(Double.parseDouble(valores[j]),
                    Double.parseDouble(valores[j + 1])));
            }
            if (!puntos.isEmpty()) { aneis.add(puntos); }
        }
        return aneis;
    }

    private static Punto centroide(List<Punto> anel) {
        double x = 0;
        double y = 0;
        for (Punto punto : anel) {
            x += punto.x();
            y += punto.y();
        }
        return new Punto(x / anel.size(), y / anel.size());
    }

    private static Edificio conDistancia(Edificio edificio, double x, double y) {
        return new Edificio(edificio.rc(), edificio.aneis(), edificio.centroide(),
            distanciaAoAnel(x, y, edificio.aneis().getFirst()));
    }

    private static int distanciaAoAnel(double x, double y, List<Punto> anel) {
        double minimo = Double.MAX_VALUE;
        for (int i = 0; i < anel.size(); i++) {
            Punto a = anel.get(i);
            Punto b = anel.get((i + 1) % anel.size());
            minimo = Math.min(minimo, distanciaSegmento(x, y, a, b));
        }
        return (int) Math.ceil(minimo);
    }

    private static double distanciaSegmento(double x, double y, Punto a, Punto b) {
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double lonxitude = dx * dx + dy * dy;
        if (lonxitude == 0) { return Math.hypot(x - a.x(), y - a.y()); }
        double t = Math.max(0, Math.min(1, ((x - a.x()) * dx + (y - a.y()) * dy) / lonxitude));
        return Math.hypot(x - (a.x() + t * dx), y - (a.y() + t * dy));
    }

    private static String bboxKey(int x, int y) {
        return (Math.floorDiv(x, 10) * 10) + ":" + (Math.floorDiv(y, 10) * 10);
    }

    private synchronized void antes() {
        if (Instant.now().isBefore(abertoAta)) { throw new CatastroNonDisponible("circuíto aberto"); }
    }

    private synchronized void fallo() {
        fallos++;
        if (fallos >= FALLOS_PARA_ABRIR) { abertoAta = Instant.now().plus(ABERTO); }
    }

    private synchronized void exito() { fallos = 0; }
}
