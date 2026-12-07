package com.fish_dan_.data_energistics.common.enchantment.phaseswap;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.function.Consumer;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class PhaseSwapFishingLoot {

    private static final int BOOK_WEIGHT = 1;

    private PhaseSwapFishingLoot() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLootTableLoad(LootTableLoadEvent event) {
        if (BuiltInLootTables.FISHING_TREASURE.equals(event.getKey())) {
            ((TreasureTable) event.getTable()).dataEnergistics$enablePhaseSwapBook();
        }
    }

    public static boolean trySelectBook(LootContext context, int poolWeight, Consumer<ItemStack> output) {
        var enchantment = context.getLevel().registryAccess().holder(PhaseSwapEnchantment.KEY);
        double chance = (double) BOOK_WEIGHT / (poolWeight + (long) BOOK_WEIGHT);
        if (enchantment.isEmpty() || context.getRandom().nextDouble() >= chance) return false;
        output.accept(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment.get(), 1)));
        return true;
    }

    /** Locates the main pool of the loaded fishing treasure table during server resource reload. */
    public interface TreasureTable {

        /** Marks the first pool if the table has one. Called before the loaded loot table can be rolled. */
        void dataEnergistics$enablePhaseSwapBook();
    }

    /** Stores the additional entry on this pool instance so each server resource reload starts with fresh state. */
    public interface TreasurePool {

        /** Marks this pool for the additional weighted entry. Called by the parent table during resource reload. */
        void dataEnergistics$enablePhaseSwapBook();
    }
}
