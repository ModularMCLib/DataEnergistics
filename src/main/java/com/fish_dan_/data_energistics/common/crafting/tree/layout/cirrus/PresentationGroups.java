package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

public final class PresentationGroups {

    private PresentationGroups() {}

    public static final Namespace itemId = new Namespace("cirrus", "item"), fluidId = new Namespace("cirrus", "fluid"),
            catalystId = new Namespace("cirrus", "catalyst");
    public static final PresentationGroup item = new PresentationGroup(itemId, "Item", 100),
            fluid = new PresentationGroup(fluidId, "Fluid", 200), catalyst = new PresentationGroup(catalystId, "Catalyst", 400);

    public static PresentationGroup extension(Namespace type) {
        return new PresentationGroup(type, type.path(), 300);
    }
}
