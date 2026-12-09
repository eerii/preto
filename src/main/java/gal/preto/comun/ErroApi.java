package gal.preto.comun;

public class ErroApi extends RuntimeException {

    private final ErroDominio erro;

    public ErroApi(ErroDominio erro) {
        super(erro.detail());
        this.erro = erro;
    }

    public ErroDominio erro() { return erro; }
}
