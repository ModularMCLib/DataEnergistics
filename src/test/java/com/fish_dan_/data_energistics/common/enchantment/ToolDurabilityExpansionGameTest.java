package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversionPower;

import appeng.api.config.Actionable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class ToolDurabilityExpansionGameTest {

    private ToolDurabilityExpansionGameTest() {}

    @TestHolder("expansion_and_conversion_each_exclude_unbreaking_on_unrestricted_anvils")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void expansionAndConversionEachExcludeUnbreakingOnUnrestrictedAnvils(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var expansion = registries.holderOrThrow(ExpansionEnchantment.KEY);
        var conversion = registries.holderOrThrow(DurabilityConversion.KEY);
        var unbreaking = registries.holderOrThrow(Enchantments.UNBREAKING);
        int upgrades = DigitalAnvilUpgrade.UNRESTRICTED_TYPES.mask();
        helper.assertTrue(Enchantment.areCompatible(expansion, conversion), "Expansion must work with conversion");
        for (var custom : List.of(expansion, conversion)) {
            helper.assertTrue(!Enchantment.areCompatible(custom, unbreaking), "Vanilla Unbreaking conflict");
            for (var first : List.of(custom, unbreaking)) {
                var tool = new ItemStack(Items.IRON_PICKAXE);
                tool.enchant(first, 1);
                var book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(first == custom ? unbreaking : custom, 1));
                var result = DigitalAnvilCalculation.calculate(tool, book, "", upgrades, 0);
                helper.assertTrue(result.output().isEmpty(), "Unrestricted anvil must respect Unbreaking conflict");
            }
        }
        helper.succeed();
    }

    @TestHolder("expansion_includes_armor_and_elytra_without_enabling_conversion")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void expansionIncludesArmorAndElytraWithoutEnablingConversion(GameTestHelper helper) {
        var expansion = helper.getLevel().registryAccess().holderOrThrow(ExpansionEnchantment.KEY);
        for (var item : List.of(Items.DIAMOND_CHESTPLATE, Items.ELYTRA)) {
            var stack = new ItemStack(item);
            int base = stack.getMaxDamage();
            helper.assertTrue(stack.supportsEnchantment(expansion), "Expansion on " + item);
            helper.assertTrue(!DurabilityConversion.canConvert(stack), "Preserve conversion restrictions on " + item);
            stack.enchant(expansion, 1);
            helper.assertValueEqual(stack.getMaxDamage(), base * 2, "Expanded equipment durability");
            stack.setDamageValue(base + 2);
            stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            helper.assertValueEqual(stack.getDamageValue(), Math.ceilDiv(base + 2, 2), "Wear after removing expansion");
        }
        helper.assertTrue(!new ItemStack(Items.STONE).supportsEnchantment(expansion), "No expansion on plain blocks");
        helper.succeed();
    }

    @TestHolder("expansion_preserves_tool_wear_without_double_scaling_conversion")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void expansionPreservesToolWearWithoutDoubleScalingConversion(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var expansion = registries.holderOrThrow(ExpansionEnchantment.KEY);
        var conversion = registries.holderOrThrow(DurabilityConversion.KEY);
        var stack = new ItemStack(Items.IRON_PICKAXE);
        int base = stack.getMaxDamage();
        helper.assertTrue(stack.supportsEnchantment(expansion), "Pickaxe must accept expansion");
        stack.setDamageValue(base / 2);
        stack.enchant(expansion, 5);
        helper.assertValueEqual(stack.getMaxDamage(), base * 6, "Durability V");
        helper.assertValueEqual(stack.getDamageValue(), base * 3, "Half worn after expansion");
        helper.assertValueEqual(stack.getBarWidth(), 7, "Half durability bar");
        stack.enchant(conversion, 1);
        helper.assertValueEqual(stack.getMaxDamage(), base, "Conversion replaces durability expansion");
        helper.assertValueEqual(DurabilityConversion.chargeCapacity(stack), base * 70.0, "Conversion V capacity");
        helper.assertValueEqual(DurabilityConversion.storedCharge(stack), base * 35.0, "Half charge");
        EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.set(conversion, 0));
        helper.assertValueEqual(stack.getDamageValue(), base * 3, "Unconverted damage");
        stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        helper.assertValueEqual(stack.getDamageValue(), base / 2, "Original wear restored");
        stack.set(DataComponents.MAX_DAMAGE, Integer.MAX_VALUE / 2 + 1);
        stack.enchant(expansion, 1);
        helper.assertValueEqual(stack.getMaxDamage(), Integer.MAX_VALUE, "Durability saturation");
        helper.succeed();
    }

    @TestHolder("expansion_keeps_converted_charge_and_limits_both_charging_paths")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void expansionKeepsConvertedChargeAndLimitsBothChargingPaths(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var expansion = registries.holderOrThrow(ExpansionEnchantment.KEY);
        var stack = new ItemStack(Items.IRON_PICKAXE);
        stack.enchant(registries.holderOrThrow(DurabilityConversion.KEY), 1);
        var power = DurabilityConversionPower.INSTANCE;
        double original = power.getAECurrentPower(stack);
        stack.enchant(expansion, 1);
        double maximum = original * 2.2;
        helper.assertValueEqual(power.getAEMaxPower(stack), maximum, "Converted capacity I");
        helper.assertValueEqual(power.getAECurrentPower(stack), original, "No free charge");
        helper.assertValueEqual(power.injectAEPower(stack, maximum, Actionable.SIMULATE), original, "AE simulated overflow");
        var fe = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(fe != null, "Converted FE interface");
        int accepted = fe.receiveEnergy(Integer.MAX_VALUE, true);
        helper.assertTrue(accepted > 0, "Additional FE capacity");
        helper.assertValueEqual(power.getAECurrentPower(stack), original, "Simulation must preserve energy");
        helper.assertValueEqual(fe.receiveEnergy(Integer.MAX_VALUE, false), accepted, "Actual FE input");
        helper.assertValueEqual(power.getAECurrentPower(stack), maximum, "Charge at limit");
        helper.assertValueEqual(fe.receiveEnergy(1, false), 0, "Reject excess FE");
        DurabilityConversion.replaceWear(stack, 1);
        helper.assertValueEqual(power.getAECurrentPower(stack), maximum - 10, "Unchanged energy cost");
        EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.set(expansion, 0));
        helper.assertValueEqual(power.getAECurrentPower(stack), original, "Clamp on removal");
        stack.enchant(expansion, 1);
        helper.assertValueEqual(power.getAECurrentPower(stack), original, "No hidden charge after reapplication");
        helper.succeed();
    }
}
