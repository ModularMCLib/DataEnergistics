package com.fish_dan_.data_energistics.common.weapon.platform.shield;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Builder;
import lombok.Getter;

import java.util.Locale;

/** Persistent shield cosmetics belong to the platform and synchronize to tracking players. */
@Builder(toBuilder = true)
public record ShieldAppearance(int color, int borderColor, int borderWidth, Display display) {

    public static final ShieldAppearance DEFAULT = new ShieldAppearance(0x99696d88, 0x99696d88, 2, Display.ALWAYS);
    public static final Codec<ShieldAppearance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("color").forGetter(ShieldAppearance::color),
            Codec.INT.fieldOf("border_color").forGetter(ShieldAppearance::borderColor),
            Codec.INT.fieldOf("border_width").forGetter(ShieldAppearance::borderWidth),
            Display.CODEC.fieldOf("display").forGetter(ShieldAppearance::display)).apply(instance, ShieldAppearance::new));

    public enum Display implements StringRepresentable {

        IMPACT,
        ALWAYS,
        HIDDEN;

        private static final ObjectList<Display> ALL = ObjectList.of(values());
        private static final Codec<Display> CODEC = StringRepresentable.fromValues(Display::values);
        @Getter
        private final String serializedName = name().toLowerCase(Locale.ROOT);
        public final String translationKey = Data_Energistics.id("weapon_platform.shield_display").toLanguageKey("hud", serializedName);

        public Display cycle(int delta) {
            return ALL.get(Math.floorMod(ordinal() + delta, ALL.size()));
        }
    }
}
