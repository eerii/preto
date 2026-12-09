package gal.preto.acceso;

import gal.preto.comun.*;
import gal.preto.comun.ErroHandler.ProblemaErro;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.filter.*;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class Seguridade {

    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> etag() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> rexistro =
            new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        rexistro.addUrlPatterns("/*");
        return rexistro;
    }

    @Bean
    SecurityFilterChain cadea(HttpSecurity http, AccesoService acceso, ObjectMapper json,
        @org.springframework.beans.factory.annotation.Value("${preto.limite.peticions:300}")
        int limite, NamedParameterJdbcOperations jdbc) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(p -> p.anyRequest().permitAll())
            .addFilterBefore(new FiltroVersion(json),
                org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
            .addFilterBefore(new FiltroAcceso(acceso, json),
                org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
            .addFilterAfter(new FiltroLimite(limite, json),
                org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
            .addFilterAfter(new FiltroIdempotencia(jdbc, json),
                org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
            .build();
    }

    static final class FiltroVersion extends OncePerRequestFilter {

        private final ObjectMapper json;
        FiltroVersion(ObjectMapper json) { this.json = json; }
        @Override
        protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse resposta,
            FilterChain cadea) throws ServletException, IOException {
            String version = peticion.getHeader("API-Version");
            if (version != null && !version.isBlank() && !"v1".equals(version) && !"v2".equals(version)) {
                resposta.setStatus(400);
                resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                json.writeValue(resposta.getOutputStream(), ProblemaErro.de(
                    new gal.preto.comun.ErroDominio.VersionApiDescoñecida(version),
                    peticion.getRequestURI()));
                return;
            }
            if (version == null || version.isBlank() || "v1".equals(version)) {
                resposta.setHeader("Deprecation", "true");
                resposta.setHeader("Sunset", "Wed, 31 Dec 2026 23:59:59 GMT");
            }
            cadea.doFilter(peticion, resposta);
        }
    }

    static final class FiltroAcceso extends OncePerRequestFilter {

        private final AccesoService acceso;
        private final ObjectMapper json;
        FiltroAcceso(AccesoService acceso, ObjectMapper json) {
            this.acceso = acceso;
            this.json = json;
        }
        @Override
        protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse resposta,
            FilterChain cadea) throws ServletException, IOException {
            try {
                acceso.resolver(peticion);
                cadea.doFilter(peticion, resposta);
            } catch (ErroApi e) {
                resposta.setStatus(e.erro().status());
                resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                json.writeValue(resposta.getOutputStream(),
                    ProblemaErro.de(e.erro(), peticion.getRequestURI()));
            } finally { acceso.limpar(); }
        }
    }

    static final class FiltroLimite extends OncePerRequestFilter {

        private final int limite;
        private final ObjectMapper json;
        private final java.util.Map<String, long[]> ventas = new ConcurrentHashMap<>();
        FiltroLimite(int limite, ObjectMapper json) {
            this.limite = limite;
            this.json = json;
        }
        @Override
        protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse resposta,
            FilterChain cadea) throws ServletException, IOException {
            int tope = peticion.getRequestURI().startsWith("/publico/") ? Math.min(limite, 30)
                : limite;
            String clave = Hashes.sha256(
                String.valueOf(peticion.getHeader("Authorization")) + peticion.getRemoteAddr());
            long agora = System.currentTimeMillis();
            long[] venta = ventas.compute(clave, (k, valor) ->
                valor == null || agora - valor[0] >= 60_000 ? new long[]{agora, 1}
                    : new long[]{valor[0], valor[1] + 1});
            long restantes = Math.max(0, tope - venta[1]);
            resposta.setHeader("X-RateLimit-Limit", Integer.toString(tope));
            resposta.setHeader("X-RateLimit-Remaining", Long.toString(restantes));
            resposta.setHeader("X-RateLimit-Reset", Long.toString((venta[0] + 60_000) / 1000));
            if (venta[1] > tope) {
                resposta.setHeader("Retry-After", "60");
                resposta.setStatus(429);
                resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                json.writeValue(resposta.getOutputStream(), ProblemaErro.de(
                    new gal.preto.comun.ErroDominio.LimiteExcedido(tope),
                    peticion.getRequestURI()));
                return;
            }
            cadea.doFilter(peticion, resposta);
        }
    }
}
