package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.DisarmProtection;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.LowLightVision;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformAbilities;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.resources.ResourceLocation;

import java.util.function.UnaryOperator;

/** Server-side edits apply to the current platform, subject to its chip research and menu lifetime. */
public final class AbilitySettingsRpc {

    public static final String LOW_LIGHT_LEVEL = "data_energistics:weapon_platform_low_light_level";
    public static final String LOW_LIGHT_SWITCH = "data_energistics:weapon_platform_low_light_switch";
    public static final String DISARM = "data_energistics:weapon_platform_disarm";

    private AbilitySettingsRpc() {}

    @RPCPacket(LOW_LIGHT_LEVEL)
    public static void level(RPCSender sender, LowLightVision.Level field, float value) {
        if (!(value >= field.minimum && value <= field.maximum)) return;
        edit(sender, PlatformAbility.LOW_LIGHT_VISION.research, settings -> settings.toBuilder()
                .lowLight(settings.lowLight().withLevel(field, value)).build());
    }

    @RPCPacket(LOW_LIGHT_SWITCH)
    public static void visionSwitch(RPCSender sender, LowLightVision.Toggle field, boolean enabled) {
        edit(sender, PlatformAbility.LOW_LIGHT_VISION.research, settings -> settings.toBuilder()
                .lowLight(settings.lowLight().withToggle(field, enabled)).build());
    }

    @RPCPacket(DISARM)
    public static void protection(RPCSender sender, DisarmProtection.Group group, boolean enabled) {
        edit(sender, PlatformChipUpgrades.DISARM_PROTECTION, settings -> settings.toBuilder()
                .equipmentProtection(settings.equipmentProtection().withGroup(group, enabled)).build());
    }

    private static void edit(RPCSender sender, ResourceLocation research, UnaryOperator<PlatformAbilities> update) {
        var runtime = PlatformRpc.menu(sender);
        if (runtime == null || !ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(research)) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_ABILITIES, PlatformAbilities.DEFAULT);
        runtime.platform.set(DEDataComponents.PLATFORM_ABILITIES, update.apply(current));
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }
}
