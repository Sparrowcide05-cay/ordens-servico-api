package io.github.sparrowcide05.ordens.json;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leitor e escritor de JSON mínimo, sem dependências externas.
 *
 * <p>Objetos viram {@link LinkedHashMap}, listas viram {@link ArrayList}, números viram
 * {@link BigDecimal} (sem perda de precisão em valores em reais), e os demais valores viram
 * {@link String}, {@link Boolean} ou {@code null}.
 */
public final class Json {

    private Json() {}

    // ------------------------------------------------------------------ escrita

    public static String escrever(Object valor) {
        StringBuilder sb = new StringBuilder();
        escrever(valor, sb);
        return sb.toString();
    }

    private static void escrever(Object v, StringBuilder sb) {
        switch (v) {
            case null -> sb.append("null");
            case String s -> escreverTexto(s, sb);
            case Boolean b -> sb.append(b);
            case BigDecimal d -> sb.append(d.toPlainString());
            case Number n -> sb.append(n);
            case Enum<?> e -> escreverTexto(e.name(), sb);
            case Map<?, ?> m -> {
                sb.append('{');
                Iterator<? extends Map.Entry<?, ?>> it = m.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<?, ?> e = it.next();
                    escreverTexto(String.valueOf(e.getKey()), sb);
                    sb.append(':');
                    escrever(e.getValue(), sb);
                    if (it.hasNext()) sb.append(',');
                }
                sb.append('}');
            }
            case Iterable<?> lista -> {
                sb.append('[');
                Iterator<?> it = lista.iterator();
                while (it.hasNext()) {
                    escrever(it.next(), sb);
                    if (it.hasNext()) sb.append(',');
                }
                sb.append(']');
            }
            case ParaJson p -> escrever(p.paraJson(), sb);
            default -> escreverTexto(v.toString(), sb);
        }
    }

    private static void escreverTexto(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------------ leitura

    public static Object ler(String texto) {
        Leitor l = new Leitor(texto);
        l.pularEspacos();
        Object v = l.valor();
        l.pularEspacos();
        if (!l.fim()) throw l.erro("conteúdo extra depois do JSON");
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> lerObjeto(String texto) {
        Object v = ler(texto);
        if (!(v instanceof Map)) throw new JsonInvalidoException("era esperado um objeto JSON");
        return (Map<String, Object>) v;
    }

    private static final class Leitor {
        private final String s;
        private int pos;

        Leitor(String s) {
            this.s = s == null ? "" : s;
        }

        boolean fim() {
            return pos >= s.length();
        }

        JsonInvalidoException erro(String msg) {
            return new JsonInvalidoException(msg + " (posição " + pos + ")");
        }

        void pularEspacos() {
            while (!fim() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        char atual() {
            if (fim()) throw erro("fim inesperado");
            return s.charAt(pos);
        }

        void esperar(char c) {
            if (atual() != c) throw erro("esperado '" + c + "'");
            pos++;
        }

        Object valor() {
            char c = atual();
            return switch (c) {
                case '{' -> objeto();
                case '[' -> lista();
                case '"' -> texto();
                case 't' -> palavra("true", Boolean.TRUE);
                case 'f' -> palavra("false", Boolean.FALSE);
                case 'n' -> palavra("null", null);
                default -> {
                    if (c == '-' || Character.isDigit(c)) yield numero();
                    throw erro("caractere inesperado '" + c + "'");
                }
            };
        }

        Object palavra(String p, Object resultado) {
            if (!s.startsWith(p, pos)) throw erro("esperado " + p);
            pos += p.length();
            return resultado;
        }

        Map<String, Object> objeto() {
            esperar('{');
            Map<String, Object> m = new LinkedHashMap<>();
            pularEspacos();
            if (atual() == '}') {
                pos++;
                return m;
            }
            while (true) {
                pularEspacos();
                String chave = texto();
                pularEspacos();
                esperar(':');
                pularEspacos();
                m.put(chave, valor());
                pularEspacos();
                if (atual() == ',') {
                    pos++;
                } else {
                    esperar('}');
                    return m;
                }
            }
        }

        List<Object> lista() {
            esperar('[');
            List<Object> l = new ArrayList<>();
            pularEspacos();
            if (atual() == ']') {
                pos++;
                return l;
            }
            while (true) {
                pularEspacos();
                l.add(valor());
                pularEspacos();
                if (atual() == ',') {
                    pos++;
                } else {
                    esperar(']');
                    return l;
                }
            }
        }

        String texto() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = atual();
                pos++;
                if (c == '"') return sb.toString();
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                char e = atual();
                pos++;
                switch (e) {
                    case '"', '\\', '/' -> sb.append(e);
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        if (pos + 4 > s.length()) throw erro("escape \\u incompleto");
                        try {
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw erro("escape \\u inválido");
                        }
                        pos += 4;
                    }
                    default -> throw erro("escape inválido \\" + e);
                }
            }
        }

        BigDecimal numero() {
            int inicio = pos;
            if (atual() == '-') pos++;
            while (!fim() && "0123456789.eE+-".indexOf(s.charAt(pos)) >= 0) pos++;
            try {
                return new BigDecimal(s.substring(inicio, pos));
            } catch (NumberFormatException ex) {
                throw erro("número inválido");
            }
        }
    }
}
