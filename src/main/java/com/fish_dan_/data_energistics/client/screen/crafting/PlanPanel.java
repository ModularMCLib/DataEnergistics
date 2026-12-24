package com.fish_dan_.data_energistics.client.screen.crafting;

/**
 * Horizontal process overview above a full-width virtual relation matrix.
 * Narrow or short windows switch between graph and matrix instead of crushing either.
 */
public record PlanPanel(int width, int height) {

    public static PlanPanel forScreen(int screenWidth, int screenHeight) {
        // Leave room for recipe-viewer controls, including the search field below the panel.
        int width = Math.clamp(Math.round(screenWidth * .56F), 288, 512);
        int height = Math.clamp(Math.round(screenHeight * .56F), 180, 320);
        return new PlanPanel(Math.clamp(screenWidth - 24, 1, width),
                Math.clamp(screenHeight - 60, 1, height));
    }

    public boolean split() {
        return width >= 480 && height >= 300;
    }

    public boolean help() {
        return height >= 300 && width >= 460;
    }

    public Body body(boolean open, boolean detail) {
        int w = Math.max(1, width - 10), h = Math.max(1, height - 40 - (help() ? 55 : 42));
        if (open && split()) {
            int chart = Math.max(78, (int) (h * (detail ? .59F : .44F))), rows = Math.max(1, h - chart - 4);
            return new Body(5, 40, w, chart, 5, 40 + chart + 4, w, rows, true);
        }
        return new Body(5, 40, w, h, 5, 40, w, h, !open);
    }

    public record Body(int x, int y, int graphWidth, int height, int tableX, int tableY, int tableWidth, int tableHeight, boolean showGraph) {}
}
