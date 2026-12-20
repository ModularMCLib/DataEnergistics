package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.TargetSnapshot;
import com.fish_dan_.data_energistics.config.client.hud.HudModuleStyle;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering.TacticalReadout.distance;
import static com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering.TacticalReadout.speed;

/** Resolve label priority after every visible border and health bar has been emitted. */
record TacticalTargetLabels(GUIContext context, TacticalTargetBatch batch, int width, int height, float scale,
                            HudModuleStyle style, TacticalLabelSpace space) {

    private static final @Nullable Component[] LAYERS = new @Nullable Component[33];
    private static final Comparator<Contact> PRIORITY = Comparator.comparing(Contact::priority)
            .thenComparingDouble(Contact::distanceSquared).thenComparingInt(contact -> contact.target.entity());

    private enum Priority {
        LOCKED,
        ASSIGNED,
        AIMED,
        NEARBY
    }

    record Contact(TargetSnapshot target, TacticalProjection.Bounds bounds, int left, int top, int right, int bottom, int color,
                   boolean locked, boolean aimed, @Nullable Component assignment, double distanceSquared) {

        private Priority priority() {
            if (locked) return Priority.LOCKED;
            if (assignment != null) return Priority.ASSIGNED;
            return aimed ? Priority.AIMED : Priority.NEARBY;
        }
    }

    void draw(ObjectList<Contact> contacts) {
        boolean showName = style.shows(HudField.NAME), showBinary = style.shows(HudField.BINARY);
        boolean showDistance = style.shows(HudField.DISTANCE), showSpeed = style.shows(HudField.SPEED);
        boolean showAltitude = style.shows(HudField.ALTITUDE), showMotion = style.shows(HudField.MOTION);
        int lowerLines = (showAltitude ? 1 : 0) + (showMotion ? 1 : 0);
        float gap = (style.shows(HudField.HEALTH) ? 8 : 3) * scale;
        double playerY = context.mc.player.getY();
        space.begin(width, height, scale);
        contacts.unstableSort(PRIORITY);
        for (var contact : contacts) {
            space.nextTarget();
            var target = contact.target;
            float centerX = (contact.left + contact.right) / 2f;
            float nameY = contact.top - 12 * scale;
            if ((showName || showBinary) && space.available(centerX, nameY + 4 * scale)) {
                if (showBinary && target.binary() > 0) {
                    var suffix = layers(target.binary());
                    centered(showName ? target.name().copy().append(suffix) : suffix, centerX, nameY, contact.color);
                } else if (showName) centered(target.name(), centerX, nameY, contact.color);
            }
            if (showDistance || showSpeed) {
                Component first = showDistance ? distance(Math.sqrt(contact.distanceSquared), false) : speed(target.velocity());
                Component second = showDistance && showSpeed ? speed(target.velocity()) : null;
                telemetry(first, second, contact.left, contact.right, (contact.top + contact.bottom) / 2f, contact.color);
            }
            int lines = lowerLines + (contact.assignment == null ? 0 : 1);
            float lowerY = Math.min(contact.bottom + gap, height - (lines * 12 + 1) * scale);
            if (showAltitude) {
                if (space.available(centerX, lowerY + 4 * scale))
                    centered(distance(contact.bounds.baseY() - playerY, true), centerX, lowerY, contact.color);
                lowerY += 12 * scale;
            }
            if (showMotion) {
                motion(contact.bounds.center(), target.velocity(), centerX,
                        Mth.clamp(lowerY + 4 * scale, 4 * scale, height - 4 * scale), contact.color);
                lowerY += 12 * scale;
            }
            if (contact.assignment != null) centered(contact.assignment, centerX, lowerY, contact.color);
        }
    }

    private static Component layers(int count) {
        if (LAYERS[count] == null) LAYERS[count] = Component.literal(" [").append(Integer.toString(count)).append("/32]");
        return LAYERS[count];
    }

    private void centered(Component text, float center, float y, int color) {
        int pixels = space.width(context.mc.font, text);
        if (pixels > 0) draw(text, null, pixels, center - pixels * scale / 2, y, color);
    }

    private void telemetry(Component first, @Nullable Component second, int left, int right, float centerY, int color) {
        int pixels = space.width(context.mc.font, first);
        if (second != null) pixels = Math.max(pixels, space.width(context.mc.font, second));
        float x = right + 4 * scale;
        if (x + (pixels + 2) * scale > width) x = left - (pixels + 4) * scale;
        draw(first, second, pixels, x, centerY - (second == null ? 5 : 10) * scale, color);
    }

    private void draw(Component first, @Nullable Component second, int pixels, float x, float y, int color) {
        int textWidth = Math.min(pixels, Math.max(1, (int) (width / scale - 4)));
        int textHeight = second == null ? 10 : 20;
        float left = Math.max(2 * scale, Math.min(x, width - (textWidth + 2) * scale));
        float top = Math.max(scale, Math.min(y, height - (textHeight + 1) * scale));
        if (!space.reserve(left - 2 * scale, top - scale, left + (textWidth + 2) * scale, top + textHeight * scale)) return;
        var pose = context.graphics.pose();
        pose.pushPose();
        pose.translate(left, top, 0);
        pose.scale(scale, scale, 1);
        batch.fill(context, -2, -1, textWidth + 2, textHeight, style.background());
        boolean clipped = pixels > textWidth;
        batch.annotate(context, prepare(first, textWidth, clipped), second == null ? null : prepare(second, textWidth, clipped),
                color);
        pose.popPose();
    }

    private FormattedCharSequence prepare(Component text, int pixels, boolean clipped) {
        return clipped ? Language.getInstance().getVisualOrder(context.mc.font.substrByWidth(text, pixels)) :
                text.getVisualOrderText();
    }

    private void motion(Vec3 origin, Vec3 velocity, float x, float y, int color) {
        if (!space.reserve(x - 8 * scale, y - 8 * scale, x + 8 * scale, y + 8 * scale)) return;
        var projected = velocity.lengthSqr() == 0 ? null :
                TacticalProjection.project(origin, origin.add(velocity.scale(20)), width, height);
        var graphics = context.graphics;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        if (projected != null && projected.to().distanceSquared(projected.from()) > 0.01f) {
            float angle = (float) Math.atan2(projected.to().y - projected.from().y, projected.to().x - projected.from().x);
            graphics.pose().mulPose(Axis.ZP.rotation(angle));
            batch.fill(context, -8, -1, -2, 0, color);
        }
        batch.fill(context, -2, -2, 2, -1, color);
        batch.fill(context, -2, 1, 2, 2, color);
        batch.fill(context, -3, -1, -2, 1, color);
        batch.fill(context, 2, -1, 3, 1, color);
        graphics.pose().popPose();
    }
}
