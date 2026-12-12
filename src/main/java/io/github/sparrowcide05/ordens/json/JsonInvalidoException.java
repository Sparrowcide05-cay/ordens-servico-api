package io.github.sparrowcide05.ordens.json;

/** Lançada quando o texto recebido não é um JSON válido. */
public class JsonInvalidoException extends RuntimeException {
    public JsonInvalidoException(String mensagem) {
        super("JSON inválido: " + mensagem);
    }
}
