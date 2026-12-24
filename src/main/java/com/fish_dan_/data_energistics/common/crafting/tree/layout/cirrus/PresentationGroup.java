package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import java.util.Locale;

public record PresentationGroup(Namespace id, String label, int sortOrder) {

    public String name() {
        return id.path().toUpperCase(Locale.ROOT);
    }

    public String displayText() {
        return label;
    }

    public boolean is(Namespace other) {
        return id.equals(other);
    }
}
