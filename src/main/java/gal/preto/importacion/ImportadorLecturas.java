package gal.preto.importacion;

import gal.preto.comun.ErroApi;
import gal.preto.instalacion.*;
import gal.preto.lecturas.SerieLectura;
import gal.preto.punto.*;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class ImportadorLecturas {

    private final PuntoRepository puntos;
    private final InstalacionRepository instalacions;

    public ImportadorLecturas(PuntoRepository puntos, InstalacionRepository instalacions) {
        this.puntos = puntos;
        this.instalacions = instalacions;
    }

    public List<Importacion.ErroLiña> importar(YearMonth periodo, byte[] contido,
        UUID importacionId, UUID instalacionId, UUID comunidadeId, List<SerieLectura> saida) {
        List<Importacion.ErroLiña> erros = new ArrayList<>();
        int filas = 0;
        int esperadas = periodo.lengthOfMonth() * 24;
        for (String liña : texto(contido).split("\\R")) {
            String limpa = liña.trim();
            if (limpa.isEmpty() || limpa.toLowerCase().startsWith("cups;")) { continue; }
            filas++;
            String[] campos = limpa.split(";", -1);
            if (campos.length < 4) {
                erros.add(new Importacion.ErroLiña(filas, "formato",
                    "agardaban CUPS;TIPO;valores..."));
                continue;
            }
            String cups = campos[0];
            if (cups.length() != 22) {
                erros.add(new Importacion.ErroLiña(filas, "cups", "debe ter 22 caracteres"));
                continue;
            }
            SerieLectura.Tipo tipo;
            try {
                tipo = SerieLectura.Tipo.valueOf(campos[1].trim());
            } catch (IllegalArgumentException e) {
                erros.add(new Importacion.ErroLiña(filas, "tipo", "non é CONSUMO nin XERACION"));
                continue;
            }
            int[] valores = new int[campos.length - 2];
            for (int i = 2; i < campos.length; i++) {
                try {
                    valores[i - 2] = Integer.parseInt(campos[i].trim());
                } catch (NumberFormatException e) {
                    erros.add(new Importacion.ErroLiña(filas, "valor", "non é enteiro"));
                    break;
                }
            }
            if (erros.size() > 0 && erros.getLast().numeroLinea() == filas) { continue; }
            if (valores.length != esperadas) {
                erros.add(new Importacion.ErroLiña(filas, "valores",
                    "agardaban " + esperadas + " horas"));
                continue;
            }
            UUID suxeito;
            SerieLectura.SuxeitoTipo suxeitoTipo;
            if (instalacionId != null) {
                Instalacion instalacion;
                try {
                    instalacion = instalacions.porCupsXeracion(cups);
                } catch (ErroApi e) {
                    erros.add(new Importacion.ErroLiña(filas, "cups",
                        "non é o CUPS da instalación"));
                    continue;
                }
                if (!instalacion.id().equals(instalacionId) || tipo != SerieLectura.Tipo.XERACION) {
                    erros.add(new Importacion.ErroLiña(filas, "suxeito",
                        "a instalación esixe tipo XERACION"));
                    continue;
                }
                suxeito = instalacion.id();
                suxeitoTipo = SerieLectura.SuxeitoTipo.INSTALACION;
            } else {
                PuntoSubministro punto;
                try {
                    punto = puntos.porCups(cups);
                } catch (ErroApi e) {
                    erros.add(new Importacion.ErroLiña(filas, "cups", "non existe"));
                    continue;
                }
                if (comunidadeId != null && !punto.comunidadeId().equals(comunidadeId)) {
                    erros.add(new Importacion.ErroLiña(filas, "cups", "non pertence á comunidade"));
                    continue;
                }
                if (tipo != SerieLectura.Tipo.CONSUMO) {
                    erros.add(new Importacion.ErroLiña(filas, "tipo",
                        "un punto esixe tipo CONSUMO"));
                    continue;
                }
                suxeito = punto.id();
                suxeitoTipo = SerieLectura.SuxeitoTipo.PUNTO;
            }
            saida.add(new SerieLectura(gal.preto.comun.Identificadores.novo(), suxeitoTipo,
                suxeito, periodo.getYear(), periodo.getMonthValue(), tipo, valores,
                new SerieLectura.Orixe.Importada(importacionId)));
            if (erros.size() >= 50) { break; }
        }
        return erros;
    }

    private String texto(byte[] contido) {
        return new String(contido, StandardCharsets.UTF_8).replace("\uFEFF", "");
    }
}
