package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

/** Only the native factory color engine consumes the supplied palette. */
public record CirrusPalette(CirrusFactoryPalette factory) {

    public static final CirrusPalette LIGHT = new CirrusPalette(CirrusFactoryPalette.cyanotypePaper);
}
