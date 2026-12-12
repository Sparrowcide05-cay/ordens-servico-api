package io.github.sparrowcide05.ordens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.sparrowcide05.ordens.dominio.StatusOS;
import io.github.sparrowcide05.ordens.dominio.ValidacaoException;
import org.junit.jupiter.api.Test;

class StatusOSTest {

    @Test
    void fluxoNormalDeReparo() {
        assertTrue(StatusOS.ABERTA.podeIrPara(StatusOS.EM_ANALISE));
        assertTrue(StatusOS.EM_ANALISE.podeIrPara(StatusOS.AGUARDANDO_APROVACAO));
        assertTrue(StatusOS.AGUARDANDO_APROVACAO.podeIrPara(StatusOS.EM_REPARO));
        assertTrue(StatusOS.EM_REPARO.podeIrPara(StatusOS.PRONTA));
        assertTrue(StatusOS.PRONTA.podeIrPara(StatusOS.ENTREGUE));
    }

    @Test
    void naoPulaEtapas() {
        assertFalse(StatusOS.ABERTA.podeIrPara(StatusOS.PRONTA));
        assertFalse(StatusOS.EM_ANALISE.podeIrPara(StatusOS.EM_REPARO));
    }

    @Test
    void etapasFinaisNaoTemSaida() {
        for (StatusOS s : StatusOS.values()) {
            assertEquals(s.finalizada(), s.proximos().isEmpty(), s.name());
        }
    }

    @Test
    void qualquerEtapaAtivaPodeSerCancelada() {
        for (StatusOS s : StatusOS.values()) {
            if (!s.finalizada()) assertTrue(s.podeIrPara(StatusOS.CANCELADA), s.name());
        }
    }

    @Test
    void converteTextoIgnorandoCaixa() {
        assertEquals(StatusOS.EM_REPARO, StatusOS.de(" em_reparo "));
        assertThrows(ValidacaoException.class, () -> StatusOS.de("consertado"));
    }
}
