package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.item.powered.MatterConvergingCrossbowItem;
import com.fish_dan_.data_energistics.common.item.powered.MatterConvergingCrossbowMode;
import com.fish_dan_.data_energistics.common.item.powered.cannon.storage.MountedAmmoCells;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SplittingEnchantmentGameTest {

    private SplittingEnchantmentGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void splittingOnePreservesTippedArrowsAndConsumesOneArrow(GameTestHelper helper) {
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(splitting(helper), 1);
        ItemStack ammo = new ItemStack(Items.TIPPED_ARROW, 2);
        ammo.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.POISON));
        Player shooter = shooter(helper, bow, ammo);

        helper.assertTrue(bow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND).getResult().consumesAction(), "The bow must start drawing");
        bow.releaseUsing(helper.getLevel(), shooter, bow.getUseDuration(shooter) - 20);

        var arrows = helper.getEntities(EntityType.ARROW);
        assertArrowPickupCounts(helper, arrows, 1, 0, 1);
        helper.assertTrue(ammo.getCount() == 1 && bow.getDamageValue() == 1, "The bow must use one arrow and one point of durability");
        for (var arrow : arrows) {
            var contents = arrow.getPickupItemStackOrigin().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            helper.assertTrue(arrow.getPickupItemStackOrigin().is(Items.TIPPED_ARROW) && contents.is(Potions.POISON),
                    "Both arrows must retain the poison-tipped ammunition");
            boolean isCopy = arrow.pickup == AbstractArrow.Pickup.DISALLOWED;
            arrow.deflect(ProjectileDeflection.REVERSE, shooter, shooter, true);
            arrow.setNoPhysics(true);
            arrow.playerTouch(shooter);
            helper.assertTrue(arrow.isAlive() == isCopy, "Only the original arrow can be picked up after deflection");
            arrow.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingFiveFiresSixSpectralArrows(GameTestHelper helper) {
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(splitting(helper), 5);
        Player shooter = shooter(helper, bow, new ItemStack(Items.SPECTRAL_ARROW));

        bow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        bow.releaseUsing(helper.getLevel(), shooter, bow.getUseDuration(shooter) - 20);

        assertArrowPickupCounts(helper, helper.getEntities(EntityType.SPECTRAL_ARROW), 1, 0, 5);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingOneAndMultishotFireSixArrows(GameTestHelper helper) {
        fireMultishotCrossbow(helper, new ItemStack(Items.ARROW, 2), 1);
        assertArrowPickupCounts(helper, helper.getEntities(EntityType.ARROW), 1, 2, 3);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingFiveAndMultishotFireEighteenArrows(GameTestHelper helper) {
        fireMultishotCrossbow(helper, new ItemStack(Items.ARROW, 2), 5);
        assertArrowPickupCounts(helper, helper.getEntities(EntityType.ARROW), 1, 2, 15);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingLeavesMultishotFireworksAtThree(GameTestHelper helper) {
        fireMultishotCrossbow(helper, new ItemStack(Items.FIREWORK_ROCKET, 2), 5);
        helper.assertEntitiesPresent(EntityType.FIREWORK_ROCKET, 3);
        helper.assertEntityNotPresent(EntityType.ARROW);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingAppliesToEntropyThreadBowWithoutExtraBolts(GameTestHelper helper) {
        var item = DEItems.MATTER_CONVERGING_CROSSBOW.get();
        var mode = MatterConvergingCrossbowMode.CROSSBOW;
        ItemStack bow = new ItemStack(item);
        bow.set(DEDataComponents.MATTER_CONVERGING_CROSSBOW_MODE.get(), mode.id());
        bow.set(DEDataComponents.RESEARCH_UPGRADES.get(), ItemResearchUpgrades.EMPTY.with(mode.researchId()));
        bow.enchant(helper.getLevel().registryAccess().holderOrThrow(Enchantments.MULTISHOT), 1);
        var splitting = splitting(helper);
        Player shooter = shooter(helper, bow, ItemStack.EMPTY);
        AnvilMenu anvil = new AnvilMenu(1, shooter.getInventory());
        anvil.getSlot(0).set(bow);
        anvil.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(splitting, 5)));
        bow = anvil.getSlot(2).getItem().copy();
        helper.assertValueEqual(bow.getEnchantmentLevel(splitting), 5, "Splitting level on the entropy thread bow");
        shooter.setItemInHand(InteractionHand.MAIN_HAND, bow);

        MountedAmmoCells.setCells(bow, ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, ItemStack.EMPTY, AEItems.ITEM_CELL_1K.stack())));
        item.injectAEPower(bow, 1_000, Actionable.MODULATE);
        AEItemKey matterBall = AEItemKey.of(AEItems.MATTER_BALL.asItem());
        long inserted = MountedAmmoCells.insert(bow, mode, matterBall, 2, IActionSource.empty(), Actionable.MODULATE);
        helper.assertValueEqual(inserted, 2L, "initial ammunition in the mounted cell");

        item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        item.releaseUsing(bow, helper.getLevel(), shooter, bow.getUseDuration(shooter) - MatterConvergingCrossbowItem.getChargeDuration(bow, shooter));
        shooter.stopUsingItem();
        helper.assertTrue(bow.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).getItems().size() == 3,
                "Multishot must load three bolts");
        helper.assertValueEqual(MountedAmmoCells.amount(bow, mode, matterBall), 1L, "ammunition remaining after loading");
        helper.assertValueEqual(item.getAECurrentPower(bow), 800.0D, "energy remaining after loading");
        item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);

        var bolts = helper.getEntities(DEEntities.MATTER_CONVERGING_BOLT.get());
        helper.assertValueEqual(bolts.size(), 3, "bolts fired by Multishot with Splitting V");
        helper.assertValueEqual(MountedAmmoCells.amount(bow, mode, matterBall), 1L, "ammunition remaining after firing");
        helper.assertValueEqual(item.getAECurrentPower(bow), 800.0D, "energy remaining after firing");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void enchantingTableCanOfferSplittingFiveOnABook(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var enchantment = registry.getHolderOrThrow(SplittingEnchantment.KEY);
        var available = registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
        var results = EnchantmentHelper.getAvailableEnchantmentResults(30, new ItemStack(Items.BOOK), available.stream());
        helper.assertTrue(results.stream().anyMatch(result -> result.enchantment.equals(enchantment) && result.level == 5),
                "Splitting V must be available for a book at enchanting power 30");
        helper.assertTrue(enchantment.value().getMaxLevel() == 5, "The enchantment maximum must be V");
        helper.assertTrue(new ItemStack(Items.BOW).isPrimaryItemFor(enchantment), "The enchanting table must offer Splitting on bows");
        helper.assertTrue(new ItemStack(Items.CROSSBOW).isPrimaryItemFor(enchantment), "The enchanting table must offer Splitting on crossbows");
        helper.assertTrue(new ItemStack(DEItems.MATTER_CONVERGING_CROSSBOW.get()).isPrimaryItemFor(enchantment),
                "The enchanting table must offer Splitting on the entropy thread bow");
        helper.assertFalse(new ItemStack(Items.TRIDENT).supportsEnchantment(enchantment), "Tridents must reject Splitting");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void onlySavannaLibrariansOfferSplittingBooks(GameTestHelper helper) {
        Villager savanna = helper.spawn(EntityType.VILLAGER, 1, 1, 1);
        savanna.setVillagerData(new VillagerData(VillagerType.SAVANNA, VillagerProfession.LIBRARIAN, 1));
        Villager plains = helper.spawn(EntityType.VILLAGER, 3, 1, 3);
        plains.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 1));

        var enchantment = splitting(helper);
        var standard = VillagerTrades.TRADES.get(VillagerProfession.LIBRARIAN).get(1);
        var experimental = VillagerTrades.EXPERIMENTAL_TRADES.get(VillagerProfession.LIBRARIAN).get(1);
        helper.assertTrue(highestOfferedLevel(savanna, standard, enchantment) == 5 && highestOfferedLevel(savanna, experimental, enchantment) == 5,
                "Savanna librarian trades must offer Splitting through V in both trade modes");
        helper.assertTrue(highestOfferedLevel(plains, standard, enchantment) == 0 && highestOfferedLevel(plains, experimental, enchantment) == 0,
                "Plains librarian trades must not offer Splitting");
        helper.succeed();
    }

    private static Holder<Enchantment> splitting(GameTestHelper helper) {
        return helper.getLevel().registryAccess().holderOrThrow(SplittingEnchantment.KEY);
    }

    private static Player shooter(GameTestHelper helper, ItemStack weapon, ItemStack ammo) {
        Player shooter = helper.makeMockPlayer(GameType.SURVIVAL);
        shooter.setPos(helper.absoluteVec(new Vec3(2.5D, 1.0D, 2.5D)));
        shooter.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        shooter.setItemInHand(InteractionHand.OFF_HAND, ammo);
        return shooter;
    }

    private static void fireMultishotCrossbow(GameTestHelper helper, ItemStack ammo, int splittingLevel) {
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.enchant(splitting(helper), splittingLevel);
        crossbow.enchant(helper.getLevel().registryAccess().holderOrThrow(Enchantments.MULTISHOT), 1);
        Player shooter = shooter(helper, crossbow, ammo);

        crossbow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(helper.getLevel(), shooter, crossbow.getUseDuration(shooter) - CrossbowItem.getChargeDuration(crossbow, shooter));
        shooter.stopUsingItem();
        helper.assertTrue(crossbow.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).getItems().size() == 3,
                "Multishot must load the original three projectiles before splitting");
        crossbow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        int expectedDamage = ammo.is(Items.FIREWORK_ROCKET) ? 9 : 3;
        helper.assertTrue(ammo.getCount() == 1 && crossbow.getDamageValue() == expectedDamage,
                "Splitting must not consume more ammo or durability than Multishot");
    }

    private static void assertArrowPickupCounts(GameTestHelper helper, List<? extends AbstractArrow> arrows,
                                                int normal, int creativeOnly, int disallowed) {
        helper.assertTrue(arrows.size() == normal + creativeOnly + disallowed, "Unexpected arrow count: " + arrows.size());
        helper.assertTrue(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.ALLOWED).count() == normal,
                "The original arrows must keep their normal pickup rules");
        helper.assertTrue(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.CREATIVE_ONLY).count() == creativeOnly,
                "The original Multishot copies must keep their vanilla pickup rules");
        helper.assertTrue(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED).count() == disallowed,
                "Every Splitting copy must be uncollectable");
    }

    private static int highestOfferedLevel(Villager villager, VillagerTrades.ItemListing[] listings, Holder<Enchantment> enchantment) {
        RandomSource random = RandomSource.create(382L);
        int highest = 0;
        for (int attempt = 0; attempt < 1_024; attempt++) {
            for (var listing : listings) {
                var offer = listing.getOffer(villager, random);
                if (offer != null) {
                    var enchants = offer.getResult().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
                    highest = Math.max(highest, enchants.getLevel(enchantment));
                }
            }
        }
        return highest;
    }
}
