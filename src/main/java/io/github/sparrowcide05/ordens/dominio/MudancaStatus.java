package io.github.sparrowcide05.ordens.dominio;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import io.github.sparrowcide05.ordens.json.ParaJson;

/** Um registro do histórico: quando a OS mudou de etapa e por quê. */
public record MudancaStatus(StatusOS status, Instant quando, String observacao) implements ParaJson {

    @Override
    public Object paraJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("descricao", status.descricao());
        m.put("quando", quando.toString());
        m.put("observacao", observacao);
        return m;
    }

    public static MudancaStatus deJson(Map<String, Object> m) {
        return new MudancaStatus(
                StatusOS.de((String) m.get("status")),
                Instant.parse((String) m.get("quando")),
                (String) m.get("observacao"));
    }
}
