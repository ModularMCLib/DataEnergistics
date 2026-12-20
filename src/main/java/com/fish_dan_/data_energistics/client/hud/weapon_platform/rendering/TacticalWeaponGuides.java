package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.preferences.TacticalHudPreferences;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.config.client.hud.HudModuleStyle;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelper;

import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

/** Reprojects the cached world paths until a new snapshot or display setting changes the prediction. */
public final class TacticalWeaponGuides extends UIElement {

    private final ObjectList<TacticalGunGuide> guides = new ObjectArrayList<>();
    private @Nullable HudModuleStyle displayedStyle;
    private PlatformSnapshot displayed = PlatformSnapshot.EMPTY;

    public TacticalWeaponGuides() {
        style(value -> value.overflowVisible(true));
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        var client = context.mc;
        if (client.level == null || client.player == null) return;
        PlatformSnapshot snapshot = PlatformClientState.snapshot;
        if (!snapshot.connected() || snapshot.failed()) return;
        HudModuleStyle style = TacticalHudPreferences.get(HudModule.GUIDES);
        boolean laser = style.borderWidth() > 0 && style.shows(HudField.LASER);
        boolean trajectory = style.borderWidth() > 0 && style.shows(HudField.TRAJECTORY);
        boolean impact = style.shows(HudField.IMPACT);
        if (!laser && !trajectory && !impact) return;
        if (displayed != snapshot || displayedStyle != style) {
            displayed = snapshot;
            displayedStyle = style;
            guides.clear();
            for (var gun : snapshot.guns()) {
                if (gun.target() < 0 || !gun.settings().enabled()) continue;
                var guide = TacticalGunGuide.predict(client.player, gun, laser, trajectory, impact);
                if (guide != null) guides.add(guide);
            }
        }
        if (guides.isEmpty()) return;
        int width = client.getWindow().getGuiScaledWidth(), height = client.getWindow().getGuiScaledHeight();
        float scale = style.scale() * Math.min(width / 854f, height / 480f);
        float thickness = style.borderWidth() * scale;
        context.graphics.pose().pushPose();
        context.graphics.pose().translate(getPositionX(), getPositionY(), 0);
        for (var guide : guides) {
            if (laser) drawSegment(context, guide.origin(), guide.laserEnd(), width, height, thickness, style.borderColor());
            var points = guide.trajectory();
            // Dashes keep several overlapping arcs readable without filling the view with solid bands.
            for (int index = 1; index < points.size(); index += 2) {
                drawSegment(context, points.get(index - 1), points.get(index), width, height, thickness, style.borderColor());
            }
            if (impact && guide.impact() != null) {
                var point = TacticalProjection.project(guide.impact(), width, height);
                if (point == null) continue;
                int x = Math.round(point.x), y = Math.round(point.y), radius = Math.max(2, Math.round(4 * scale));
                if (thickness > 0) {
                    int line = Math.max(1, Math.round(thickness));
                    context.graphics.fill(x - radius, y, x + radius + line, y + line, style.borderColor());
                    context.graphics.fill(x, y - radius, x + line, y + radius + line, style.borderColor());
                }
                context.graphics.pose().pushPose();
                context.graphics.pose().translate(x + radius + 2, y, 0);
                context.graphics.pose().scale(scale, scale, 1);
                context.graphics.fill(-1, -1, client.font.width(guide.marker()) + 1, 9, style.background());
                context.graphics.drawString(client.font, guide.marker(), 0, 0, style.textColor(), false);
                context.graphics.pose().popPose();
            }
        }
        context.graphics.pose().popPose();
    }

    private static void drawSegment(GUIContext context, Vec3 from, Vec3 to, int width, int height, float thickness, int color) {
        TacticalProjection.Line line = TacticalProjection.project(from, to, width, height);
        if (line == null) return;
        DrawerHelper.drawLines(context.graphics, ObjectList.of(line.from(), line.to()), color, color, Math.max(0.5f, thickness));
    }
}
