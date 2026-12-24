/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.Ports.PortShape;

import java.util.Locale;

/** Port order and shape depend on the material type. Wire colors depend on the source. */
public record PortGroup(Namespace id, String label, int sortOrder, PortShape shape) {

    private static final Namespace ITEM_TYPE = Namespace.ofMc("item");
    private static final Namespace FLUID_TYPE = Namespace.ofMc("fluid");
    private static final PortGroup ITEM = new PortGroup(new Namespace("cirrus", "item"), "Item", 100, PortShape.square);
    private static final PortGroup FLUID = new PortGroup(new Namespace("cirrus", "fluid"), "Fluid", 200, PortShape.circle);
    public static final PortGroup CATALYST = new PortGroup(new Namespace("cirrus", "catalyst"), "Catalyst", 400, PortShape.diamond);

    public static PortGroup of(StackKey resource) {
        Namespace type = resource.contentTypeId();
        if (ITEM_TYPE.equals(type)) return ITEM;
        if (FLUID_TYPE.equals(type)) return FLUID;
        if (ITEM.id.equals(type)) return new PortGroup(type, type.path(), 300, PortShape.square);
        if (FLUID.id.equals(type)) return new PortGroup(type, type.path(), 300, PortShape.circle);
        if (CATALYST.id.equals(type)) return new PortGroup(type, type.path(), 300, PortShape.diamond);
        return new PortGroup(type, type.path(), 300, extensionShape(type));
    }

    private static PortShape extensionShape(Namespace type) {
        String path = type.path().toLowerCase(Locale.ROOT);
        if (path.contains("chem") || path.contains("gas") || path.contains("slurry")) {
            return PortShape.hex;
        }
        if (path.contains("infuse") || path.contains("pigment") || path.contains("mana") || path.contains("aspect")) {
            return PortShape.triangle;
        }
        return Math.floorMod(type.toString().hashCode(), 2) == 0 ? PortShape.hex : PortShape.triangle;
    }
}
