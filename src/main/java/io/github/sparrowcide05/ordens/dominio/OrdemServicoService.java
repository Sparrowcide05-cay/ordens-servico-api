package io.github.sparrowcide05.ordens.dominio;

import io.github.sparrowcide05.ordens.persistencia.Repositorio;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Regras de negócio das ordens de serviço. Thread-safe: as operações são sincronizadas. */
public class OrdemServicoService {

    private static final Pattern TELEFONE = Pattern.compile("^[0-9()+\\-\\s]{8,20}$");
    private static final BigDecimal ORCAMENTO_MAXIMO = new BigDecimal("100000");

    private final Repositorio repositorio;
    private final Clock relogio;

    public OrdemServicoService(Repositorio repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    /** Dados para abrir uma OS, já vindos do corpo da requisição. */
    public record NovaOrdem(String cliente, String telefone, String tipo, String aparelho, String defeitoRelatado) {}

    public synchronized OrdemServico abrir(NovaOrdem n) {
        String cliente = obrigatorio(n.cliente(), "cliente", 100);
        String aparelho = obrigatorio(n.aparelho(), "aparelho", 100);
        String defeito = obrigatorio(n.defeitoRelatado(), "defeitoRelatado", 1000);
        String telefone = n.telefone() == null ? null : n.telefone().trim();
        if (telefone != null && !telefone.isEmpty() && !TELEFONE.matcher(telefone).matches()) {
            throw new ValidacaoException("telefone inválido: " + telefone);
        }
        OrdemServico os = new OrdemServico(
                repositorio.proximoId(),
                cliente,
                telefone == null || telefone.isEmpty() ? null : telefone,
                TipoAparelho.de(n.tipo()),
                aparelho,
                defeito,
                relogio.instant(),
                List.of(),
                null,
                null);
        repositorio.salvar(os);
        return os;
    }

    public synchronized OrdemServico buscar(long id) {
        return repositorio.buscar(id).orElseThrow(() -> new NaoEncontradaException(id));
    }

    /** Lista as OS, mais recentes primeiro, com filtros opcionais de status e de texto. */
    public synchronized List<OrdemServico> listar(Optional<StatusOS> status, Optional<String> busca) {
        String termo = busca.map(t -> t.trim().toLowerCase(Locale.ROOT)).filter(t -> !t.isEmpty()).orElse(null);
        return repositorio.todas().stream()
                .filter(os -> status.isEmpty() || os.status() == status.get())
                .filter(os -> termo == null
                        || os.cliente().toLowerCase(Locale.ROOT).contains(termo)
                        || os.aparelho().toLowerCase(Locale.ROOT).contains(termo)
                        || String.valueOf(os.id()).equals(termo))
                .sorted(Comparator.comparingLong(OrdemServico::id).reversed())
                .toList();
    }

    public synchronized OrdemServico mudarStatus(long id, StatusOS destino, String observacao) {
        OrdemServico os = buscar(id);
        String obs = observacao == null || observacao.isBlank() ? null : observacao.trim();
        os.mudarStatus(destino, relogio.instant(), obs);
        repositorio.salvar(os);
        return os;
    }

    public synchronized OrdemServico definirOrcamento(long id, BigDecimal valor, String diagnostico) {
        if (valor == null) throw new ValidacaoException("campo obrigatório: valor");
        if (valor.signum() < 0 || valor.compareTo(ORCAMENTO_MAXIMO) > 0) {
            throw new ValidacaoException("valor do orçamento fora do intervalo permitido (0 a 100000)");
        }
        OrdemServico os = buscar(id);
        os.definirOrcamento(valor.setScale(2, RoundingMode.HALF_UP), diagnostico);
        repositorio.salvar(os);
        return os;
    }

    /** Números para o painel: quantidade por status e valores em aberto e entregues. */
    public synchronized Map<String, Object> resumo() {
        Map<StatusOS, Integer> porStatus = new EnumMap<>(StatusOS.class);
        for (StatusOS s : StatusOS.values()) porStatus.put(s, 0);
        BigDecimal emAndamento = BigDecimal.ZERO;
        BigDecimal entregue = BigDecimal.ZERO;
        for (OrdemServico os : repositorio.todas()) {
            porStatus.merge(os.status(), 1, Integer::sum);
            BigDecimal v = os.orcamento() == null ? BigDecimal.ZERO : os.orcamento();
            if (os.status() == StatusOS.ENTREGUE) entregue = entregue.add(v);
            else if (!os.status().finalizada()) emAndamento = emAndamento.add(v);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("total", repositorio.todas().size());
        r.put("porStatus", porStatus);
        r.put("valorEmAndamento", emAndamento.setScale(2, RoundingMode.HALF_UP));
        r.put("valorEntregue", entregue.setScale(2, RoundingMode.HALF_UP));
        return r;
    }

    private static String obrigatorio(String valor, String campo, int max) {
        if (valor == null || valor.isBlank()) throw new ValidacaoException("campo obrigatório: " + campo);
        String v = valor.trim();
        if (v.length() > max) throw new ValidacaoException(campo + " deve ter no máximo " + max + " caracteres");
        return v;
    }
}
