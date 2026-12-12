package io.github.sparrowcide05.ordens.persistencia;

import io.github.sparrowcide05.ordens.dominio.OrdemServico;
import java.util.Collection;
import java.util.Optional;

/** Onde as ordens de serviço ficam guardadas. */
public interface Repositorio {
    long proximoId();

    void salvar(OrdemServico os);

    Optional<OrdemServico> buscar(long id);

    Collection<OrdemServico> todas();
}
