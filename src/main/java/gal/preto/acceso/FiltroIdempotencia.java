package gal.preto.acceso;

import gal.preto.comun.*;
import gal.preto.comun.ErroHandler.ProblemaErro;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.ObjectMapper;

public class FiltroIdempotencia extends OncePerRequestFilter {

    private static final List<Pattern> RUTAS = List.of(
        Pattern.compile("^/repartos$"), Pattern.compile("^/liquidacions$"),
        Pattern.compile("^/liquidacions/[^/]+/peche$"),
        Pattern.compile("^/liquidacions/[^/]+/rectificacions$"),
        Pattern.compile("^/importacions$"), Pattern.compile("^/importacions/pvgis$"),
        Pattern.compile("^/puntos-subministro/[^/]+/validacions$"));
    private final NamedParameterJdbcOperations jdbc;
    private final ObjectMapper json;

    public FiltroIdempotencia(NamedParameterJdbcOperations jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse resposta,
        FilterChain cadea) throws ServletException, IOException {
        if (!aplica(peticion)) {
            cadea.doFilter(peticion, resposta);
            return;
        }
        String clave = peticion.getHeader("Idempotency-Key");
        if (clave == null || clave.isBlank()) {
            escribir(resposta, 400, new ErroDominio.PeticionInvalida(
                "Idempotency-Key é obrigatoria neste POST"), peticion.getRequestURI());
            return;
        }
        CachedBodyRequest cacheada = new CachedBodyRequest(peticion);
        String hash = Hashes.sha256(cacheada.corpo());
        String suxeito = Hashes.sha256(String.valueOf(peticion.getHeader("Authorization")));
        Resposta anterior = buscar(clave, suxeito, peticion.getRequestURI());
        if (anterior != null) {
            if (!anterior.hash().equals(hash)) {
                escribir(resposta, 409, new ErroDominio.IdempotenciaConflicto(),
                    peticion.getRequestURI());
                return;
            }
            resposta.setStatus(anterior.status());
            if (anterior.contentType() != null) { resposta.setContentType(anterior.contentType()); }
            if (anterior.location() != null) { resposta.setHeader("Location", anterior.location()); }
            resposta.getOutputStream().write(anterior.corpo().getBytes(StandardCharsets.UTF_8));
            return;
        }
        ContentCachingResponseWrapper saida = new ContentCachingResponseWrapper(resposta);
        cadea.doFilter(cacheada, saida);
        if (saida.getStatus() < 500) { gardar(clave, suxeito, peticion.getRequestURI(), hash, saida); }
        saida.copyBodyToResponse();
    }

    private boolean aplica(HttpServletRequest peticion) {
        return "POST".equals(peticion.getMethod())
            && RUTAS.stream().anyMatch(p -> p.matcher(peticion.getRequestURI()).matches());
    }

    private Resposta buscar(String clave, String suxeito, String ruta) {
        List<Resposta> respostas = jdbc.query("""
            SELECT hash_corpo, resposta_status, resposta_corpo, content_type, location
            FROM idempotencia WHERE clave = :clave AND suxeito = :suxeito AND ruta = :ruta
            """, Map.of("clave", clave, "suxeito", suxeito, "ruta", ruta),
            (fila, numero) -> new Resposta(fila.getString("hash_corpo"),
                fila.getInt("resposta_status"), fila.getString("resposta_corpo"),
                fila.getString("content_type"), fila.getString("location")));
        return respostas.isEmpty() ? null : respostas.getFirst();
    }

    private void gardar(String clave, String suxeito, String ruta, String hash, ContentCachingResponseWrapper saida) {
        Map<String, Object> valores = new HashMap<>();
        valores.put("clave", clave);
        valores.put("suxeito", suxeito);
        valores.put("ruta", ruta);
        valores.put("hash", hash);
        valores.put("status", saida.getStatus());
        valores.put("corpo", new String(saida.getContentAsByteArray(), StandardCharsets.UTF_8));
        valores.put("tipo", saida.getContentType());
        valores.put("location", saida.getHeader("Location"));
        valores.put("creada", java.sql.Timestamp.from(java.time.Instant.now()));
        jdbc.update("""
            INSERT INTO idempotencia (clave, suxeito, ruta, hash_corpo, resposta_status,
                resposta_corpo, content_type, location, creada_en)
            VALUES (:clave, :suxeito, :ruta, :hash, :status, :corpo, :tipo, :location, :creada)
            ON CONFLICT (clave, suxeito, ruta) DO NOTHING
            """, valores);
    }

    private void escribir(HttpServletResponse resposta, int status, ErroDominio erro,
        String instance) throws IOException {
        resposta.setStatus(status);
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), ProblemaErro.de(erro, instance));
    }

    private record Resposta(String hash, int status, String corpo, String contentType, String location) {
    }

    static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] corpo;
        CachedBodyRequest(HttpServletRequest peticion) throws IOException {
            super(peticion);
            this.corpo = peticion.getInputStream().readAllBytes();
        }
        byte[] corpo() { return corpo.clone(); }
        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream entrada = new ByteArrayInputStream(corpo);
            return new ServletInputStream() {
                public boolean isFinished() { return entrada.available() == 0; }
                public boolean isReady() { return true; }
                public void setReadListener(ReadListener listener) { }
                public int read() { return entrada.read(); }
            };
        }
        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
        @Override
        public int getContentLength() { return corpo.length; }
        @Override
        public long getContentLengthLong() { return corpo.length; }
    }
}
