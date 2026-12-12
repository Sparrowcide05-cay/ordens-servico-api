package io.github.sparrowcide05.ordens.dominio;

public enum TipoAparelho {
    NOTEBOOK,
    DESKTOP,
    CELULAR,
    TABLET,
    OUTRO;

    public static TipoAparelho de(String texto) {
        if (texto == null || texto.isBlank()) return OUTRO;
        try {
            return valueOf(texto.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidacaoException("tipo de aparelho desconhecido: " + texto);
        }
    }
}
