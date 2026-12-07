package com.fish_dan_.data_energistics.common.enchantment.loot;

import com.fish_dan_.data_energistics.common.enchantment.archersinstinct.ArchersInstinctEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public final class ChestEnchantmentLoot extends LootModifier {

    public static final MapCodec<ChestEnchantmentLoot> CODEC = codec(ResourceKey.codec(Registries.ENCHANTMENT).fieldOf("enchantment"));

    // The original Archer's Instinct serializer remains readable for existing datapacks.
    public static final MapCodec<ChestEnchantmentLoot> ARCHERS_INSTINCT_CODEC = codec(MapCodec.unit(ArchersInstinctEnchantment.KEY));

    private final ResourceKey<Enchantment> enchantment;
    private final int bookChance;
    private final int weaponChance;

    private ChestEnchantmentLoot(LootItemCondition[] conditions, ResourceKey<Enchantment> enchantment, int bookChance, int weaponChance) {
        super(conditions);
        this.enchantment = enchantment;
        this.bookChance = bookChance;
        this.weaponChance = weaponChance;
    }

    private static MapCodec<ChestEnchantmentLoot> codec(MapCodec<ResourceKey<Enchantment>> enchantmentCodec) {
        return RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
                .and(enchantmentCodec.forGetter(loot -> loot.enchantment))
                .and(Codec.intRange(0, 100).fieldOf("book_chance_percent").forGetter(loot -> loot.bookChance))
                .and(Codec.intRange(0, 100).fieldOf("weapon_chance_percent").forGetter(loot -> loot.weaponChance))
                .apply(instance, ChestEnchantmentLoot::new));
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        var level = context.getLevel();
        var tableKey = ResourceKey.create(Registries.LOOT_TABLE, context.getQueriedLootTableId());
        var table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        if (table.getParamSet() != LootContextParamSets.CHEST) return generatedLoot;

        var registered = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(this.enchantment);
        if (registered.isEmpty()) return generatedLoot;

        var enchantment = registered.get();
        var random = context.getRandom();
        boolean archersInstinct = this.enchantment.equals(ArchersInstinctEnchantment.KEY);
        boolean durabilityConversion = this.enchantment.equals(DurabilityConversion.KEY);
        for (ItemStack stack : generatedLoot) {
            boolean eligible = durabilityConversion ? DurabilityConversion.canConvert(stack) : stack.is(enchantment.value().definition().supportedItems());
            if (eligible && stack.supportsEnchantment(enchantment)
                    && (archersInstinct || EnchantmentHelper.isEnchantmentCompatible(stack.getTagEnchantments().keySet(), enchantment))
                    && random.nextInt(100) < this.weaponChance) {
                stack.enchant(enchantment, 1);
            }
        }
        if (random.nextInt(100) < this.bookChance) {
            generatedLoot.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1)));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<ChestEnchantmentLoot> codec() {
        return this.enchantment.equals(ArchersInstinctEnchantment.KEY) ? ARCHERS_INSTINCT_CODEC : CODEC;
    }
}
