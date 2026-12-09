package gal.preto.acceso;

import gal.preto.comun.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class AccesoService {

    private final CodigoRepository codigos;
    private final ThreadLocal<Acceso> actual = new ThreadLocal<>();

    public AccesoService(CodigoRepository codigos) { this.codigos = codigos; }

    public void resolver(HttpServletRequest peticion) {
        String cabecera = peticion.getHeader("Authorization");
        actual.remove();
        if (cabecera == null) { return; }
        Acceso acceso = null;
        if (cabecera.startsWith("Codigo ")) {
            acceso = codigos.porCodigo(cabecera.substring(7).trim());
        } else if (cabecera.startsWith("Bearer ")) {
            acceso = codigos.porToken(cabecera.substring(7).trim());
        }
        if (acceso == null) { throw new ErroApi(new ErroDominio.AutenticacionRequirida()); }
        actual.set(acceso);
    }

    public Acceso actual() {
        Acceso acceso = actual.get();
        if (acceso == null) { throw new ErroApi(new ErroDominio.AutenticacionRequirida()); }
        return acceso;
    }

    public void limpar() { actual.remove(); }
}
