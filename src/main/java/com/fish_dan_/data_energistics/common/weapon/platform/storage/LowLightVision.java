package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.resources.ResourceLocation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

import java.util.Locale;

/** Image-intensifier controls. The server validates player edits before writing these values. */
@Builder(toBuilder = true)
public record LowLightVision(float gain, boolean automaticBrightness, float noise, boolean infraredIlluminator) {

    public static final LowLightVision DEFAULT = new LowLightVision(2, true, 20, false);
    public static final Codec<LowLightVision> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("gain", DEFAULT.gain()).forGetter(LowLightVision::gain),
            Codec.BOOL.optionalFieldOf("automatic_brightness", DEFAULT.automaticBrightness()).forGetter(LowLightVision::automaticBrightness),
            Codec.FLOAT.optionalFieldOf("noise", DEFAULT.noise()).forGetter(LowLightVision::noise),
            Codec.BOOL.optionalFieldOf("infrared_illuminator", DEFAULT.infraredIlluminator()).forGetter(LowLightVision::infraredIlluminator))
            .apply(instance, LowLightVision::new));

    @RequiredArgsConstructor
    public enum Level {

        GAIN(0.5f, 8, 100),
        NOISE(0, 100, 1);

        public final float minimum;
        public final float maximum;
        public final float displayScale;
        public final ResourceLocation label = Data_Energistics.id(name().toLowerCase(Locale.ROOT)).withPrefix("weapon_platform.low_light.");
    }

    public enum Toggle {

        AUTOMATIC_BRIGHTNESS,
        INFRARED_ILLUMINATOR;

        public final ResourceLocation label = Data_Energistics.id(name().toLowerCase(Locale.ROOT)).withPrefix("weapon_platform.low_light.");
    }

    public LowLightVision withLevel(Level field, float value) {
        return switch (field) {
            case GAIN -> toBuilder().gain(value).build();
            case NOISE -> toBuilder().noise(value).build();
        };
    }

    public LowLightVision withToggle(Toggle field, boolean enabled) {
        return switch (field) {
            case AUTOMATIC_BRIGHTNESS -> toBuilder().automaticBrightness(enabled).build();
            case INFRARED_ILLUMINATOR -> toBuilder().infraredIlluminator(enabled).build();
        };
    }
}
