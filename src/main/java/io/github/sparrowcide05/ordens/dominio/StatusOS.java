package io.github.sparrowcide05.ordens.dominio;

import java.util.EnumSet;
import java.util.Set;

/**
 * Etapas de uma ordem de serviço e as transições permitidas entre elas.
 *
 * <pre>
 * ABERTA → EM_ANALISE → AGUARDANDO_APROVACAO → EM_REPARO → PRONTA → ENTREGUE
 *                              │                    ↑
 *                              └→ AGUARDANDO_PECA ──┘
 * Qualquer etapa antes de ENTREGUE pode ir para CANCELADA.
 * </pre>
 */
public enum StatusOS {
    ABERTA("Aberta"),
    EM_ANALISE("Em análise"),
    AGUARDANDO_APROVACAO("Aguardando aprovação do orçamento"),
    AGUARDANDO_PECA("Aguardando peça"),
    EM_REPARO("Em reparo"),
    PRONTA("Pronta para retirada"),
    ENTREGUE("Entregue"),
    CANCELADA("Cancelada");

    private final String descricao;

    StatusOS(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }

    public boolean finalizada() {
        return this == ENTREGUE || this == CANCELADA;
    }

    public Set<StatusOS> proximos() {
        return switch (this) {
            case ABERTA -> EnumSet.of(EM_ANALISE, CANCELADA);
            case EM_ANALISE -> EnumSet.of(AGUARDANDO_APROVACAO, CANCELADA);
            case AGUARDANDO_APROVACAO -> EnumSet.of(EM_REPARO, AGUARDANDO_PECA, CANCELADA);
            case AGUARDANDO_PECA -> EnumSet.of(EM_REPARO, CANCELADA);
            case EM_REPARO -> EnumSet.of(PRONTA, AGUARDANDO_PECA, CANCELADA);
            case PRONTA -> EnumSet.of(ENTREGUE, CANCELADA);
            case ENTREGUE, CANCELADA -> EnumSet.noneOf(StatusOS.class);
        };
    }

    public boolean podeIrPara(StatusOS destino) {
        return proximos().contains(destino);
    }

    public static StatusOS de(String texto) {
        try {
            return valueOf(texto.trim().toUpperCase());
        } catch (RuntimeException e) {
            throw new ValidacaoException("status desconhecido: " + texto);
        }
    }
}
