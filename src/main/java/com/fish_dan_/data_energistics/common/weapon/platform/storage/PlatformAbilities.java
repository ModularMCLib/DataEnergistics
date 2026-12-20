package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.ThermalPalette;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Builder;

@Builder(toBuilder = true)
public record PlatformAbilities(int enabled, int scanRadius, int domainChunks, float maximumFlightSpeed, boolean permanentFlight, ThermalPalette thermalPalette, LowLightVision lowLight, float normalFlightSpeed, boolean inertiaCancellation, DisarmProtection equipmentProtection) {

    public static final PlatformAbilities DEFAULT = PlatformAbilities.builder()
            .scanRadius(384).domainChunks(3).maximumFlightSpeed(1.2f).normalFlightSpeed(0.28f)
            .thermalPalette(ThermalPalette.WHITE_HOT).lowLight(LowLightVision.DEFAULT)
            .inertiaCancellation(true).equipmentProtection(DisarmProtection.DEFAULT).build();
    public static final Codec<PlatformAbilities> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("enabled").forGetter(PlatformAbilities::enabled),
            Codec.INT.fieldOf("scan_radius").forGetter(PlatformAbilities::scanRadius),
            Codec.INT.fieldOf("domain_chunks").forGetter(PlatformAbilities::domainChunks),
            Codec.FLOAT.fieldOf("maximum_flight_speed").forGetter(PlatformAbilities::maximumFlightSpeed),
            Codec.BOOL.fieldOf("permanent_flight").forGetter(PlatformAbilities::permanentFlight),
            ThermalPalette.CODEC.optionalFieldOf("thermal_palette", ThermalPalette.WHITE_HOT).forGetter(PlatformAbilities::thermalPalette),
            LowLightVision.CODEC.optionalFieldOf("low_light", LowLightVision.DEFAULT).forGetter(PlatformAbilities::lowLight),
            Codec.FLOAT.optionalFieldOf("normal_flight_speed", DEFAULT.normalFlightSpeed()).forGetter(PlatformAbilities::normalFlightSpeed),
            Codec.BOOL.optionalFieldOf("inertia_cancellation", true).forGetter(PlatformAbilities::inertiaCancellation),
            DisarmProtection.CODEC.optionalFieldOf("equipment_protection", DisarmProtection.DEFAULT).forGetter(PlatformAbilities::equipmentProtection))
            .apply(instance, PlatformAbilities::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlatformAbilities> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public boolean enabled(PlatformAbility ability) {
        return (enabled & ability.flag) != 0;
    }
}
