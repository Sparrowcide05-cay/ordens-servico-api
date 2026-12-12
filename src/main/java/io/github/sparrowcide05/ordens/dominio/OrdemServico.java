package io.github.sparrowcide05.ordens.dominio;

import io.github.sparrowcide05.ordens.json.ParaJson;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Uma ordem de serviço da assistência técnica: cliente, aparelho, defeito, orçamento e etapas. */
public final class OrdemServico implements ParaJson {

    private final long id;
    private final String cliente;
    private final String telefone;
    private final TipoAparelho tipo;
    private final String aparelho;
    private final String defeitoRelatado;
    private final Instant criadaEm;
    private final List<MudancaStatus> historico;
    private BigDecimal orcamento;
    private String diagnostico;

    public OrdemServico(
            long id,
            String cliente,
            String telefone,
            TipoAparelho tipo,
            String aparelho,
            String defeitoRelatado,
            Instant criadaEm,
            List<MudancaStatus> historico,
            BigDecimal orcamento,
            String diagnostico) {
        this.id = id;
        this.cliente = cliente;
        this.telefone = telefone;
        this.tipo = tipo;
        this.aparelho = aparelho;
        this.defeitoRelatado = defeitoRelatado;
        this.criadaEm = criadaEm;
        this.historico = new ArrayList<>(historico);
        this.orcamento = orcamento;
        this.diagnostico = diagnostico;
        if (this.historico.isEmpty()) {
            this.historico.add(new MudancaStatus(StatusOS.ABERTA, criadaEm, "OS aberta"));
        }
    }

    public long id() { return id; }
    public String cliente() { return cliente; }
    public String telefone() { return telefone; }
    public TipoAparelho tipo() { return tipo; }
    public String aparelho() { return aparelho; }
    public String defeitoRelatado() { return defeitoRelatado; }
    public Instant criadaEm() { return criadaEm; }
    public BigDecimal orcamento() { return orcamento; }
    public String diagnostico() { return diagnostico; }
    public List<MudancaStatus> historico() { return Collections.unmodifiableList(historico); }

    public StatusOS status() {
        return historico.getLast().status();
    }

    /** Muda de etapa respeitando o fluxo de {@link StatusOS}. */
    void mudarStatus(StatusOS destino, Instant quando, String observacao) {
        StatusOS atual = status();
        if (!atual.podeIrPara(destino)) {
            throw new RegraNegocioException(
                    "não é possível passar de " + atual + " para " + destino + "; permitidos: " + atual.proximos());
        }
        if (destino == StatusOS.AGUARDANDO_APROVACAO && orcamento == null) {
            throw new RegraNegocioException("informe o orçamento antes de enviar para aprovação");
        }
        historico.add(new MudancaStatus(destino, quando, observacao));
    }

    void definirOrcamento(BigDecimal valor, String diagnostico) {
        StatusOS s = status();
        if (s != StatusOS.ABERTA && s != StatusOS.EM_ANALISE && s != StatusOS.AGUARDANDO_APROVACAO) {
            throw new RegraNegocioException("o orçamento só pode ser alterado até a aprovação (status atual: " + s + ")");
        }
        this.orcamento = valor;
        if (diagnostico != null && !diagnostico.isBlank()) this.diagnostico = diagnostico.trim();
    }

    @Override
    public Object paraJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("cliente", cliente);
        m.put("telefone", telefone);
        m.put("tipo", tipo);
        m.put("aparelho", aparelho);
        m.put("defeitoRelatado", defeitoRelatado);
        m.put("diagnostico", diagnostico);
        m.put("orcamento", orcamento);
        m.put("status", status());
        m.put("statusDescricao", status().descricao());
        m.put("proximosStatus", status().proximos());
        m.put("criadaEm", criadaEm.toString());
        m.put("historico", historico);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static OrdemServico deJson(Map<String, Object> m) {
        List<MudancaStatus> hist = new ArrayList<>();
        for (Object o : (List<Object>) m.get("historico")) {
            hist.add(MudancaStatus.deJson((Map<String, Object>) o));
        }
        return new OrdemServico(
                ((BigDecimal) m.get("id")).longValueExact(),
                (String) m.get("cliente"),
                (String) m.get("telefone"),
                TipoAparelho.de((String) m.get("tipo")),
                (String) m.get("aparelho"),
                (String) m.get("defeitoRelatado"),
                Instant.parse((String) m.get("criadaEm")),
                hist,
                (BigDecimal) m.get("orcamento"),
                (String) m.get("diagnostico"));
    }
}
