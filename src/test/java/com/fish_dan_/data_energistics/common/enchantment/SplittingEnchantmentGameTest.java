package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.projectile.MatterConvergingBoltEntity;
import com.fish_dan_.data_energistics.common.item.powered.MatterConvergingCrossbowItem;
import com.fish_dan_.data_energistics.common.item.powered.MatterConvergingCrossbowMode;
import com.fish_dan_.data_energistics.common.item.powered.cannon.storage.MountedAmmoCells;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.DeferredSource;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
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

import java.util.Comparator;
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
        var arrows = helper.getEntities(EntityType.ARROW);
        assertArrowPickupCounts(helper, arrows, 1, 2, 3);
        var copies = arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED).toList();
        for (var original : arrows) {
            if (original.pickup == AbstractArrow.Pickup.DISALLOWED) continue;
            long parallel = copies.stream().filter(copy -> original.getDeltaMovement().distanceTo(copy.getDeltaMovement()) < 1.0E-5).count();
            helper.assertValueEqual(parallel, 1L, "copies flying along each original Multishot arrow's path");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void eachArrowOfASplitMultishotVolleyDamagesTheSameTarget(GameTestHelper helper) {
        fireMultishotCrossbow(helper, new ItemStack(Items.ARROW, 2), 1);
        var arrows = helper.getEntities(EntityType.ARROW).stream()
                .sorted(Comparator.comparing(arrow -> arrow.pickup != AbstractArrow.Pickup.DISALLOWED)).toList();
        assertArrowPickupCounts(helper, arrows, 1, 2, 3);
        var target = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(2.5, 1, 4));
        var firstArrow = arrows.getFirst();
        var pending = DeferredSource.capture(helper.getLevel().damageSources().arrow(firstArrow, firstArrow.getOwner()));
        for (var arrow : arrows) {
            arrow.setCritArrow(false);
            int damage = Mth.ceil((float) arrow.getDeltaMovement().length() * arrow.getBaseDamage());
            float healthBefore = target.getHealth();
            arrow.tick();
            helper.assertValueEqual(target.getHealth(), healthBefore - damage, "health after an individual arrow from the volley");
        }

        var encoded = DeferredSource.CODEC.encodeStart(NbtOps.INSTANCE, pending).getOrThrow();
        var restored = DeferredSource.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow().restore(helper.getLevel());
        float healthBefore = target.getHealth();
        helper.assertTrue(restored.getDirectEntity() == null, "The fired arrow should be gone before damage replay");
        target.hurt(restored, 1.0F);
        helper.assertValueEqual(target.getHealth(), healthBefore - 1, "health after a deferred arrow hit");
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
    public static void entropyThreadBowOnlyStoresDigitalAnvilEnchantments(GameTestHelper helper) {
        var item = DEItems.MATTER_CONVERGING_CROSSBOW.get();
        var mode = MatterConvergingCrossbowMode.CROSSBOW;
        ItemStack bow = new ItemStack(item);
        bow.set(DEDataComponents.MATTER_CONVERGING_CROSSBOW_MODE.get(), mode.id());
        bow.set(DEDataComponents.RESEARCH_UPGRADES.get(), ItemResearchUpgrades.EMPTY.with(mode.researchId()));
        var splitting = splitting(helper);
        var registry = helper.getLevel().registryAccess();
        var multishot = registry.holderOrThrow(Enchantments.MULTISHOT);
        var quickCharge = registry.holderOrThrow(Enchantments.QUICK_CHARGE);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(splitting, 5));
        book.enchant(multishot, 1);
        book.enchant(quickCharge, 3);
        Player shooter = shooter(helper, bow, ItemStack.EMPTY);
        int baseChargeTime = MatterConvergingCrossbowItem.getChargeDuration(bow, shooter);

        AnvilMenu anvil = new AnvilMenu(1, shooter.getInventory());
        anvil.getSlot(0).set(bow);
        anvil.getSlot(1).set(book);
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "The ordinary anvil must reject the book");

        bow = DigitalAnvilCalculation.calculate(bow, book, "", 0, 0).output();
        helper.assertValueEqual(bow.getTagEnchantments().getLevel(splitting), 5, "stored Splitting level");
        helper.assertValueEqual(bow.getTagEnchantments().getLevel(multishot), 1, "stored Multishot level");
        helper.assertValueEqual(bow.getTagEnchantments().getLevel(quickCharge), 3, "stored Quick Charge level");
        helper.assertTrue(bow.getAllEnchantments(registry.lookupOrThrow(Registries.ENCHANTMENT)).isEmpty(),
                "The digitized bow must expose no gameplay enchantments");
        helper.assertValueEqual(bow.getEnchantmentLevel(quickCharge), 0, "active Quick Charge level");
        helper.assertValueEqual(MatterConvergingCrossbowItem.getChargeDuration(bow, shooter), baseChargeTime, "charge time with stored Quick Charge");
        shooter.setItemInHand(InteractionHand.MAIN_HAND, bow);

        MountedAmmoCells.setCells(bow, ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, ItemStack.EMPTY, AEItems.ITEM_CELL_1K.stack())));
        item.injectAEPower(bow, 1_000, Actionable.MODULATE);
        AEItemKey matterBall = AEItemKey.of(AEItems.MATTER_BALL.asItem());
        long inserted = MountedAmmoCells.insert(bow, mode, matterBall, 2, IActionSource.empty(), Actionable.MODULATE);
        helper.assertValueEqual(inserted, 2L, "initial ammunition in the mounted cell");

        item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        item.releaseUsing(bow, helper.getLevel(), shooter, bow.getUseDuration(shooter) - MatterConvergingCrossbowItem.getChargeDuration(bow, shooter));
        shooter.stopUsingItem();
        var loaded = bow.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).getItems();
        helper.assertValueEqual(loaded.size(), 1, "bolt loaded with stored Multishot");
        helper.assertValueEqual(MountedAmmoCells.amount(bow, mode, matterBall), 1L, "ammunition remaining after loading");
        helper.assertValueEqual(item.getAECurrentPower(bow), 800.0D, "energy remaining after loading");
        ItemStack original = loaded.getFirst();
        ItemStack oldDuplicate = original.copy();
        oldDuplicate.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        bow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(List.of(original, oldDuplicate, oldDuplicate)));
        item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);

        var bolts = helper.getEntities(DEEntities.MATTER_CONVERGING_BOLT.get());
        helper.assertValueEqual(bolts.size(), 1, "bolts fired from a legacy Multishot load");
        helper.assertValueEqual(MountedAmmoCells.amount(bow, mode, matterBall), 1L, "ammunition remaining after firing");
        helper.assertValueEqual(item.getAECurrentPower(bow), 800.0D, "energy remaining after firing");
        var fired = bolts.getFirst();
        fired.setPierceLevel(3);
        var reloaded = new MatterConvergingBoltEntity(DEEntities.MATTER_CONVERGING_BOLT.get(), helper.getLevel());
        reloaded.load(fired.saveWithoutId(new CompoundTag()));
        helper.assertValueEqual(reloaded.getPierceLevel(), 0, "piercing on a legacy digitized bolt after reload");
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
        helper.assertFalse(new ItemStack(DEItems.MATTER_CONVERGING_CROSSBOW.get()).isPrimaryItemFor(enchantment),
                "The enchanting table must reject the digitized weapon");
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
