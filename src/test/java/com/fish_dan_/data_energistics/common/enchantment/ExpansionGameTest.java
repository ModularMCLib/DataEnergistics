package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEItems;

import appeng.api.config.Actionable;
import appeng.block.networking.EnergyCellBlockItem;
import appeng.blockentity.networking.EnergyCellBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import java.util.Arrays;
import java.util.Optional;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExpansionGameTest {

    private static final BlockPos STORAGE = new BlockPos(2, 2, 2);

    private ExpansionGameTest() {}

    @TestHolder("expansion_enchanting_and_swamp_trades")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void expansionAppearsInTableAndOnlySwampLibrarianTrades(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var enchantments = registries.registryOrThrow(Registries.ENCHANTMENT);
        var expansion = enchantments.getHolderOrThrow(ExpansionEnchantment.KEY);
        helper.assertValueEqual(expansion.value().getMaxLevel(), 5, "Expansion maximum level");
        helper.assertTrue(expansion.is(EnchantmentTags.IN_ENCHANTING_TABLE), "Expansion must be in the enchanting table pool");
        helper.assertTrue(!expansion.is(EnchantmentTags.TRADEABLE), "Expansion must be absent from the global trade pool");
        helper.assertTrue(expansion.is(EnchantmentTags.TRADES_SWAMP_COMMON), "The rebalance pool must include Expansion for swamp librarians");

        var random = RandomSource.create(31);
        var pool = enchantments.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
        boolean foundBook = false;
        for (int i = 0; i < 256 && !foundBook; i++) {
            ItemStack book = EnchantmentHelper.enchantItem(random, new ItemStack(Items.BOOK), 30, registries, Optional.of(pool));
            foundBook = book.is(Items.ENCHANTED_BOOK) && EnchantmentHelper.getEnchantmentsForCrafting(book).getLevel(expansion) > 0;
        }
        helper.assertTrue(foundBook, "Level-30 enchanting must be able to produce an Expansion book");
        ItemStack energyCell = DEItems.DATA_ENERGY_CELL.toStack();
        helper.assertTrue(energyCell.isEnchantable() && energyCell.isPrimaryItemFor(expansion), "Expansion must work directly at the enchanting table");
        helper.assertTrue(!DEItems.ME_VACUUM.toStack().supportsEnchantment(expansion), "Powered tools must not support Expansion");

        var listing = Arrays.stream(VillagerTrades.TRADES.get(VillagerProfession.LIBRARIAN).get(1))
                .filter(VillagerTrades.EnchantBookForEmeralds.class::isInstance).findFirst().orElseThrow();
        var librarian = helper.spawnWithNoFreeWill(EntityType.VILLAGER, STORAGE);
        librarian.setVillagerData(new VillagerData(VillagerType.SWAMP, VillagerProfession.LIBRARIAN, 1));
        boolean foundMaxLevel = false;
        for (int i = 0; i < 512 && !foundMaxLevel; i++) {
            var result = listing.getOffer(librarian, random).getResult();
            foundMaxLevel = EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(expansion) == 5;
        }
        helper.assertTrue(foundMaxLevel, "A swamp librarian must be able to sell Expansion V");
        librarian.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 1));
        for (int i = 0; i < 512; i++) {
            var result = listing.getOffer(librarian, random).getResult();
            helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(expansion), 0,
                    "A plains librarian cannot sell Expansion");
        }
        helper.succeed();
    }

    @TestHolder("expansion_ae_cell_round_trip")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void enchantedAeCellPreservesChargeAndLevelAcrossPlacementReloadAndDrop(GameTestHelper helper) {
        var item = DEItems.DATA_ENERGY_CELL.get();
        var registries = helper.getLevel().registryAccess();
        double base = item.getAEMaxPower(new ItemStack(item));
        for (int level = 1; level <= 5; level++) {
            double capacity = base + base * 15 * level / 100;
            var stack = enchanted(helper, new ItemStack(item), level);
            helper.assertTrue(Math.abs(item.getAEMaxPower(stack) - capacity) < 0.001, "Unexpected AE capacity at level " + level);
        }
        var expansion = registries.registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(ExpansionEnchantment.KEY);
        var book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(expansion, 5));
        var anvil = new AnvilMenu(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory());
        anvil.getSlot(0).set(new ItemStack(item));
        anvil.getSlot(1).set(book);
        var levelFive = anvil.getSlot(2).getItem().copy();
        helper.assertValueEqual(ExpansionEnchantment.level(levelFive), 5, "Vanilla anvil must apply Expansion V");
        anvil.getSlot(0).set(levelFive);
        helper.assertValueEqual(ExpansionEnchantment.level(anvil.getSlot(2).getItem()), 5, "Vanilla anvil is still capped at level V");
        var limited = DigitalAnvilCalculation.calculate(levelFive, book, "", 0, 0).output();
        helper.assertValueEqual(ExpansionEnchantment.level(limited), 5, "Digital anvil needs the level restriction research for Expansion VI");

        int unrestrictedLevels = DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask();
        var maximum = DigitalAnvilCalculation.calculate(levelFive, ItemStack.EMPTY, "", unrestrictedLevels, 255).output();
        helper.assertValueEqual(ExpansionEnchantment.level(maximum), 255, "Expansion honors the digital anvil level limit");
        helper.assertValueEqual(item.getAEMaxPower(maximum), base * 39.25, "Expansion 255 item capacity");
        var stack = DigitalAnvilCalculation.calculate(levelFive, book, "", unrestrictedLevels, 0).output();
        helper.assertValueEqual(ExpansionEnchantment.level(stack), 6, "Upgraded digital anvil can merge Expansion V into VI");
        double expected = base * 1.90;
        helper.assertValueEqual(item.injectAEPower(stack, expected + 50, Actionable.MODULATE), 50.0, "Item charge overflow");
        place(helper, stack);

        var block = DEBlocks.DATA_ENERGY_CELL.get();
        var cell = (EnergyCellBlockEntity) helper.getBlockEntity(STORAGE);
        helper.assertValueEqual(cell.getAEMaxPower(), expected, "Placed cell capacity");
        helper.assertValueEqual(cell.getAECurrentPower(), expected, "Placing the item must not clip expanded charge");
        var saved = cell.saveWithoutMetadata(registries);
        helper.setBlock(STORAGE, Blocks.AIR);
        helper.setBlock(STORAGE, block);
        var restored = (EnergyCellBlockEntity) helper.getBlockEntity(STORAGE);
        helper.assertValueEqual(restored.getAEMaxPower(), base, "Unenchanted cell capacity");
        var legacy = saved.copy();
        legacy.putInt(ExpansionEnchantment.LEVEL_TAG, 5);
        legacy.putDouble("internalCurrentPower", base * 1.75);
        restored.loadWithComponents(legacy, registries);
        helper.assertValueEqual(restored.getAEMaxPower(), expected, "Saved item components must recover a previously clipped level");
        helper.assertValueEqual(restored.getAECurrentPower(), base * 1.75, "Migration preserves the charge stored by the old version");

        restored.loadWithComponents(saved, registries);
        helper.assertValueEqual(restored.getAECurrentPower(), expected, "Loading the block must not clip expanded charge");
        var drop = storageDrop(helper, block);
        helper.assertValueEqual(ExpansionEnchantment.level(drop), 6, "Dismantled cell level");
        helper.assertValueEqual(item.getAECurrentPower(drop), expected, "Dismantled cell charge");

        var menu = new GrindstoneMenu(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory());
        menu.getSlot(0).set(drop);
        var cleaned = menu.getSlot(2).getItem();
        helper.assertTrue(cleaned.getItem() instanceof EnergyCellBlockItem, "Grindstone output must still be a cell");
        helper.assertValueEqual(ExpansionEnchantment.level(cleaned), 0, "Grindstone must remove Expansion");
        helper.assertValueEqual(item.getAECurrentPower(cleaned), base, "Grindstone must clip charge to the base capacity");
        helper.succeed();
    }

    @TestHolder("expansion_mekanism_cube_round_trip")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void mekanismEnergyCubePreservesExpandedChargeAndUsesNativeRate(GameTestHelper helper) {
        checkFeStorage(helper, "mekanism", "basic_energy_cube");
        helper.succeed();
    }

    @TestHolder("expansion_oritech_storage_round_trip")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void oritechStoragePreservesExpandedChargeAndUsesNativeRate(GameTestHelper helper) {
        checkFeStorage(helper, "oritech", "small_storage_block");
        helper.succeed();
    }

    private static void checkFeStorage(GameTestHelper helper, String mod, String path) {
        if (!ModList.get().isLoaded(mod)) return;

        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(mod, path));
        place(helper, new ItemStack(block));
        Direction inputSide = Arrays.stream(Direction.values()).filter(side -> {
            var storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(STORAGE), side);
            return storage != null && storage.receiveEnergy(10_000, true) > 0;
        }).findFirst().orElseThrow(() -> new IllegalStateException("The placed " + mod + " storage has no input side"));
        var baseStorage = feStorage(helper, inputSide);
        int base = baseStorage.getMaxEnergyStored();
        int offered = Math.min(base / 2, 500_000);
        int accepted = baseStorage.receiveEnergy(offered, true);
        helper.assertTrue(base > 0 && accepted > 0, "The unenchanted storage must accept FE");
        helper.setBlock(STORAGE, Blocks.AIR);

        var levelFive = enchanted(helper, new ItemStack(block), 5);
        var stack = DigitalAnvilCalculation.calculate(levelFive, ItemStack.EMPTY, "", DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask(), 1).output();
        helper.assertValueEqual(ExpansionEnchantment.level(stack), 6, "Upgraded digital anvil can boost Expansion to VI");
        int expanded = (int) ((long) base * 28 / 10);
        var itemStorage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(itemStorage != null, "Storage block item must accept FE");
        helper.assertValueEqual(itemStorage.getMaxEnergyStored(), expanded, "Enchanted item FE capacity");
        place(helper, stack);
        var placed = feStorage(helper, inputSide);
        helper.assertValueEqual(placed.getMaxEnergyStored(), expanded, "Expanded block FE capacity");
        helper.assertValueEqual(placed.receiveEnergy(offered, true), accepted, "Expansion must preserve native transfer rate");
        helper.assertValueEqual(placed.getEnergyStored(), 0, "Simulated FE insert must not charge the block");
        for (int remaining = expanded; remaining > 0;) {
            int inserted = placed.receiveEnergy(remaining, false);
            helper.assertTrue(inserted > 0, "Expanded storage must accept charge beyond its base capacity");
            remaining -= inserted;
        }
        helper.assertValueEqual(placed.receiveEnergy(offered, false), 0, "A full expanded storage must refuse more FE");

        var registries = helper.getLevel().registryAccess();
        var entity = helper.getBlockEntity(STORAGE);
        var state = entity.getBlockState();
        var saved = entity.saveWithoutMetadata(registries);
        helper.setBlock(STORAGE, Blocks.AIR);
        helper.setBlock(STORAGE, state);
        helper.getBlockEntity(STORAGE).loadWithComponents(saved, registries);
        helper.assertValueEqual(feStorage(helper, inputSide).getEnergyStored(), expanded, "Saved FE must be restored before clipping");
        var drop = storageDrop(helper, block);
        helper.assertValueEqual(ExpansionEnchantment.level(drop), 6, "FE drop enchantment");
        helper.setBlock(STORAGE, Blocks.AIR);
        place(helper, drop);
        helper.assertValueEqual(feStorage(helper, inputSide).getEnergyStored(), expanded, "Stored FE must survive dismantling and replacement");
    }

    private static ItemStack enchanted(GameTestHelper helper, ItemStack stack, int level) {
        var registries = helper.getLevel().registryAccess();
        stack.enchant(registries.registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(ExpansionEnchantment.KEY), level);
        return stack;
    }

    private static void place(GameTestHelper helper, ItemStack stack) {
        var context = new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(STORAGE), Direction.NORTH, stack, Direction.UP);
        helper.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Storage block item must be placed");
    }

    private static IEnergyStorage feStorage(GameTestHelper helper, Direction inputSide) {
        var storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(STORAGE), inputSide);
        helper.assertTrue(storage != null, "The storage block must expose its FE capability");
        return storage;
    }

    private static ItemStack storageDrop(GameTestHelper helper, Block block) {
        var entity = helper.getBlockEntity(STORAGE);
        return Block.getDrops(entity.getBlockState(), helper.getLevel(), entity.getBlockPos(), entity).stream()
                .filter(stack -> stack.getItem() instanceof BlockItem item && item.getBlock() == block)
                .findFirst().orElseThrow(() -> new IllegalStateException("The storage block did not drop its original item"));
    }
}
