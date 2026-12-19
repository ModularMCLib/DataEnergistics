package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldAppearance;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jspecify.annotations.Nullable;

/** HUD switches are menu edits. Shield appearance is editable directly from the in-world display. */
public final class DisplaySettingsRpc {

    public static final String MODULE = "data_energistics:weapon_platform_hud_module";
    public static final String FIELD = "data_energistics:weapon_platform_hud_field";
    private static final String SHIELD = "data_energistics:weapon_platform_shield_appearance";

    private DisplaySettingsRpc() {}

    public enum ShieldEdit {

        COLOR,
        BORDER_COLOR,
        WIDTH,
        RESET,
        NEXT,
        PREVIOUS;

        public void send(int value) {
            RPCPacketDistributor.rpcToServer(SHIELD, this, value);
        }
    }

    @RPCPacket(SHIELD)
    public static void shieldAppearance(RPCSender sender, ShieldEdit edit, int value) {
        var runtime = PlatformRpc.active(sender.asPlayer());
        if (runtime == null || !PlatformAbility.SHIELD.available(ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids())) return;
        if (edit == ShieldEdit.WIDTH && (value < 0 || value > 4)) return;
        var appearance = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_SHIELD_APPEARANCE, ShieldAppearance.DEFAULT);
        runtime.platform.set(DEDataComponents.PLATFORM_SHIELD_APPEARANCE, switch (edit) {
            case COLOR -> appearance.toBuilder().color(value).build();
            case BORDER_COLOR -> appearance.toBuilder().borderColor(value).build();
            case WIDTH -> appearance.toBuilder().borderWidth(value).build();
            case RESET -> ShieldAppearance.DEFAULT;
            case NEXT, PREVIOUS -> appearance.toBuilder().display(appearance.display().cycle(edit == ShieldEdit.NEXT ? 1 : -1)).build();
        });
        PlatformRpc.shield(runtime.player);
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }

    @RPCPacket(MODULE)
    public static void module(RPCSender sender, HudModule module, boolean enabled) {
        var runtime = hud(sender);
        if (runtime == null) return;
        var previous = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_SETTINGS, PlatformHudDisplay.DEFAULT);
        int mask = 1 << module.ordinal();
        int visible = enabled ? previous.visible() | mask : previous.visible() & ~mask;
        apply(runtime, new PlatformHudDisplay(visible, previous.fields()));
    }

    @RPCPacket(FIELD)
    public static void field(RPCSender sender, HudModule module, HudField field, boolean enabled) {
        var runtime = hud(sender);
        if (runtime == null || !module.options.contains(field)) return;
        var previous = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_SETTINGS, PlatformHudDisplay.DEFAULT);
        var fields = new IntArrayList(previous.fields());
        int index = module.ordinal();
        int flags = fields.getInt(index);
        fields.set(index, enabled ? flags | field.flag : flags & ~field.flag);
        apply(runtime, new PlatformHudDisplay(previous.visible(), fields));
    }

    private static @Nullable PlatformRuntime hud(RPCSender sender) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        return runtime != null && ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(PlatformChipUpgrades.HUD) ? runtime : null;
    }

    private static void apply(PlatformRuntime runtime, PlatformHudDisplay display) {
        runtime.platform.set(DEDataComponents.PLATFORM_HUD_SETTINGS, display);
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }
}
