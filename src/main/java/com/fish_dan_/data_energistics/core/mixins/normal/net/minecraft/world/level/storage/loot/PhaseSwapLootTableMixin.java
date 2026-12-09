package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.level.storage.loot;

import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapFishingLoot;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(LootTable.class)
public abstract class PhaseSwapLootTableMixin implements PhaseSwapFishingLoot.TreasureTable {

    @Shadow
    @Final
    private List<LootPool> pools;

    @Override
    public void dataEnergistics$enablePhaseSwapBook() {
        if (!pools.isEmpty()) {
            ((PhaseSwapFishingLoot.TreasurePool) (Object) pools.getFirst()).dataEnergistics$enablePhaseSwapBook();
        }
    }
}
