package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.ComponentItemHandler;

/** Live component view shared by menu slots and the server firing loop. */
public final class WeaponPlatformInventory extends ComponentItemHandler {

    public static final int CHIP_SLOT = 8;
    public static final TagKey<Item> AERIAL_WEAPONS = TagKey.create(Registries.ITEM, Data_Energistics.id("platform/detached_aerial_weapons"));
    public static final TagKey<Item> AERIAL_HEALING = TagKey.create(Registries.ITEM, Data_Energistics.id("platform/aerial_healing"));

    private ItemContainerContents observed = ItemContainerContents.EMPTY;
    private PlatformChipUpgrades upgrades = PlatformChipUpgrades.EMPTY;

    public WeaponPlatformInventory(ItemStack platform) {
        super(platform, DEDataComponents.PLATFORM_CONTENTS.get(), CHIP_SLOT + 1);
    }

    /** Heat updates replace the container but preserve the chip's immutable research component. */
    public PlatformChipUpgrades upgrades() {
        var contents = getContents();
        if (contents != observed) {
            var research = ItemResearchUpgrades.of(getStackFromContents(contents, CHIP_SLOT));
            if (research.ids() != upgrades.research) upgrades = new PlatformChipUpgrades(research);
            observed = contents;
        }
        return upgrades;
    }

    private static boolean permits(ItemStack gun, boolean specialized) {
        if (!gun.is(DEItems.DIGITAL_FLOATING_GUN)) return false;
        GunForm form = GunForm.of(gun);
        return (form == GunForm.NORMAL || specialized) && gun.is(form == GunForm.MEDICAL ? AERIAL_HEALING : AERIAL_WEAPONS);
    }

    private boolean canReplaceChip(ItemStack chip) {
        var research = ItemResearchUpgrades.of(chip).ids();
        int capacity = PlatformChipUpgrades.capacity(research);
        boolean specialized = research.contains(PlatformChipUpgrades.PLATFORM);
        var contents = getContents();
        for (int slot = 0; slot < CHIP_SLOT; slot++) {
            ItemStack gun = getStackFromContents(contents, slot);
            if (!gun.isEmpty() && (slot >= capacity || !permits(gun, specialized))) return false;
        }
        return true;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty()) return slot != CHIP_SLOT || canReplaceChip(stack);
        if (slot == CHIP_SLOT) return stack.is(DEItems.COMPLEXIFIED_BIOCHIPS) && canReplaceChip(stack);
        var chip = upgrades();
        return slot < chip.capacity && permits(stack, chip.research.contains(PlatformChipUpgrades.PLATFORM));
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot == CHIP_SLOT && !canReplaceChip(ItemStack.EMPTY)) return ItemStack.EMPTY;
        return super.extractItem(slot, amount, simulate);
    }
}
