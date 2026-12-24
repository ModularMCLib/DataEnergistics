package com.fish_dan_.data_energistics.client.crafting.tree.render;

/** Colors shared by the tree window, graph and PNG export, taken from the existing Trinity UI. */
public final class CraftingPlanGraphPalette {

    // Trinity home/status-panel borders and CPU-entry surfaces.
    public static final int CANVAS = CraftingPlanSkin.CANVAS;
    public static final int GRID = 0x10696D88;
    public static final int GRID_ACCENT = 0x20696D88;

    // Trinity UI text and information accents; progression textures provide semantic state colors.
    public static final int TEXT = 0xFF343548;
    public static final int MUTED_TEXT = 0xFF555568;
    public static final int ACCENT = 0xFF246082;
    public static final int OUTPUT = 0xFF346A52;
    public static final int LOOP = 0xFF6A4689;
    public static final int LOOP_HEADER = 0xFFE3D8ED;
    public static final int LOOP_BORDER = 0xFF705A90;
    public static final int RETURN_PORT = 0xFF845426;
    public static final int DIAGNOSTIC = 0xFF725A67;
    public static final int MISSING = 0xFFB01F1F;

    private CraftingPlanGraphPalette() {}
}
