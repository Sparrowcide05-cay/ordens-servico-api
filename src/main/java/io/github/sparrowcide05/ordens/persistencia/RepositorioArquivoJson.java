package io.github.sparrowcide05.ordens.persistencia;

import io.github.sparrowcide05.ordens.dominio.OrdemServico;
import io.github.sparrowcide05.ordens.json.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/**
 * Guarda as ordens em um arquivo JSON. Cada gravação escreve um arquivo temporário e o move
 * por cima do anterior, para que uma queda de energia não deixe o arquivo pela metade.
 */
public final class RepositorioArquivoJson extends RepositorioMemoria {

    private final Path arquivo;

    public RepositorioArquivoJson(Path arquivo) {
        this.arquivo = arquivo;
        carregar();
    }

    @SuppressWarnings("unchecked")
    private void carregar() {
        if (!Files.exists(arquivo)) return;
        try {
            Object dados = Json.ler(Files.readString(arquivo, StandardCharsets.UTF_8));
            for (Object o : (List<Object>) dados) {
                super.salvar(OrdemServico.deJson((Map<String, Object>) o));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("não foi possível ler " + arquivo, e);
        }
    }

    @Override
    public synchronized void salvar(OrdemServico os) {
        super.salvar(os);
        try {
            Path pasta = arquivo.toAbsolutePath().getParent();
            if (pasta != null) Files.createDirectories(pasta);
            Path temp = Files.createTempFile(pasta, "ordens", ".tmp");
            Files.writeString(temp, Json.escrever(ordens.values()), StandardCharsets.UTF_8);
            Files.move(temp, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("não foi possível gravar " + arquivo, e);
        }
    }
}
