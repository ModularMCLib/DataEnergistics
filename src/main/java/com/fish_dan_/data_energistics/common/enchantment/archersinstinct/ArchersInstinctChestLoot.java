package com.fish_dan_.data_energistics.common.enchantment.archersinstinct;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public final class ArchersInstinctChestLoot extends LootModifier {

    public static final MapCodec<ArchersInstinctChestLoot> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(Codec.intRange(0, 100).fieldOf("book_chance_percent").forGetter(loot -> loot.bookChance))
            .and(Codec.intRange(0, 100).fieldOf("weapon_chance_percent").forGetter(loot -> loot.weaponChance))
            .apply(instance, ArchersInstinctChestLoot::new));

    private final int bookChance;
    private final int weaponChance;

    private ArchersInstinctChestLoot(LootItemCondition[] conditions, int bookChance, int weaponChance) {
        super(conditions);
        this.bookChance = bookChance;
        this.weaponChance = weaponChance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        var level = context.getLevel();
        var tableKey = ResourceKey.create(Registries.LOOT_TABLE, context.getQueriedLootTableId());
        var table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        if (table.getParamSet() != LootContextParamSets.CHEST) return generatedLoot;

        var registered = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(ArchersInstinctEnchantment.KEY);
        if (registered.isEmpty()) return generatedLoot;

        var enchantment = registered.get();
        var random = context.getRandom();
        for (ItemStack stack : generatedLoot) {
            if (enchantment.value().isSupportedItem(stack) && stack.supportsEnchantment(enchantment) && random.nextInt(100) < this.weaponChance) {
                stack.enchant(enchantment, 1);
            }
        }
        if (random.nextInt(100) < this.bookChance) {
            generatedLoot.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1)));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<ArchersInstinctChestLoot> codec() {
        return CODEC;
    }
}
