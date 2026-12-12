package io.github.sparrowcide05.ordens.dominio;

/** A ordem de serviço pedida não existe (HTTP 404). */
public class NaoEncontradaException extends RuntimeException {
    public NaoEncontradaException(long id) {
        super("ordem de serviço " + id + " não encontrada");
    }
}
