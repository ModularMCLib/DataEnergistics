package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

/** Server-thread working copies. Only heat and rally components change here, never the installed items. */
@NullMarked
@RequiredArgsConstructor
final class MountedGuns {

    private final ItemStack platform;
    private final ObjectArrayList<ItemStack> items = new ObjectArrayList<>(WeaponPlatformInventory.CHIP_SLOT + 1);
    private ItemContainerContents source = ItemContainerContents.EMPTY;
    private int changedSlots;

    ItemStack get(int slot) {
        refresh();
        // Vanilla trims trailing empty slots from the container.
        return slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    void changed(int slot) {
        changedSlots |= 1 << slot;
    }

    void flush() {
        refresh();
        if (changedSlots == 0) return;
        source = ItemContainerContents.fromItems(items);
        platform.set(DEDataComponents.PLATFORM_CONTENTS, source);
        changedSlots = 0;
    }

    private void refresh() {
        var current = platform.getOrDefault(DEDataComponents.PLATFORM_CONTENTS, ItemContainerContents.EMPTY);
        if (current == source) return;

        // A shot callback can remove or replace a gun. Keep pending writes only for untouched slots.
        items.size(current.getSlots());
        int pending = 0;
        for (int slot = 0, bit = 1; slot < items.size(); slot++, bit <<= 1) {
            ItemStack item = current.getStackInSlot(slot);
            if ((changedSlots & bit) != 0 && ItemStack.matches(source.getStackInSlot(slot), item)) pending |= bit;
            else items.set(slot, item);
        }
        source = current;
        changedSlots = pending;
    }
}
