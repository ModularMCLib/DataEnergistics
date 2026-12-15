package com.fish_dan_.data_energistics.integration.ae.neoecoae.storage;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import cn.dancingsnow.neoecoae.api.storage.ECOStorageCells;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class MatrixExpansionGameTest {

    private MatrixExpansionGameTest() {}

    @TestHolder("eco_matrix_expansion_preserves_types_and_overflow_on_disenchant")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void ecoMatrixExpansionPreservesTypesAndOverflowOnDisenchant(GameTestHelper helper) {
        var expansion = helper.getLevel().registryAccess().holderOrThrow(ExpansionEnchantment.KEY);
        var stack = matrix("eco_item_storage_cell_16m");
        helper.assertTrue(stack.supportsEnchantment(expansion), "ECO item matrix must accept expansion");
        var inventory = ECOStorageCells.getCellInventory(stack, null);
        long bytes = inventory.getTotalBytes();
        long types = inventory.getTotalItemTypes();
        var key = AEItemKey.of(Items.STONE);
        var source = IActionSource.empty();
        long originalLimit = inventory.insert(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
        stack.enchant(expansion, 5);
        helper.assertValueEqual(inventory.getTotalBytes(), bytes * 7, "Expanded matrix capacity");
        helper.assertValueEqual(inventory.getTotalItemTypes(), types, "Native matrix type limit");
        long amount = originalLimit + 1;
        helper.assertValueEqual(inventory.insert(key, amount, Actionable.MODULATE, source), amount, "Write above original limit");
        inventory.persist();
        var copy = stack.copy();
        copy.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        var restored = ECOStorageCells.getCellInventory(copy, null);
        helper.assertValueEqual(restored.getTotalBytes(), bytes, "Restored byte capacity");
        helper.assertValueEqual(restored.insert(key, 1, Actionable.MODULATE, source), 0L, "No insert while over capacity");
        helper.assertValueEqual(restored.extract(key, amount, Actionable.MODULATE, source), amount, "Recover all stored items");
        helper.assertTrue(matrix("eco_fluid_storage_cell_256m").supportsEnchantment(expansion), "ECO fluid matrix must accept expansion");
        helper.assertTrue(!matrix("eco_bulk_item_cell_16m").supportsEnchantment(expansion), "Unbounded bulk matrix must stay excluded");
        helper.succeed();
    }

    private static ItemStack matrix(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("neoecoae", path)).orElseThrow().getDefaultInstance();
    }
}
