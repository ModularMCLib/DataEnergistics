package com.fish_dan_.data_energistics.common.enchantment.archersinstinct;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchersInstinctLootGameTest {

    private ArchersInstinctLootGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void chestRollsSeventeenPercentPerWeaponAndFivePercentForTheBook(GameTestHelper helper) {
        var level = helper.getLevel();
        var tableKey = ResourceKey.create(Registries.LOOT_TABLE, Data_Energistics.id("gametest/archers_instinct_chest"));
        var table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
                .create(LootContextParamSets.CHEST);
        var enchantment = level.registryAccess().holderOrThrow(ArchersInstinctEnchantment.KEY);
        var power = level.registryAccess().holderOrThrow(Enchantments.POWER);

        var first = table.getRandomItems(params, new PercentRolls(16, 17, 4));
        ItemStack bow = first.stream().filter(stack -> stack.is(Items.BOW)).findFirst().orElseThrow();
        ItemStack crossbow = first.stream().filter(stack -> stack.is(Items.CROSSBOW)).findFirst().orElseThrow();
        helper.assertValueEqual(bow.getEnchantmentLevel(enchantment), 1, "Instinct on the bow with a roll of 16");
        helper.assertValueEqual(bow.getEnchantmentLevel(power), 2, "Power already present on the bow");
        helper.assertValueEqual(crossbow.getEnchantmentLevel(enchantment), 0, "Instinct on the crossbow with a roll of 17");
        var digitized = first.stream().filter(stack -> stack.is(DEItems.MATTER_CONVERGING_CROSSBOW.get())).findFirst().orElseThrow();
        helper.assertValueEqual(digitized.getTagEnchantments().getLevel(enchantment), 0, "Instinct stored on the digitized weapon from loot");
        helper.assertTrue(first.stream().anyMatch(stack -> stack.is(Items.ENCHANTED_BOOK) && EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(enchantment) == 1),
                "An independent book roll of 4 must add the Instinct I book");

        var second = table.getRandomItems(params, new PercentRolls(17, 16, 5));
        ItemStack secondCrossbow = second.stream().filter(stack -> stack.is(Items.CROSSBOW)).findFirst().orElseThrow();
        helper.assertValueEqual(secondCrossbow.getEnchantmentLevel(enchantment), 1, "Instinct on the crossbow with a roll of 16");
        helper.assertTrue(second.stream().noneMatch(stack -> stack.is(Items.ENCHANTED_BOOK)), "A book roll of 5 must not add a book");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void instinctStaysOutOfNonChestLootEnchantingAndTradePools(GameTestHelper helper) {
        var level = helper.getLevel();
        var tableKey = ResourceKey.create(Registries.LOOT_TABLE, Data_Energistics.id("gametest/archers_instinct_other"));
        var table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        var loot = table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY), new PercentRolls());
        var enchantment = level.registryAccess().holderOrThrow(ArchersInstinctEnchantment.KEY);

        helper.assertValueEqual(loot.size(), 1, "number of items in non-chest loot");
        helper.assertTrue(loot.getFirst().is(Items.BOW) && loot.getFirst().getEnchantmentLevel(enchantment) == 0,
                "A bow from a non-chest table must receive no Instinct roll");
        helper.assertValueEqual(enchantment.value().getMaxLevel(), 1, "Instinct maximum level");
        helper.assertFalse(enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE) || enchantment.is(EnchantmentTags.TRADEABLE),
                "Instinct is obtained through chest loot");
        helper.succeed();
    }

    private static final class PercentRolls extends LegacyRandomSource {

        private final int[] rolls;
        private int index;

        private PercentRolls(int... rolls) {
            super(0);
            this.rolls = rolls;
        }

        @Override
        public int nextInt(int bound) {
            if (bound != 100) return super.nextInt(bound);
            if (this.index >= this.rolls.length) throw new AssertionError("Unexpected percent roll in loot generation");
            return this.rolls[this.index++];
        }
    }
}
