package io.github.sparrowcide05.ordens.http;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Roteador simples: associa "MÉTODO /caminho/{parametro}" a um manipulador. */
public final class Roteador {

    @FunctionalInterface
    public interface Manipulador {
        Resposta tratar(Requisicao req);
    }

    /** Dados da requisição já separados: parâmetros do caminho, da query e corpo. */
    public record Requisicao(String metodo, Map<String, String> caminho, Map<String, String> query, String corpo) {
        public String parametro(String nome) {
            return caminho.get(nome);
        }

        public Optional<String> query(String nome) {
            return Optional.ofNullable(query.get(nome)).filter(v -> !v.isBlank());
        }
    }

    /** Resposta a enviar: código HTTP e corpo já serializado. */
    public record Resposta(int status, String tipoConteudo, byte[] corpo) {
        public static Resposta json(int status, String json) {
            return new Resposta(status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Resultado de procurar uma rota. */
    public sealed interface Busca {
        record Encontrada(Manipulador manipulador, Map<String, String> parametros) implements Busca {}

        record MetodoNaoPermitido(List<String> permitidos) implements Busca {}

        record NaoEncontrada() implements Busca {}
    }

    private record Rota(String metodo, String[] partes, Manipulador manipulador) {}

    private final List<Rota> rotas = new ArrayList<>();

    public Roteador rota(String metodo, String caminho, Manipulador m) {
        rotas.add(new Rota(metodo, dividir(caminho), m));
        return this;
    }

    public Busca encontrar(String metodo, String caminho) {
        String[] partes = dividir(caminho);
        List<String> outrosMetodos = new ArrayList<>();
        for (Rota r : rotas) {
            Map<String, String> params = casar(r.partes(), partes);
            if (params == null) continue;
            if (r.metodo().equalsIgnoreCase(metodo)) return new Busca.Encontrada(r.manipulador(), params);
            outrosMetodos.add(r.metodo());
        }
        return outrosMetodos.isEmpty() ? new Busca.NaoEncontrada() : new Busca.MetodoNaoPermitido(outrosMetodos);
    }

    private static Map<String, String> casar(String[] modelo, String[] real) {
        if (modelo.length != real.length) return null;
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < modelo.length; i++) {
            String m = modelo[i];
            if (m.startsWith("{") && m.endsWith("}")) {
                params.put(m.substring(1, m.length() - 1), decodificar(real[i]));
            } else if (!m.equals(real[i])) {
                return null;
            }
        }
        return params;
    }

    private static String[] dividir(String caminho) {
        String c = caminho == null ? "" : caminho.replaceAll("^/+|/+$", "");
        return c.isEmpty() ? new String[0] : c.split("/+");
    }

    /** Converte "a=1&b=texto%20livre" em um mapa. */
    public static Map<String, String> lerQuery(String query) {
        if (query == null || query.isEmpty()) return Collections.emptyMap();
        Map<String, String> m = new LinkedHashMap<>();
        for (String par : query.split("&")) {
            if (par.isEmpty()) continue;
            int i = par.indexOf('=');
            String chave = decodificar(i < 0 ? par : par.substring(0, i));
            String valor = i < 0 ? "" : decodificar(par.substring(i + 1));
            m.putIfAbsent(chave, valor);
        }
        return m;
    }

    private static String decodificar(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
