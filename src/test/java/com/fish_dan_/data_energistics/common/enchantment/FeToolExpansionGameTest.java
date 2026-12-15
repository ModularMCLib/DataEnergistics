package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class FeToolExpansionGameTest {

    private FeToolExpansionGameTest() {}

    @TestHolder("fe_expansion_scales_real_tool_capacity_and_charge_rates")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void feExpansionScalesRealToolCapacityAndChargeRates(GameTestHelper helper) {
        var expansion = helper.getLevel().registryAccess().holderOrThrow(ExpansionEnchantment.KEY);
        for (String id : List.of("mekanism:atomic_disassembler", "mekanism:energy_tablet", "mekanism:meka_tool", "oritech:hand_drill")) {
            var stack = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow().getDefaultInstance();
            helper.assertTrue(stack.supportsEnchantment(expansion), "Expansion on " + id);
            var original = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            helper.assertTrue(original != null, "FE capability on " + id);
            int capacity = original.getMaxEnergyStored();
            int input = original.receiveEnergy(Integer.MAX_VALUE, true);
            boolean extract = original.canExtract();
            helper.assertTrue(input > 0, "Base FE input on " + id);
            stack.enchant(expansion, 5);
            var storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            helper.assertValueEqual(storage.getMaxEnergyStored(), (int) Math.min(Integer.MAX_VALUE, capacity * 13L), "Capacity V on " + id);
            helper.assertValueEqual(storage.receiveEnergy(Integer.MAX_VALUE, false), input * 13, "Actual expanded input on " + id);
            helper.assertValueEqual(storage.canExtract(), extract, "Transfer permissions on " + id);
            if (id.equals("mekanism:energy_tablet")) {
                helper.assertValueEqual(storage.extractEnergy(Integer.MAX_VALUE, false), input * 13, "Tablet output");
            }
        }
        helper.succeed();
    }

    @TestHolder("component_energy_storage_tracks_expansion_changes_on_same_instance")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void componentEnergyStorageTracksExpansionChangesOnSameInstance(GameTestHelper helper) {
        var stack = new ItemStack(Items.IRON_PICKAXE);
        var storage = new ComponentEnergyStorage(stack, DataComponents.REPAIR_COST, 100, 40, 10);
        helper.assertValueEqual(storage.getMaxEnergyStored(), 100, "Base capacity");
        stack.enchant(helper.getLevel().registryAccess().holderOrThrow(ExpansionEnchantment.KEY), 1);
        helper.assertValueEqual(storage.getMaxEnergyStored(), 340, "Component capacity I");
        helper.assertValueEqual(storage.receiveEnergy(500, true), 136, "Component simulated input");
        helper.assertValueEqual(storage.getEnergyStored(), 0, "Simulated charge unchanged");
        helper.assertValueEqual(storage.receiveEnergy(500, false), 136, "Component input I");
        helper.assertValueEqual(storage.extractEnergy(500, false), 34, "Component output I");
        stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        helper.assertValueEqual(storage.getMaxEnergyStored(), 100, "Capacity after disenchanting");
        helper.assertValueEqual(storage.getEnergyStored(), 100, "Read after capacity decrease");
        helper.succeed();
    }
}
