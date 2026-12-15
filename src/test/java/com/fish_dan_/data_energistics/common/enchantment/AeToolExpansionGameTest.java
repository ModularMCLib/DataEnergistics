package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;

import appeng.api.config.Actionable;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.core.definitions.AEItems;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class AeToolExpansionGameTest {

    private AeToolExpansionGameTest() {}

    @TestHolder("ae_tool_expansion_changes_actual_charge_limit_once")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void aeToolExpansionChangesActualChargeLimitOnce(GameTestHelper helper) {
        var expansion = helper.getLevel().registryAccess().holderOrThrow(ExpansionEnchantment.KEY);
        for (var stack : List.of(AEItems.WIRELESS_TERMINAL.stack(), AEItems.ENTROPY_MANIPULATOR.stack(), DEItems.ME_VACUUM.toStack())) {
            var power = (IAEItemPowerStorage) stack.getItem();
            double base = power.getAEMaxPower(stack);
            helper.assertTrue(stack.supportsEnchantment(expansion), "Expansion on " + stack);
            stack.enchant(expansion, 5);
            helper.assertValueEqual(power.getAEMaxPower(stack), base * 7, "AE capacity V");
            power.injectAEPower(stack, base * 8, Actionable.MODULATE);
            helper.assertValueEqual(power.getAECurrentPower(stack), base * 7, "Expanded charge limit");
            stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            helper.assertValueEqual(power.getAECurrentPower(stack), base, "Stored charge after disenchanting");
        }
        helper.succeed();
    }
}
