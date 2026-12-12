package io.github.sparrowcide05.ordens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.sparrowcide05.ordens.json.Json;
import io.github.sparrowcide05.ordens.json.JsonInvalidoException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

    @Test
    void escreveEstruturasAninhadas() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", "Ana \"da\" Silva");
        m.put("valor", new BigDecimal("199.90"));
        m.put("itens", List.of(1, true));
        m.put("nada", null);
        assertEquals("{\"nome\":\"Ana \\\"da\\\" Silva\",\"valor\":199.90,\"itens\":[1,true],\"nada\":null}",
                Json.escrever(m));
    }

    @Test
    void leTextoComAcentosEEscapes() {
        Map<String, Object> m = Json.lerObjeto("{ \"a\": \"Ol\\u00e1\\nmundo\", \"b\": [1.5, -2, null], \"c\": false }");
        assertEquals("Olá\nmundo", m.get("a"));
        assertEquals(Arrays.asList(new BigDecimal("1.5"), new BigDecimal("-2"), null), m.get("b"));
        assertEquals(Boolean.FALSE, m.get("c"));
    }

    @Test
    void idaEVoltaPreservaDados() {
        String original = "{\"x\":[{\"y\":\"z\"},{}],\"n\":0.1}";
        assertEquals(original, Json.escrever(Json.ler(original)));
    }

    @Test
    void rejeitaJsonInvalido() {
        assertThrows(JsonInvalidoException.class, () -> Json.ler("{\"a\":}"));
        assertThrows(JsonInvalidoException.class, () -> Json.ler("[1,2"));
        assertThrows(JsonInvalidoException.class, () -> Json.ler("{} extra"));
        assertThrows(JsonInvalidoException.class, () -> Json.lerObjeto("[1]"));
    }

    @Test
    void nullViraNull() {
        assertNull(Json.ler(" null "));
    }
}
