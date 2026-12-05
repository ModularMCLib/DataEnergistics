package com.fish_dan_.data_energistics.integration.viewer.xei.recipe;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.core.definitions.AEBlocks;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.List;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExpansionAnvilRecipeViewGameTest {

    private ExpansionAnvilRecipeViewGameTest() {}

    @TestHolder("expansion_anvil_viewer_recipes")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void energyCellRecipePreviewsAgreeWithVanillaAnvil(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var recipes = ExpansionAnvilRecipeView.fromRegistry(registry);
        helper.assertTrue(recipes.stream().allMatch(recipe -> ExpansionAnvilRecipeView.isEnergyCell(recipe.baseInput())),
                "Only AE energy cells should appear in the Expansion anvil previews");
        helper.assertValueEqual((int) recipes.stream().map(ExpansionAnvilRecipeView::id).distinct().count(), recipes.size(),
                "Every Expansion anvil preview needs its own ID");

        var anvil = new AnvilMenu(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory());
        for (var item : List.of(AEBlocks.ENERGY_CELL.asItem(), AEBlocks.DENSE_ENERGY_CELL.asItem(), DEItems.DATA_ENERGY_CELL.get())) {
            var previews = recipes.stream().filter(recipe -> recipe.item() == item).toList();
            helper.assertValueEqual(previews.stream().map(ExpansionAnvilRecipeView::level).toList(), List.of(1, 2, 3, 4, 5),
                    "Each energy cell needs an anvil preview from Expansion I through V");
            for (var preview : previews) {
                anvil.getSlot(0).set(preview.baseInput());
                anvil.getSlot(1).set(preview.book());
                var actual = anvil.getSlot(2).getItem();
                var shown = preview.output();
                helper.assertTrue(actual.is(shown.getItem()), "The preview shows the same energy cell as the real anvil");
                helper.assertValueEqual(ExpansionEnchantment.level(actual), preview.level(), "The shown book must work in the real anvil");
                helper.assertValueEqual(ExpansionEnchantment.level(shown), preview.level(), "The preview must show the applied enchantment");
            }
        }
        helper.succeed();
    }
}
