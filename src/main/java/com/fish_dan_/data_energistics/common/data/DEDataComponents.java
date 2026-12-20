package com.fish_dan_.data_energistics.common.data;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.item.carrier.CropDataCarrierItemData;
import com.fish_dan_.data_energistics.common.item.carrier.MobDataCarrierItemData;
import com.fish_dan_.data_energistics.common.item.carrier.OreDataCarrierItemData;
import com.fish_dan_.data_energistics.common.item.connector.RemoteLinkConnectorData;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotItemData;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotMemoryCardData;
import com.fish_dan_.data_energistics.common.item.powered.cannon.CannonCharge;
import com.fish_dan_.data_energistics.common.item.terminal.UniversalTerminalItemData;
import com.fish_dan_.data_energistics.common.plane.configuration.PlaneConfigurationData;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchExclusions;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.GunRallyPoint;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.ProspectingFilters;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldAppearance;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunThermalState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformAbilities;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.ShotRefund;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.SuppressedEffects;

import appeng.api.stacks.AEKey;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.mojang.serialization.Codec;

import java.util.UUID;

public final class DEDataComponents {

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES = DeferredRegister.create(
            Registries.DATA_COMPONENT_TYPE,
            Data_Energistics.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> DURABILITY_CONVERSION_CHARGE = DATA_COMPONENT_TYPES.register(
            "durability_conversion_charge", () -> DataComponentType.<Double>builder()
                    .persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PlaneConfigurationData>> AREA_PLANE_CONFIGURATION = DATA_COMPONENT_TYPES.register(
            "area_plane_configuration", () -> DataComponentType.<PlaneConfigurationData>builder()
                    .persistent(PlaneConfigurationData.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(PlaneConfigurationData.CODEC))
                    .cacheEncoding().build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> PLATFORM_CONTENTS = DATA_COMPONENT_TYPES.register(
            "platform_contents", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GunConfiguration>> GUN_SETTINGS = DATA_COMPONENT_TYPES.register(
            "gun_settings", () -> DataComponentType.<GunConfiguration>builder().persistent(GunConfiguration.CODEC).networkSynchronized(GunConfiguration.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GunThermalState>> GUN_THERMAL = DATA_COMPONENT_TYPES.register(
            "gun_thermal", () -> DataComponentType.<GunThermalState>builder().persistent(GunThermalState.CODEC).networkSynchronized(GunThermalState.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PLATFORM_FRIENDLY_PROTECTION = DATA_COMPONENT_TYPES.register(
            "platform_friendly_protection", () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PLATFORM_ATTACK_ENABLED = DATA_COMPONENT_TYPES.register(
            "platform_attack_enabled", () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PLATFORM_HUD_ENABLED = DATA_COMPONENT_TYPES.register(
            "platform_hud_enabled", () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PLATFORM_TARGETS = DATA_COMPONENT_TYPES.register(
            "platform_targets", () -> DataComponentType.<Integer>builder().persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.fromCodec(Codec.intRange(0, GunTargetType.ALL_MASK))).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ShotRefund>> PLATFORM_REFUNDS = DATA_COMPONENT_TYPES.register(
            "platform_refunds", () -> DataComponentType.<ShotRefund>builder().persistent(ShotRefund.CODEC).networkSynchronized(ShotRefund.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ShieldAppearance>> PLATFORM_SHIELD_APPEARANCE = DATA_COMPONENT_TYPES.register(
            "platform_shield_appearance", () -> DataComponentType.<ShieldAppearance>builder().persistent(ShieldAppearance.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ShieldAppearance.CODEC)).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PlatformHudDisplay>> PLATFORM_HUD_SETTINGS = DATA_COMPONENT_TYPES.register(
            "platform_hud_settings", () -> DataComponentType.<PlatformHudDisplay>builder().persistent(PlatformHudDisplay.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(PlatformHudDisplay.CODEC)).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GunRallyPoint>> GUN_RALLY_POINT = DATA_COMPONENT_TYPES.register(
            "gun_rally_point", () -> DataComponentType.<GunRallyPoint>builder().persistent(GunRallyPoint.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(GunRallyPoint.CODEC)).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PlatformAbilities>> PLATFORM_ABILITIES = DATA_COMPONENT_TYPES.register(
            "platform_abilities", () -> DataComponentType.<PlatformAbilities>builder().persistent(PlatformAbilities.CODEC).networkSynchronized(PlatformAbilities.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuppressedEffects>> PLATFORM_EFFECT_SUPPRESSION = DATA_COMPONENT_TYPES.register(
            "platform_effect_suppression", () -> DataComponentType.<SuppressedEffects>builder().persistent(SuppressedEffects.CODEC).networkSynchronized(SuppressedEffects.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ShieldState>> PLATFORM_SHIELD = DATA_COMPONENT_TYPES.register(
            "platform_shield", () -> DataComponentType.<ShieldState>builder().persistent(ShieldState.CODEC).networkSynchronized(ShieldState.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ProspectingFilters>> PLATFORM_PROSPECTING = DATA_COMPONENT_TYPES.register(
            "platform_prospecting", () -> DataComponentType.<ProspectingFilters>builder().persistent(ProspectingFilters.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ProspectingFilters.CODEC)).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemResearchUpgrades>> RESEARCH_UPGRADES = DATA_COMPONENT_TYPES.register(
            "research_upgrades", () -> DataComponentType.<ItemResearchUpgrades>builder()
                    .persistent(ItemResearchUpgrades.CODEC).networkSynchronized(ItemResearchUpgrades.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemResearchExclusions>> RESEARCH_EXCLUSIONS = DATA_COMPONENT_TYPES.register(
            "research_exclusions", () -> DataComponentType.<ItemResearchExclusions>builder()
                    .persistent(ItemResearchExclusions.CODEC).networkSynchronized(ItemResearchExclusions.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> RESEARCH_INSTANT = DATA_COMPONENT_TYPES.register(
            "research_instant", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> RESEARCH_STATION_ID = DATA_COMPONENT_TYPES.register(
            "research_station_id", () -> DataComponentType.<UUID>builder()
                    .persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> BEAM_BINDING_SOURCE = DATA_COMPONENT_TYPES.register(
            "beam_binding_source", () -> DataComponentType.<GlobalPos>builder()
                    .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DigitalStorageDepotItemData>> DIGITAL_STORAGE_DEPOT = DATA_COMPONENT_TYPES.register(
            "digital_storage_depot",
            () -> DataComponentType.<DigitalStorageDepotItemData>builder()
                    .persistent(DigitalStorageDepotItemData.CODEC)
                    .networkSynchronized(DigitalStorageDepotItemData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RemoteLinkConnectorData>> DATA_DISTRIBUTION_CONNECTOR = DATA_COMPONENT_TYPES.register(
            "data_distribution_connector",
            () -> DataComponentType.<RemoteLinkConnectorData>builder()
                    .persistent(RemoteLinkConnectorData.CODEC)
                    .networkSynchronized(RemoteLinkConnectorData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> DATA_DISTRIBUTION_CONNECTOR_CLIPBOARD = DATA_COMPONENT_TYPES.register(
            "data_distribution_connector_clipboard",
            () -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DigitalStorageDepotMemoryCardData>> DIGITAL_STORAGE_DEPOT_OUTPUT_SETTINGS = DATA_COMPONENT_TYPES.register(
            "digital_storage_depot_output_settings",
            () -> DataComponentType.<DigitalStorageDepotMemoryCardData>builder()
                    .persistent(DigitalStorageDepotMemoryCardData.CODEC)
                    .networkSynchronized(DigitalStorageDepotMemoryCardData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> MACHINE_MEMORY_CARD_SETTINGS = DATA_COMPONENT_TYPES.register(
            "machine_memory_card_settings",
            () -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> ADAPTIVE_PATTERN_PROVIDER_SETTINGS = DATA_COMPONENT_TYPES.register(
            "adaptive_pattern_provider_settings",
            () -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AEKey>> ORDER_PACKAGE_TARGET = DATA_COMPONENT_TYPES.register(
            "order_package_target",
            () -> DataComponentType.<AEKey>builder()
                    .persistent(AEKey.CODEC)
                    .networkSynchronized(AEKey.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> REDSTONE_TUNING_MODE = DATA_COMPONENT_TYPES.register(
            "redstone_tuning_mode",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<OreDataCarrierItemData>> ORE_DATA_CARRIER = DATA_COMPONENT_TYPES.register(
            "ore_data_carrier",
            () -> DataComponentType.<OreDataCarrierItemData>builder()
                    .persistent(OreDataCarrierItemData.CODEC)
                    .networkSynchronized(OreDataCarrierItemData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MobDataCarrierItemData>> MOB_DATA_CARRIER = DATA_COMPONENT_TYPES.register(
            "mob_data_carrier",
            () -> DataComponentType.<MobDataCarrierItemData>builder()
                    .persistent(MobDataCarrierItemData.CODEC)
                    .networkSynchronized(MobDataCarrierItemData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CropDataCarrierItemData>> CROP_DATA_CARRIER = DATA_COMPONENT_TYPES.register(
            "crop_data_carrier",
            () -> DataComponentType.<CropDataCarrierItemData>builder()
                    .persistent(CropDataCarrierItemData.CODEC)
                    .networkSynchronized(CropDataCarrierItemData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UniversalTerminalItemData>> UNIVERSAL_TERMINAL = DATA_COMPONENT_TYPES.register(
            "universal_terminal",
            () -> DataComponentType.<UniversalTerminalItemData>builder()
                    .persistent(UniversalTerminalItemData.CODEC)
                    .networkSynchronized(UniversalTerminalItemData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> LIGHT_SABER_COLOR = DATA_COMPONENT_TYPES.register(
            "light_saber_color",
            () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> LIGHT_SABER_INSTANCE = DATA_COMPONENT_TYPES.register(
            "light_saber_instance", () -> DataComponentType.<UUID>builder()
                    .persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> LIGHT_SABER_COOLDOWN_END = DATA_COMPONENT_TYPES.register(
            "light_saber_cooldown_end", () -> DataComponentType.<Long>builder()
                    .persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> SANCTIFIER_BLADE = DATA_COMPONENT_TYPES.register(
            "sanctifier_blade", () -> DataComponentType.<UUID>builder()
                    .persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> TRIDENT_ATTRACTION = DATA_COMPONENT_TYPES.register(
            "trident_attraction", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> TRINITY_DATA_CORE_STORAGE_ID = DATA_COMPONENT_TYPES.register(
            "trinity_data_core_storage_id",
            () -> DataComponentType.<UUID>builder()
                    .persistent(UUIDUtil.CODEC)
                    .networkSynchronized(UUIDUtil.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> TRINITY_DATA_CORE_HOST_ID = DATA_COMPONENT_TYPES.register(
            "trinity_data_core_host_id",
            () -> DataComponentType.<UUID>builder()
                    .persistent(UUIDUtil.CODEC)
                    .networkSynchronized(UUIDUtil.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TRINITY_DATA_CORE_STORAGE_PRIORITY = DATA_COMPONENT_TYPES.register(
            "trinity_data_core_storage_priority",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TRINITY_DATA_CORE_PATTERN_PRIORITY = DATA_COMPONENT_TYPES.register(
            "trinity_data_core_pattern_priority",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> MATTER_CONVERGING_CROSSBOW_STORED_DATA = DATA_COMPONENT_TYPES.register(
            "star_shard_stored_data",
            () -> DataComponentType.<Long>builder()
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MATTER_CONVERGING_CROSSBOW_MODE = DATA_COMPONENT_TYPES.register(
            "star_shard_mode",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CannonCharge>> CANNON_CHARGE = DATA_COMPONENT_TYPES.register(
            "star_shard_cannon_charge", () -> DataComponentType.<CannonCharge>builder().networkSynchronized(CannonCharge.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AEKey>> RAIL_CHARGE_AMMO = DATA_COMPONENT_TYPES.register(
            "star_shard_charge_ammo", () -> DataComponentType.<AEKey>builder().networkSynchronized(AEKey.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> RAIL_COOLDOWN_END = DATA_COMPONENT_TYPES.register(
            "rail_cooldown_end", () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RAIL_COOLDOWN_DURATION = DATA_COMPONENT_TYPES.register(
            "star_shard_cooldown_duration", () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(1, 160)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> RAIL_RECOIL_START = DATA_COMPONENT_TYPES.register(
            "star_shard_recoil_start", () -> DataComponentType.<Float>builder().persistent(Codec.floatRange(0, 0.5F)).networkSynchronized(ByteBufCodecs.FLOAT).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CANNON_MODERN_AMMO = DATA_COMPONENT_TYPES.register(
            "cannon_modern_ammo", () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CANNON_CELLS = DATA_COMPONENT_TYPES.register(
            "cannon_cells", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CANNON_AMMO_SELECTIONS = DATA_COMPONENT_TYPES.register(
            "cannon_ammo_selections", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CANNON_SHOT_SEQUENCE = DATA_COMPONENT_TYPES.register(
            "star_shard_cannon_shot_sequence", () -> DataComponentType.<Integer>builder().networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> MATTER_CONVERGING_BOLT_DAMAGE_RATIO = DATA_COMPONENT_TYPES.register(
            "matter_converging_bolt_damage_ratio",
            () -> DataComponentType.<Float>builder()
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> INFINITE_DATA_CELL_OBTAINED_CHECKED = DATA_COMPONENT_TYPES.register(
            "infinite_data_cell_obtained_checked",
            () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> POWERED_SHOVEL_BREAK_RADIUS = DATA_COMPONENT_TYPES.register(
            "powered_shovel_break_radius",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .cacheEncoding()
                    .build());

    /** Independent sparse input/output matching rules; tag names originate in the native recipe declaration. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> PROCESSING_PATTERN_MATCHING = DATA_COMPONENT_TYPES.register(
            "processing_pattern_matching",
            () -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> PROCESSING_PATTERN_RECIPE_ID = DATA_COMPONENT_TYPES.register(
            "processing_pattern_recipe_id",
            () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> PROCESSING_PATTERN_RECIPE_TYPE = DATA_COMPONENT_TYPES.register(
            "processing_pattern_recipe_type",
            () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DollContents>> DOLL_CONTENTS = DATA_COMPONENT_TYPES.register(
            "doll_contents", () -> DataComponentType.<DollContents>builder()
                    .persistent(DollContents.CODEC).networkSynchronized(DollContents.STREAM_CODEC).build());

    private DEDataComponents() {}

    public static void register(IEventBus eventBus) {
        DATA_COMPONENT_TYPES.register(eventBus);
    }
}
