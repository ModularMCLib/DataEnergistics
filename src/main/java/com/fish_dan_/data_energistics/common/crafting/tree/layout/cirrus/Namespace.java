package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

/** Namespaced grouping key; no CloudLib or Minecraft runtime dependency. */
public record Namespace(String namespace, String path) {

    public static Namespace ofMc(String path) {
        return new Namespace("minecraft", path);
    }

    public static Namespace parse(String text) {
        int k = text.indexOf(':');
        return k < 0 ? new Namespace("data_energistics", text) : new Namespace(text.substring(0, k), text.substring(k + 1));
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
