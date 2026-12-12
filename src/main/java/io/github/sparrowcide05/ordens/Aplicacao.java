package io.github.sparrowcide05.ordens;

import io.github.sparrowcide05.ordens.dominio.OrdemServicoService;
import io.github.sparrowcide05.ordens.http.ServidorApi;
import io.github.sparrowcide05.ordens.persistencia.RepositorioArquivoJson;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;

/**
 * Ponto de entrada. Configuração por variáveis de ambiente:
 *
 * <ul>
 *   <li>{@code PORTA}: porta HTTP (padrão 8080)
 *   <li>{@code ARQUIVO_DADOS}: arquivo onde as ordens são gravadas (padrão {@code dados/ordens.json})
 * </ul>
 */
public final class Aplicacao {

    private Aplicacao() {}

    public static void main(String[] args) throws IOException {
        int porta = Integer.parseInt(System.getenv().getOrDefault("PORTA", "8080"));
        Path dados = Path.of(System.getenv().getOrDefault("ARQUIVO_DADOS", "dados/ordens.json"));

        var servico = new OrdemServicoService(new RepositorioArquivoJson(dados), Clock.systemUTC());
        var servidor = new ServidorApi(servico).iniciar(porta);
        Runtime.getRuntime().addShutdownHook(new Thread(servidor::parar));

        System.out.printf("Ordens de Serviço rodando em http://localhost:%d (dados em %s)%n",
                servidor.porta(), dados.toAbsolutePath());
    }
}
