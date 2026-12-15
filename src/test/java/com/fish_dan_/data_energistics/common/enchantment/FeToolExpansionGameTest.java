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
        for (String id : List.of("mekanism:atomic_disassembler", "mekanism:energy_tablet", "mekanism:meka_tool",
                "mekanism:basic_energy_cube", "oritech:hand_drill", "oritech:small_storage_block")) {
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
            int expectedInput = (int) Math.min(Integer.MAX_VALUE, input * 13L);
            helper.assertValueEqual(storage.receiveEnergy(Integer.MAX_VALUE, false), expectedInput, "Actual expanded input on " + id);
            helper.assertValueEqual(storage.canExtract(), extract, "Transfer permissions on " + id);
            if (id.equals("mekanism:energy_tablet")) {
                helper.assertValueEqual(storage.extractEnergy(Integer.MAX_VALUE, false), expectedInput, "Tablet output");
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

    @TestHolder("portable_fe_expansion_persists_native_charge_and_clamps_after_removal")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void portableFeExpansionPersistsNativeChargeAndClampsAfterRemoval(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var expansion = registries.holderOrThrow(ExpansionEnchantment.KEY);
        for (String id : List.of("mekanism:energy_tablet", "mekanism:basic_energy_cube", "oritech:hand_drill", "oritech:small_storage_block")) {
            var stack = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow().getDefaultInstance();
            int capacity = stack.getCapability(Capabilities.EnergyStorage.ITEM).getMaxEnergyStored();
            stack.enchant(expansion, 1);

            int target = capacity * 2;
            int stored = 0;
            for (int transfer = 0; transfer < 4096 && stored < target; transfer++) {
                var storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                int accepted = storage.receiveEnergy(target - stored, false);
                helper.assertTrue(accepted > 0, "Expanded capacity remains writable on " + id);
                stored += accepted;
            }
            helper.assertValueEqual(stored, target, "Charged beyond original capacity on " + id);
            var reloaded = ItemStack.parse(registries, stack.save(registries)).orElseThrow();
            helper.assertValueEqual(reloaded.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored(), target,
                    "Expanded charge survives serialization on " + id);
            reloaded.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            helper.assertValueEqual(reloaded.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored(), capacity,
                    "Excess charge is clamped on " + id);
            reloaded.enchant(expansion, 1);
            helper.assertValueEqual(reloaded.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored(), capacity,
                    "Reapplying expansion does not restore excess charge on " + id);
        }
        helper.succeed();
    }
}
