package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.preferences.TacticalHudPreferences;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.TargetSnapshot;
import com.fish_dan_.data_energistics.config.client.hud.HudModuleStyle;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

/** Radar frames use confirmed contacts only. Echo silhouettes are drawn by the world sonar pass. */
public final class TacticalTargetFrames extends UIElement {

    private static final double PADDING = 0.04;
    private final TacticalTargetBatch batch = new TacticalTargetBatch();
    private final TacticalGunMarkers markers = new TacticalGunMarkers();
    private final TacticalLabelSpace space = new TacticalLabelSpace();
    private final ObjectArrayList<TacticalTargetLabels.Contact> contacts = new ObjectArrayList<>();

    public TacticalTargetFrames() {
        style(value -> value.overflowVisible(true));
        addEventListener(UIEvents.REMOVED, event -> batch.close());
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        var client = context.mc;
        if (client.level == null || client.player == null || PlatformClientState.targets.isEmpty()) return;
        HudModuleStyle style = TacticalHudPreferences.get(HudModule.TARGETS);
        int width = client.getWindow().getGuiScaledWidth(), height = client.getWindow().getGuiScaledHeight();
        float annotationScale = style.scale() * Math.min(width / 854f, height / 480f);
        var snapshot = PlatformClientState.snapshot;
        boolean showHealth = style.shows(HudField.HEALTH), showAssignments = style.shows(HudField.TARGET);
        boolean annotate = (style.fields() & ~HudField.HEALTH.flag) != 0;
        int dx = Math.round(getPositionX()), dy = Math.round(getPositionY());
        int minWidth = Math.max(2, Math.round(6 * annotationScale)), minHeight = Math.max(4, Math.round(10 * annotationScale));
        int corner = Math.round(8 * annotationScale);
        var eye = client.player.getEyePosition();
        if (showAssignments) markers.update(snapshot);
        for (var target : PlatformClientState.targets) {
            var bounds = project(target, client.level.getEntity(target.entity()), context.partialTick, width, height);
            if (bounds == null) continue;
            int left = bounds.left() + dx, top = bounds.top() + dy, right = bounds.right() + dx, bottom = bounds.bottom() + dy;
            int horizontalPadding = Math.max(0, (minWidth - (right - left) + 1) / 2);
            int verticalPadding = Math.max(0, (minHeight - (bottom - top) + 1) / 2);
            left = Math.max(0, left - horizontalPadding);
            right = Math.min(width - 1, right + horizontalPadding);
            top = Math.max(0, top - verticalPadding);
            bottom = Math.min(height - 1, bottom + verticalPadding);
            if (right <= left || bottom <= top) continue;
            int color = style.relationColors() ? 0xff000000 | target.color() : style.borderColor();
            boolean locked = snapshot.locks().contains(target.entity());
            int line = Math.min(Math.round(style.borderWidth() * annotationScale), Math.min(right - left, bottom - top) / 2);
            if (style.borderWidth() > 0) line = Math.max(1, line);
            int frameGap = locked && line > 0 ? Math.max(line + 1, Math.round((showHealth ? 7 : 4) * annotationScale)) : 0;
            int length = Math.max(line, corner);
            int horizontal = Math.min(length, (right - left) / 2);
            int vertical = Math.min(length, (bottom - top) / 2);
            if (line > 0) {
                batch.fill(context, left, top, left + horizontal, top + line, color);
                batch.fill(context, left, top, left + line, top + vertical, color);
                batch.fill(context, right - horizontal, top, right, top + line, color);
                batch.fill(context, right - line, top, right, top + vertical, color);
                batch.fill(context, left, bottom - line, left + horizontal, bottom, color);
                batch.fill(context, left, bottom - vertical, left + line, bottom, color);
                batch.fill(context, right - horizontal, bottom - line, right, bottom, color);
                batch.fill(context, right - line, bottom - vertical, right, bottom, color);
                if (locked) {
                    int lockLeft = Math.max(0, left - frameGap), lockTop = Math.max(0, top - frameGap);
                    int lockRight = Math.min(width, right + frameGap), lockBottom = Math.min(height, bottom + frameGap);
                    int lockColor = style.borderColor();
                    batch.fill(context, lockLeft, lockTop, lockRight, lockTop + line, lockColor);
                    batch.fill(context, lockLeft, lockBottom - line, lockRight, lockBottom, lockColor);
                    batch.fill(context, lockLeft, lockTop + line, lockLeft + line, lockBottom - line, lockColor);
                    batch.fill(context, lockRight - line, lockTop + line, lockRight, lockBottom - line, lockColor);
                }
            }
            if (annotate) {
                Component assignment = showAssignments ? markers.caption(target.entity()) : null;
                boolean aimed = client.crosshairPickEntity != null && client.crosshairPickEntity.getId() == target.entity();
                contacts.add(new TacticalTargetLabels.Contact(target, bounds, left - frameGap, top - frameGap, right + frameGap,
                        bottom + frameGap,
                        style.relationColors() ? color : style.textColor(), locked, aimed, assignment,
                        eye.distanceToSqr(bounds.center())));
            }
            if (showHealth) {
                batch.fill(context, left, bottom + 2, right, bottom + 5, style.background());
                int health = Math.round((right - left) * Mth.clamp(target.health() / Math.max(1, target.maximum()), 0, 1));
                batch.fill(context, left, bottom + 2, left + health, bottom + 4, color);
            }
        }
        if (!contacts.isEmpty()) {
            new TacticalTargetLabels(context, batch, width, height, annotationScale, style, space).draw(contacts);
            contacts.clear();
        }
        batch.draw(context);
    }

    private static TacticalProjection.@Nullable Bounds project(TargetSnapshot target, @Nullable Entity entity,
                                                               float partialTick, int width, int height) {
        if (entity == null) {
            var min = target.minimum();
            var max = target.maximumPosition();
            return TacticalProjection.projectBox(min.x, min.y, min.z, max.x, max.y, max.z, PADDING, width, height);
        }
        if (!entity.isAlive()) return null;
        var box = entity.getBoundingBox();
        double x = Mth.lerp(partialTick, entity.xo, entity.getX()) - entity.getX();
        double y = Mth.lerp(partialTick, entity.yo, entity.getY()) - entity.getY();
        double z = Mth.lerp(partialTick, entity.zo, entity.getZ()) - entity.getZ();
        return TacticalProjection.projectBox(box.minX + x, box.minY + y, box.minZ + z, box.maxX + x, box.maxY + y, box.maxZ + z,
                PADDING, width, height);
    }
}
