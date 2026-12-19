package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.preferences.TacticalHudPreferences;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarSweep;
import com.fish_dan_.data_energistics.config.client.hud.HudModuleStyle;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class TacticalCompass extends UIElement {

    public static final int WIDTH = 260, HEIGHT = 18;
    private static final Component[] DIRECTIONS = {
            Component.translatable("hud.data_energistics.weapon_platform.north"),
            Component.translatable("hud.data_energistics.weapon_platform.east"),
            Component.translatable("hud.data_energistics.weapon_platform.south"),
            Component.translatable("hud.data_energistics.weapon_platform.west")
    };
    private static final String[] BEARINGS = { "0", "30", "60", "90", "120", "150", "180", "210", "240", "270", "300", "330" };

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        if (context.mc.player == null) return;
        int yaw = Math.round(bearing(context.mc.player, context.partialTick));
        int x = Math.round(getPositionX()), y = Math.round(getPositionY()), center = Math.round(x + getSizeWidth() / 2);
        HudModuleStyle style = TacticalHudPreferences.get(HudModule.COMPASS);
        var graphics = context.graphics;
        boolean ticks = style.shows(HudField.TICKS);
        boolean directions = style.shows(HudField.DIRECTIONS);
        boolean bearings = style.shows(HudField.BEARING);
        for (int delta = -60 + Mth.positiveModulo(-yaw, 5); delta <= 60; delta += 5) {
            int bearing = Mth.positiveModulo(yaw + delta, 360);
            int tickX = center + delta * 2;
            if (ticks) graphics.fill(tickX, y + 10, tickX + 1, y + (bearing % 15 == 0 ? 15 : 12), style.textColor());
            if (bearing % RadarSweep.DEGREES == 0) {
                int bars = PlatformClientState.echoes.at(bearing).ordinal();
                for (int i = 0; i < bars; i++) {
                    int left = tickX + 3 * i - (bars - 1) * 3 / 2;
                    graphics.fill(left - 1, y + 10, left + 1, y + 13, 0xffffb547);
                }
            }
            if (directions && bearing % 90 == 0)
                graphics.drawCenteredString(context.mc.font, DIRECTIONS[bearing / 90], tickX, y, style.textColor());
            else if (bearings && bearing % 30 == 0)
                graphics.drawCenteredString(context.mc.font, BEARINGS[bearing / 30], tickX, y, style.textColor());
        }
        graphics.fill(center - 1, y + 13, center + 2, y + 17, style.textColor());
    }

    public static float bearing(LocalPlayer player, float partialTick) {
        return Mth.positiveModulo(Mth.lerp(partialTick, player.yRotO, player.getYRot()) + 180, 360);
    }
}
