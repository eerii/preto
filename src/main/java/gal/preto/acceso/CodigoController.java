package gal.preto.acceso;

import gal.preto.comun.*;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Códigos de acceso", description = "Cambia un código por un token curto e rota os códigos da comunidade.")
public class CodigoController {

    private final CodigoRepository codigos;
    private final ActividadeRepository actividades;

    public CodigoController(CodigoRepository codigos, ActividadeRepository actividades) {
        this.codigos = codigos;
        this.actividades = actividades;
    }

    @PostMapping("/codigos/sesion")
    @Operation(summary = "Cambia un código por un token curto")
    Respuesta sesion(@RequestBody Peticion peticion) {
        Acceso acceso = codigos.porCodigo(peticion.codigo());
        if (acceso == null) { throw new ErroApi(new ErroDominio.AutenticacionRequirida()); }
        CodigoRepository.TokenCreado token = codigos.crearToken(acceso, Duration.ofHours(2));
        return new Respuesta(token.token(), "Bearer", token.expiresIn(), acceso.capacidade().name(), acceso.puntoId());
    }

    @PostMapping("/comunidades/{id}/codigos/{tipo}/rotacion")
    @Operation(summary = "Rota un código da comunidade coa clave de recuperación")
    Respuesta rotar(
        @Parameter(description = "Identificador da comunidade", example = "0192f7c0-0000-7000-8000-000000000001")
        @PathVariable UUID id,
        @Parameter(description = "Tipo de código", example = "CONSULTA")
        @PathVariable String tipo,
        @RequestBody Rotacion rotacion) {
        validarTipo(tipo);
        UUID daClave = codigos.comunidadeDoCodigo(rotacion.claveRecuperacion(), "RECUPERACION");
        if (daClave == null || !daClave.equals(id)) { throw new ErroApi(new ErroDominio.SenPermiso()); }
        if ("PUNTO".equals(tipo)) {
            Acceso punto = codigos.porCodigo(rotacion.codigoActual());
            if (punto == null || !punto.punto() || !punto.comunidadeId().equals(id)) {
                throw new ErroApi(new ErroDominio.AutenticacionRequirida());
            }
            String novo = codigos.novoCodigo();
            codigos.gardarPunto(punto.puntoId(), novo);
            codigos.revogarTokensPunto(punto.puntoId());
            return new Respuesta(novo, "Codigo", 0, "PUNTO", punto.puntoId());
        }
        UUID doCodigo = codigos.comunidadeDoCodigo(rotacion.codigoActual(), tipo);
        if (doCodigo == null || !doCodigo.equals(id)) {
            throw new ErroApi(new ErroDominio.AutenticacionRequirida());
        }
        String novo = codigos.novoCodigo();
        codigos.rotar(id, tipo, novo);
        if ("XESTION".equals(tipo)) { codigos.revogarTokens(id); }
        actividades.rexistrar(id, "rotacion", "rotouse o código " + tipo);
        return new Respuesta(novo, "Codigo", 0, tipo, null);
    }

    @GetMapping("/publico/{codigoConsulta}/actividade")
    @Operation(summary = "Le o rexistro de actividade pública")
    List<ActividadeRepository.Actividade> actividade(
        @Parameter(description = "Código de consulta da comunidade", example = "consulta-demo")
        @PathVariable String codigoConsulta) {
        UUID comunidade = codigos.comunidadeDoCodigo(codigoConsulta, "CONSULTA");
        if (comunidade == null) { throw new ErroApi(new ErroDominio.AutenticacionRequirida()); }
        return actividades.deComunidade(comunidade);
    }

    private void validarTipo(String tipo) {
        if (!java.util.Set.of("XESTION", "CONSULTA", "PUNTO").contains(tipo)) {
            throw new ErroApi(new ErroDominio.DatosInvalidos("tipo", "non é XESTION nin CONSULTA"));
        }
    }

    @Schema(description = "Petición dun token a partir dun código")
    public record Peticion(
        @Schema(description = "Código da comunidade ou do punto", example = "xestion-demo")
        @NotBlank String codigo) {
    }

    @Schema(description = "Rotación dun código coa clave de recuperación")
    public record Rotacion(
        @Schema(description = "Código que se vai rotar", example = "consulta-demo")
        @NotBlank String codigoActual,
        @Schema(description = "Clave de recuperación da comunidade", example = "recuperacion-demo")
        @NotBlank String claveRecuperacion) {
    }

    @Schema(description = "Token curto ou código novo")
    public record Respuesta(
        @Schema(description = "Token opaco ou código novo", example = "j8Zr4Qm2Lx7Tn1Wp") String token,
        @Schema(description = "Esquema de autenticación para o token", example = "Bearer") String tokenType,
        @Schema(description = "Segundos de vida do token", example = "7200") long expiresIn,
        @Schema(description = "Capacidade do acceso", example = "XESTION") String capacidade,
        @Schema(description = "Identificador do punto, se o código é dun punto",
            example = "0192f7c0-0000-7000-8000-000000000001") UUID puntoId) {
    }
}
