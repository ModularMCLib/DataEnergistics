package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;

import java.util.Arrays;

/** Only annotations compete for space. Each frame starts with an empty viewport, regardless of entity count. */
final class TacticalLabelSpace {

    private final Reference2IntOpenHashMap<Component> widths = new Reference2IntOpenHashMap<>();
    private int[] cells = IntArrays.EMPTY_ARRAY;
    private float cellSize;
    private int columns;
    private int rows;
    private int owner;

    TacticalLabelSpace() {
        widths.defaultReturnValue(-1);
    }

    void begin(int width, int height, float scale) {
        widths.clear();
        cellSize = Math.max(1, 2 * scale);
        columns = Mth.ceil(width / cellSize);
        rows = Mth.ceil(height / cellSize);
        int size = columns * rows;
        if (size > cells.length) cells = new int[size];
        else Arrays.fill(cells, 0, size, 0);
        owner = 0;
    }

    void nextTarget() {
        owner++;
    }

    // Measurements last one frame. Changes to fonts or language take effect immediately.
    int width(Font font, Component text) {
        int pixels = widths.getInt(text);
        if (pixels >= 0) return pixels;
        pixels = font.width(text);
        widths.put(text, pixels);
        return pixels;
    }

    boolean available(float centerX, float y) {
        int occupied = cells[Mth.clamp((int) (y / cellSize), 0, rows - 1) * columns + (int) (centerX / cellSize)];
        return occupied == 0 || occupied == owner;
    }

    boolean reserve(float left, float top, float right, float bottom) {
        int x0 = Math.max(0, (int) (left / cellSize)), x1 = Math.min(columns, Mth.ceil(right / cellSize));
        int y0 = Math.max(0, (int) (top / cellSize)), y1 = Math.min(rows, Mth.ceil(bottom / cellSize));
        for (int y = y0; y < y1; y++) {
            int row = y * columns;
            for (int x = x0; x < x1; x++) {
                int occupied = cells[row + x];
                if (occupied != 0 && occupied != owner) return false;
            }
        }
        for (int y = y0; y < y1; y++) {
            int row = y * columns;
            Arrays.fill(cells, row + x0, row + x1, owner);
        }
        return true;
    }
}
