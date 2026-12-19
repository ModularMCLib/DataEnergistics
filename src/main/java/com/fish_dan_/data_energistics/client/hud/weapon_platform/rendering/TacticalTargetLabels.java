package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jspecify.annotations.Nullable;

/** One frame's label layout. A caption is one line, telemetry can stack distance above speed. */
record TacticalTargetLabels(GUIContext context, TacticalTargetBatch batch, int width, int height, float scale, int background) {

    void centered(Component text, float center, float y, int color) {
        int pixels = context.mc.font.width(text);
        if (pixels > 0) draw(text, null, pixels, center - pixels * scale / 2, y, color);
    }

    void telemetry(Component first, @Nullable Component second, int left, int right, float centerY, int color) {
        int pixels = context.mc.font.width(first);
        if (second != null) pixels = Math.max(pixels, context.mc.font.width(second));
        float x = right + 4 * scale;
        if (x + (pixels + 2) * scale > width) x = left - (pixels + 4) * scale;
        draw(first, second, pixels, x, centerY - (second == null ? 5 : 10) * scale, color);
    }

    private void draw(Component first, @Nullable Component second, int pixels, float x, float y, int color) {
        int textWidth = Math.min(pixels, Math.max(1, (int) (width / scale - 4)));
        int textHeight = second == null ? 10 : 20;
        float left = Math.max(2 * scale, Math.min(x, width - (textWidth + 2) * scale));
        float top = Math.max(scale, Math.min(y, height - (textHeight + 1) * scale));
        var pose = context.graphics.pose();
        pose.pushPose();
        pose.translate(left, top, 0);
        pose.scale(scale, scale, 1);
        batch.fill(context, -2, -1, textWidth + 2, textHeight, background);
        boolean clipped = pixels > textWidth;
        batch.annotate(pose.last().pose(), prepare(first, textWidth, clipped), second == null ? null : prepare(second, textWidth, clipped), textWidth, color);
        pose.popPose();
    }

    private FormattedCharSequence prepare(Component text, int pixels, boolean clipped) {
        return clipped ? Language.getInstance().getVisualOrder(context.mc.font.substrByWidth(text, pixels)) : text.getVisualOrderText();
    }

    static Component distance(double meters, boolean signed) {
        boolean kilometers = Math.abs(meters) >= 1000;
        double value = Math.round((kilometers ? meters / 1000 : meters) * 10) / 10d;
        var text = Component.literal(Double.toString(value)).append(kilometers ? " km" : " m");
        return signed && value >= 0 ? Component.literal("+").append(text) : text;
    }
}
