package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.EquippedWeaponPlatform;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import com.lowdragmc.lowdraglib2.gui.factory.PlayerUIMenuType;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerCopySlot;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class WeaponPlatformMenu {

    private static final ResourceLocation ID = Data_Energistics.id("weapon_platform");

    private WeaponPlatformMenu() {}

    public static void register() {
        PlatformRpc.register();
        PlayerUIMenuType.register(ID, player -> new Holder(EquippedWeaponPlatform.find(player)));
    }

    public static void open(ServerPlayer player) {
        PlayerUIMenuType.openUI(player, ID);
    }

    public static boolean isOpen(ServerPlayer player) {
        return player.containerMenu instanceof ModularUIContainerMenu menu && menu.uiHolder instanceof Holder;
    }

    private record Holder(ItemStack platform) implements PlayerUIMenuType.PlayerUIHolder {

        @Override
        public ModularUI createUI(Player player) {
            boolean client = player.level().isClientSide;
            IItemHandlerModifiable inventory = client ? new ItemStackHandler(WeaponPlatformInventory.CHIP_SLOT + 1) :
                    new WeaponPlatformInventory(platform);
            var slots = new ItemSlot[inventory.getSlots()];
            for (int slot = 0; slot < slots.length; slot++)
                slots[slot] = new ItemSlot(new ItemHandlerCopySlot(inventory, slot, 0, 0));
            if (client) return WeaponPlatformUi.create(player, slots);

            // LDLib adds slots in tree order. Keep the same mounts, chip and backpack without touching client fonts.
            var root = new UIElement();
            root.addChildren(slots);
            root.addChild(new InventorySlots());
            return ModularUI.of(UI.of(root), player);
        }

        @Override
        public boolean isStillValid(Player player) {
            return player.isAlive() && !player.isSpectator() && (player.level().isClientSide ?
                    !EquippedWeaponPlatform.find(player).isEmpty() : EquippedWeaponPlatform.find(player) == platform);
        }
    }
}
