package io.github.sparrowcide05.ordens.dominio;

/** A operação é válida, mas não pode ser feita no estado atual da OS (HTTP 409). */
public class RegraNegocioException extends RuntimeException {
    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
