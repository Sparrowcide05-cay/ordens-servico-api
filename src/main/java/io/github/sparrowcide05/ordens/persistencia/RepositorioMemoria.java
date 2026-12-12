package io.github.sparrowcide05.ordens.persistencia;

import io.github.sparrowcide05.ordens.dominio.OrdemServico;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Guarda as ordens só na memória. Útil em testes e demonstrações. */
public class RepositorioMemoria implements Repositorio {

    protected final Map<Long, OrdemServico> ordens = new TreeMap<>();
    private long ultimoId;

    @Override
    public synchronized long proximoId() {
        return ++ultimoId;
    }

    @Override
    public synchronized void salvar(OrdemServico os) {
        ordens.put(os.id(), os);
        ultimoId = Math.max(ultimoId, os.id());
    }

    @Override
    public synchronized Optional<OrdemServico> buscar(long id) {
        return Optional.ofNullable(ordens.get(id));
    }

    @Override
    public synchronized Collection<OrdemServico> todas() {
        return List.copyOf(ordens.values());
    }
}
