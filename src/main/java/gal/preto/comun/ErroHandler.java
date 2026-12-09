package gal.preto.comun;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ErroHandler {

    @ExceptionHandler(ErroApi.class)
    ResponseEntity<ProblemaErro> erroApi(ErroApi excepcion, HttpServletRequest peticion) {
        ErroDominio erro = excepcion.erro();
        return resposta(ProblemaErro.de(erro, peticion.getRequestURI()), erro.status());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemaErro> validacion(MethodArgumentNotValidException excepcion,
        HttpServletRequest peticion) {
        List<Map<String, Object>> errors = excepcion.getBindingResult().getFieldErrors().stream()
            .map(this::campo)
            .toList();
        return resposta(ProblemaErro.de(new ErroDominio.DatosInvalidos(errors), peticion.getRequestURI()), 422);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ProblemaErro> tipoNonAdmitido(HttpMediaTypeNotSupportedException excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.TipoNonAdmitido(), peticion.getRequestURI()), 415);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemaErro> corpoMalformado(HttpMessageNotReadableException excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.CorpoMalformado(), peticion.getRequestURI()), 400);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<ProblemaErro> parametroInvalido(Exception excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.PeticionInvalida(excepcion.getMessage()),
            peticion.getRequestURI()), 400);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ProblemaErro> nonAtopado(NoResourceFoundException excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.NonAtopado("O recurso"), peticion.getRequestURI()), 404);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemaErro> senPermiso(AccessDeniedException excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.SenPermiso(), peticion.getRequestURI()), 403);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemaErro> senAutenticacion(AuthenticationException excepcion,
        HttpServletRequest peticion) {
        return resposta(ProblemaErro.de(new ErroDominio.AutenticacionRequirida(), peticion.getRequestURI()), 401);
    }

    private Map<String, Object> campo(FieldError erro) {
        return Map.of("campo", erro.getField(),
            "motivo", erro.getDefaultMessage() == null ? "inválido" : erro.getDefaultMessage());
    }

    private ResponseEntity<ProblemaErro> resposta(ProblemaErro erro, int status) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(erro);
    }

    public record ProblemaErro(String type, String title, int status, String detail,
        String instance, List<Map<String, Object>> errors) {

        public static ProblemaErro de(ErroDominio erro, String instance) {
            return new ProblemaErro(erro.type(), erro.title(), erro.status(), erro.detail(), instance, erro.errors());
        }
    }
}
