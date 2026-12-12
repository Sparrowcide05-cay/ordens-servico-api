package io.github.sparrowcide05.ordens.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.sparrowcide05.ordens.dominio.NaoEncontradaException;
import io.github.sparrowcide05.ordens.dominio.OrdemServicoService;
import io.github.sparrowcide05.ordens.dominio.OrdemServicoService.NovaOrdem;
import io.github.sparrowcide05.ordens.dominio.RegraNegocioException;
import io.github.sparrowcide05.ordens.dominio.StatusOS;
import io.github.sparrowcide05.ordens.dominio.ValidacaoException;
import io.github.sparrowcide05.ordens.http.Roteador.Busca;
import io.github.sparrowcide05.ordens.http.Roteador.Requisicao;
import io.github.sparrowcide05.ordens.http.Roteador.Resposta;
import io.github.sparrowcide05.ordens.json.Json;
import io.github.sparrowcide05.ordens.json.JsonInvalidoException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Servidor HTTP da API REST e do painel web, usando só o JDK. */
public final class ServidorApi {

    private static final Logger LOG = Logger.getLogger(ServidorApi.class.getName());
    private static final int CORPO_MAXIMO = 64 * 1024;

    private final OrdemServicoService servico;
    private final Roteador roteador = new Roteador();
    private HttpServer servidor;

    public ServidorApi(OrdemServicoService servico) {
        this.servico = servico;
        roteador
                .rota("GET", "/api/ordens", this::listar)
                .rota("POST", "/api/ordens", this::abrir)
                .rota("GET", "/api/ordens/{id}", req -> ok(servico.buscar(id(req))))
                .rota("PATCH", "/api/ordens/{id}/status", this::mudarStatus)
                .rota("PUT", "/api/ordens/{id}/orcamento", this::orcamento)
                .rota("GET", "/api/resumo", req -> ok(servico.resumo()))
                .rota("GET", "/api/saude", req -> ok(Map.of("status", "ok")))
                .rota("GET", "/", req -> estatico("index.html", "text/html; charset=utf-8"))
                .rota("GET", "/app.js", req -> estatico("app.js", "text/javascript; charset=utf-8"))
                .rota("GET", "/estilo.css", req -> estatico("estilo.css", "text/css; charset=utf-8"));
    }

    public ServidorApi iniciar(int porta) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(porta), 0);
        servidor.createContext("/", this::tratar);
        servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        servidor.start();
        return this;
    }

    public int porta() {
        return servidor.getAddress().getPort();
    }

    public void parar() {
        if (servidor != null) servidor.stop(0);
    }

    // ------------------------------------------------------------------ rotas

    private Resposta listar(Requisicao req) {
        return ok(servico.listar(req.query("status").map(StatusOS::de), req.query("q")));
    }

    private Resposta abrir(Requisicao req) {
        Map<String, Object> c = corpo(req);
        var os = servico.abrir(new NovaOrdem(
                texto(c, "cliente"), texto(c, "telefone"), texto(c, "tipo"), texto(c, "aparelho"), texto(c, "defeitoRelatado")));
        return Resposta.json(201, Json.escrever(os));
    }

    private Resposta mudarStatus(Requisicao req) {
        Map<String, Object> c = corpo(req);
        String status = texto(c, "status");
        if (status == null) throw new ValidacaoException("campo obrigatório: status");
        return ok(servico.mudarStatus(id(req), StatusOS.de(status), texto(c, "observacao")));
    }

    private Resposta orcamento(Requisicao req) {
        Map<String, Object> c = corpo(req);
        Object valor = c.get("valor");
        if (valor != null && !(valor instanceof BigDecimal)) throw new ValidacaoException("valor deve ser um número");
        return ok(servico.definirOrcamento(id(req), (BigDecimal) valor, texto(c, "diagnostico")));
    }

    // ------------------------------------------------------------------ infraestrutura

    private void tratar(HttpExchange troca) throws IOException {
        Resposta resposta;
        try {
            String metodo = troca.getRequestMethod();
            String caminho = troca.getRequestURI().getRawPath();
            resposta = switch (roteador.encontrar(metodo, caminho)) {
                case Busca.Encontrada e -> e.manipulador().tratar(new Requisicao(
                        metodo, e.parametros(), Roteador.lerQuery(troca.getRequestURI().getRawQuery()), lerCorpo(troca)));
                case Busca.MetodoNaoPermitido m -> {
                    troca.getResponseHeaders().set("Allow", String.join(", ", m.permitidos()));
                    yield erro(405, "método " + metodo + " não permitido aqui");
                }
                case Busca.NaoEncontrada n -> erro(404, "rota não encontrada: " + caminho);
            };
        } catch (ValidacaoException | JsonInvalidoException e) {
            resposta = erro(400, e.getMessage());
        } catch (NaoEncontradaException e) {
            resposta = erro(404, e.getMessage());
        } catch (RegraNegocioException e) {
            resposta = erro(409, e.getMessage());
        } catch (CorpoGrandeDemais e) {
            resposta = erro(413, "corpo da requisição maior que 64 KiB");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "erro inesperado", e);
            resposta = erro(500, "erro interno no servidor");
        }
        enviar(troca, resposta);
    }

    private static void enviar(HttpExchange troca, Resposta r) throws IOException {
        troca.getResponseHeaders().set("Content-Type", r.tipoConteudo());
        troca.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        troca.sendResponseHeaders(r.status(), r.corpo().length == 0 ? -1 : r.corpo().length);
        try (OutputStream out = troca.getResponseBody()) {
            out.write(r.corpo());
        }
    }

    private static final class CorpoGrandeDemais extends RuntimeException {}

    private static String lerCorpo(HttpExchange troca) throws IOException {
        try (InputStream in = troca.getRequestBody()) {
            byte[] dados = in.readNBytes(CORPO_MAXIMO + 1);
            if (dados.length > CORPO_MAXIMO) throw new CorpoGrandeDemais();
            return new String(dados, StandardCharsets.UTF_8);
        }
    }

    private static Map<String, Object> corpo(Requisicao req) {
        if (req.corpo() == null || req.corpo().isBlank()) throw new ValidacaoException("corpo JSON obrigatório");
        return Json.lerObjeto(req.corpo());
    }

    private static String texto(Map<String, Object> c, String campo) {
        Object v = c.get(campo);
        if (v == null) return null;
        if (v instanceof String s) return s;
        throw new ValidacaoException(campo + " deve ser texto");
    }

    private static long id(Requisicao req) {
        try {
            return Long.parseLong(req.parametro("id"));
        } catch (NumberFormatException e) {
            throw new ValidacaoException("id inválido: " + req.parametro("id"));
        }
    }

    private static Resposta ok(Object corpo) {
        return Resposta.json(200, Json.escrever(corpo));
    }

    private static Resposta erro(int status, String mensagem) {
        return Resposta.json(status, Json.escrever(Map.of("erro", mensagem, "status", status)));
    }

    private static Resposta estatico(String nome, String tipo) {
        try (InputStream in = ServidorApi.class.getResourceAsStream("/web/" + nome)) {
            if (in == null) return erro(404, "arquivo não encontrado: " + nome);
            return new Resposta(200, tipo, in.readAllBytes());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
