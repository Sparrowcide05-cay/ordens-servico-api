package io.github.sparrowcide05.ordens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.sparrowcide05.ordens.dominio.NaoEncontradaException;
import io.github.sparrowcide05.ordens.dominio.OrdemServico;
import io.github.sparrowcide05.ordens.dominio.OrdemServicoService;
import io.github.sparrowcide05.ordens.dominio.OrdemServicoService.NovaOrdem;
import io.github.sparrowcide05.ordens.dominio.RegraNegocioException;
import io.github.sparrowcide05.ordens.dominio.StatusOS;
import io.github.sparrowcide05.ordens.dominio.TipoAparelho;
import io.github.sparrowcide05.ordens.dominio.ValidacaoException;
import io.github.sparrowcide05.ordens.persistencia.RepositorioArquivoJson;
import io.github.sparrowcide05.ordens.persistencia.RepositorioMemoria;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrdemServicoServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);

    private OrdemServicoService servico;

    @BeforeEach
    void preparar() {
        servico = new OrdemServicoService(new RepositorioMemoria(), RELOGIO);
    }

    private OrdemServico novaOs(String cliente, String aparelho) {
        return servico.abrir(new NovaOrdem(cliente, "(34) 99999-0000", "celular", aparelho, "Não liga"));
    }

    @Test
    void abreOsComStatusInicialEHistorico() {
        OrdemServico os = novaOs("  Maria  ", "Galaxy S23");
        assertEquals(1, os.id());
        assertEquals("Maria", os.cliente());
        assertEquals(TipoAparelho.CELULAR, os.tipo());
        assertEquals(StatusOS.ABERTA, os.status());
        assertEquals(1, os.historico().size());
        assertEquals(RELOGIO.instant(), os.criadaEm());
    }

    @Test
    void validaCamposObrigatoriosETelefone() {
        assertThrows(ValidacaoException.class, () -> servico.abrir(new NovaOrdem(" ", null, null, "PC", "x")));
        assertThrows(ValidacaoException.class, () -> servico.abrir(new NovaOrdem("Ana", null, null, "PC", null)));
        assertThrows(ValidacaoException.class, () -> servico.abrir(new NovaOrdem("Ana", "abc", null, "PC", "x")));
        assertThrows(ValidacaoException.class, () -> servico.abrir(new NovaOrdem("Ana", null, "geladeira", "PC", "x")));
        assertNull(servico.abrir(new NovaOrdem("Ana", "  ", null, "PC", "x")).telefone());
    }

    @Test
    void fluxoCompletoAteEntrega() {
        long id = novaOs("João", "Notebook Dell").id();
        servico.mudarStatus(id, StatusOS.EM_ANALISE, null);
        servico.definirOrcamento(id, new BigDecimal("350"), "Troca do conector de carga");
        servico.mudarStatus(id, StatusOS.AGUARDANDO_APROVACAO, null);
        servico.mudarStatus(id, StatusOS.EM_REPARO, "Cliente aprovou por telefone");
        servico.mudarStatus(id, StatusOS.PRONTA, null);
        OrdemServico os = servico.mudarStatus(id, StatusOS.ENTREGUE, null);

        assertEquals(StatusOS.ENTREGUE, os.status());
        assertEquals(new BigDecimal("350.00"), os.orcamento());
        assertEquals("Troca do conector de carga", os.diagnostico());
        assertEquals(6, os.historico().size());
        assertEquals("Cliente aprovou por telefone", os.historico().get(3).observacao());
    }

    @Test
    void naoEnviaParaAprovacaoSemOrcamento() {
        long id = novaOs("Ana", "iPhone").id();
        servico.mudarStatus(id, StatusOS.EM_ANALISE, null);
        RegraNegocioException e = assertThrows(RegraNegocioException.class,
                () -> servico.mudarStatus(id, StatusOS.AGUARDANDO_APROVACAO, null));
        assertTrue(e.getMessage().contains("orçamento"));
    }

    @Test
    void bloqueiaTransicaoInvalidaEOrcamentoDepoisDaAprovacao() {
        long id = novaOs("Ana", "iPhone").id();
        assertThrows(RegraNegocioException.class, () -> servico.mudarStatus(id, StatusOS.PRONTA, null));
        servico.mudarStatus(id, StatusOS.CANCELADA, "Cliente desistiu");
        assertThrows(RegraNegocioException.class, () -> servico.definirOrcamento(id, BigDecimal.TEN, null));
        assertThrows(RegraNegocioException.class, () -> servico.mudarStatus(id, StatusOS.EM_ANALISE, null));
    }

    @Test
    void validaValorDoOrcamento() {
        long id = novaOs("Ana", "iPhone").id();
        assertThrows(ValidacaoException.class, () -> servico.definirOrcamento(id, new BigDecimal("-1"), null));
        assertThrows(ValidacaoException.class, () -> servico.definirOrcamento(id, null, null));
        assertEquals(new BigDecimal("99.99"), servico.definirOrcamento(id, new BigDecimal("99.989"), null).orcamento());
    }

    @Test
    void buscaInexistenteDa404() {
        assertThrows(NaoEncontradaException.class, () -> servico.buscar(99));
    }

    @Test
    void listaComFiltrosMaisRecentesPrimeiro() {
        novaOs("Maria Souza", "Galaxy A54");
        long id2 = novaOs("Carlos", "Notebook Acer").id();
        novaOs("Maria Lima", "Moto G");
        servico.mudarStatus(id2, StatusOS.EM_ANALISE, null);

        assertEquals(3, servico.listar(Optional.empty(), Optional.empty()).getFirst().id());
        assertEquals(2, servico.listar(Optional.empty(), Optional.of("maria")).size());
        assertEquals(1, servico.listar(Optional.empty(), Optional.of("acer")).size());
        assertEquals(id2, servico.listar(Optional.of(StatusOS.EM_ANALISE), Optional.empty()).getFirst().id());
        assertEquals(1, servico.listar(Optional.empty(), Optional.of("3")).size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void resumoSomaValores() {
        long a = novaOs("A", "x").id();
        long b = novaOs("B", "y").id();
        novaOs("C", "z");
        servico.definirOrcamento(a, new BigDecimal("100"), null);
        servico.definirOrcamento(b, new BigDecimal("50.5"), null);
        for (StatusOS s : new StatusOS[] {StatusOS.EM_ANALISE, StatusOS.AGUARDANDO_APROVACAO, StatusOS.EM_REPARO,
                StatusOS.PRONTA, StatusOS.ENTREGUE}) {
            servico.mudarStatus(b, s, null);
        }

        Map<String, Object> r = servico.resumo();
        assertEquals(3, r.get("total"));
        assertEquals(new BigDecimal("100.00"), r.get("valorEmAndamento"));
        assertEquals(new BigDecimal("50.50"), r.get("valorEntregue"));
        assertEquals(Integer.valueOf(2), ((Map<StatusOS, Integer>) r.get("porStatus")).get(StatusOS.ABERTA));
    }

    @Test
    void arquivoJsonSobreviveAReinicio() throws IOException {
        Path pasta = Files.createTempDirectory("ordens-teste");
        Path arquivo = pasta.resolve("dados/ordens.json");
        var s1 = new OrdemServicoService(new RepositorioArquivoJson(arquivo), RELOGIO);
        long id = s1.abrir(new NovaOrdem("Bia \"Tech\"", null, "notebook", "Lenovo", "Tela azul\nao ligar")).id();
        s1.mudarStatus(id, StatusOS.EM_ANALISE, "Bancada 2");
        s1.definirOrcamento(id, new BigDecimal("420.00"), "SSD com setores defeituosos");

        var s2 = new OrdemServicoService(new RepositorioArquivoJson(arquivo), RELOGIO);
        OrdemServico os = s2.buscar(id);
        assertEquals("Bia \"Tech\"", os.cliente());
        assertEquals("Tela azul\nao ligar", os.defeitoRelatado());
        assertEquals(StatusOS.EM_ANALISE, os.status());
        assertEquals(new BigDecimal("420.00"), os.orcamento());
        assertEquals("Bancada 2", os.historico().getLast().observacao());
        assertEquals(id + 1, s2.abrir(new NovaOrdem("Novo", null, null, "PC", "x")).id(), "ids continuam de onde pararam");
    }
}
