package gal.preto.acceso;

import gal.preto.comun.*;
import gal.preto.punto.PuntoRepository;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class Autorizacion {

    private final AccesoService acceso;
    private final PuntoRepository puntos;

    public Autorizacion(AccesoService acceso, PuntoRepository puntos) {
        this.acceso = acceso;
        this.puntos = puntos;
    }

    public Acceso actual() { return acceso.actual(); }

    public boolean esXestion() { return acceso.actual().xestion(); }

    public List<UUID> comunidadesVisibles() {
        Acceso a = acceso.actual();
        return a.xestion() || a.consulta() ? List.of(a.comunidadeId()) : List.of();
    }

    public void exixirXestion() {
        if (!acceso.actual().xestion()) { throw new ErroApi(new ErroDominio.SenPermiso()); }
    }

    public void exixirVerComunidade(UUID comunidadeId) {
        Acceso a = acceso.actual();
        if (!comunidadeId.equals(a.comunidadeId()) || a.capacidade() == Acceso.Capacidade.PUNTO
            || a.capacidade() == Acceso.Capacidade.RECUPERACION) {
            throw new ErroApi(new ErroDominio.NonAtopado("A comunidade"));
        }
    }

    public void exixirXestionComunidade(UUID comunidadeId) {
        Acceso a = acceso.actual();
        if (!comunidadeId.equals(a.comunidadeId()) || a.capacidade() == Acceso.Capacidade.PUNTO
            || a.capacidade() == Acceso.Capacidade.RECUPERACION) {
            throw new ErroApi(new ErroDominio.NonAtopado("A comunidade"));
        }
        if (!a.xestion()) { throw new ErroApi(new ErroDominio.CapacidadeInsuficiente()); }
    }

    public void exixirVerPunto(UUID puntoId) {
        Acceso a = acceso.actual();
        if (a.xestion()) {
            exixirVerComunidade(a.comunidadeId());
            return;
        }
        if (a.punto() && puntoId.equals(a.puntoId())) { return; }
        throw new ErroApi(new ErroDominio.NonAtopado("O punto de subministro"));
    }

    public void exixirVerLiquidacion(UUID comunidadeId, List<UUID> puntosLiquidacion) {
        Acceso a = acceso.actual();
        if (a.xestion() && comunidadeId.equals(a.comunidadeId())) { return; }
        if (a.punto() && puntosLiquidacion.contains(a.puntoId())) { return; }
        throw new ErroApi(new ErroDominio.NonAtopado("A liquidación"));
    }
}
