package io.github.sparrowcide05.ordens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.sparrowcide05.ordens.dominio.OrdemServicoService;
import io.github.sparrowcide05.ordens.http.ServidorApi;
import io.github.sparrowcide05.ordens.json.Json;
import io.github.sparrowcide05.ordens.persistencia.RepositorioMemoria;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Testes de ponta a ponta: sobe o servidor numa porta livre e faz requisições HTTP reais. */
class ServidorApiTest {

    private final HttpClient cliente = HttpClient.newHttpClient();
    private ServidorApi servidor;
    private String base;

    @BeforeEach
    void subir() throws IOException {
        servidor = new ServidorApi(new OrdemServicoService(new RepositorioMemoria(), Clock.systemUTC())).iniciar(0);
        base = "http://localhost:" + servidor.porta();
    }

    @AfterEach
    void derrubar() {
        servidor.parar();
    }

    private HttpResponse<String> chamar(String metodo, String caminho, String corpo) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(base + caminho))
                .header("Content-Type", "application/json")
                .method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(corpo))
                .build();
        return cliente.send(req, HttpResponse.BodyHandlers.ofString());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objeto(HttpResponse<String> r) {
        return (Map<String, Object>) Json.ler(r.body());
    }

    @Test
    void criaConsultaEAvancaUmaOs() throws Exception {
        var criada = chamar("POST", "/api/ordens",
                "{\"cliente\":\"Maria\",\"tipo\":\"CELULAR\",\"aparelho\":\"Galaxy S23\",\"defeitoRelatado\":\"Tela trincada\"}");
        assertEquals(201, criada.statusCode());
        assertTrue(criada.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        String id = objeto(criada).get("id").toString();

        assertEquals(200, chamar("PATCH", "/api/ordens/" + id + "/status", "{\"status\":\"EM_ANALISE\"}").statusCode());
        var orc = chamar("PUT", "/api/ordens/" + id + "/orcamento", "{\"valor\":890.5,\"diagnostico\":\"Troca de tela\"}");
        assertEquals(200, orc.statusCode());
        assertEquals(new BigDecimal("890.50"), objeto(orc).get("orcamento"));

        var os = objeto(chamar("GET", "/api/ordens/" + id, null));
        assertEquals("EM_ANALISE", os.get("status"));
        assertEquals(List.of("AGUARDANDO_APROVACAO", "CANCELADA"), os.get("proximosStatus"));
    }

    @Test
    void listaFiltraPorStatusEBusca() throws Exception {
        chamar("POST", "/api/ordens", "{\"cliente\":\"José Araújo\",\"aparelho\":\"PC Gamer\",\"defeitoRelatado\":\"x\"}");
        chamar("POST", "/api/ordens", "{\"cliente\":\"Ana\",\"aparelho\":\"Moto G\",\"defeitoRelatado\":\"y\"}");

        assertEquals(2, ((List<?>) Json.ler(chamar("GET", "/api/ordens", null).body())).size());
        assertEquals(1, ((List<?>) Json.ler(chamar("GET", "/api/ordens?q=ara%C3%BAjo", null).body())).size());
        assertEquals(0, ((List<?>) Json.ler(chamar("GET", "/api/ordens?status=PRONTA", null).body())).size());
    }

    @Test
    void errosViramCodigosHttpComMensagem() throws Exception {
        assertEquals(400, chamar("POST", "/api/ordens", "{\"cliente\":\"\"}").statusCode());
        assertEquals(400, chamar("POST", "/api/ordens", "isto não é json").statusCode());
        assertEquals(400, chamar("GET", "/api/ordens?status=QUEBRADO", null).statusCode());
        assertEquals(400, chamar("GET", "/api/ordens/abc", null).statusCode());
        assertEquals(404, chamar("GET", "/api/ordens/999", null).statusCode());
        assertEquals(404, chamar("GET", "/api/nada", null).statusCode());
        assertEquals(405, chamar("DELETE", "/api/ordens", null).statusCode());

        chamar("POST", "/api/ordens", "{\"cliente\":\"A\",\"aparelho\":\"B\",\"defeitoRelatado\":\"C\"}");
        var conflito = chamar("PATCH", "/api/ordens/1/status", "{\"status\":\"ENTREGUE\"}");
        assertEquals(409, conflito.statusCode());
        assertTrue(objeto(conflito).get("erro").toString().contains("ABERTA"));
    }

    @Test
    void recusaCorpoGrandeDemais() throws Exception {
        String enorme = "{\"cliente\":\"" + "a".repeat(70_000) + "\"}";
        assertEquals(413, chamar("POST", "/api/ordens", enorme).statusCode());
    }

    @Test
    void servePainelWebEResumo() throws Exception {
        var pagina = chamar("GET", "/", null);
        assertEquals(200, pagina.statusCode());
        assertTrue(pagina.body().contains("Ordens de Serviço"));
        assertEquals(200, chamar("GET", "/app.js", null).statusCode());
        assertEquals(BigDecimal.ZERO, objeto(chamar("GET", "/api/resumo", null)).get("total"));
    }
}
