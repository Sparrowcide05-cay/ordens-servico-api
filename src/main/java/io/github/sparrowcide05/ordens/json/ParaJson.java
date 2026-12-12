package io.github.sparrowcide05.ordens.json;

/** Objetos que sabem se converter em uma estrutura serializável por {@link Json}. */
public interface ParaJson {
    Object paraJson();
}
