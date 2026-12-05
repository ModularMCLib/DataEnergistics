package com.fish_dan_.data_energistics.common.enchantment.archersinstinct;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;
import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.init.DEModules;
import com.brandon3055.draconicevolution.items.equipment.ModularBow;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchersInstinctGameTest {

    private ArchersInstinctGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void bowReleasesExactlyAtFullDraw(GameTestHelper helper) {
        Player player = shooter(helper);
        var enchantment = helper.getLevel().registryAccess().holderOrThrow(ArchersInstinctEnchantment.KEY);
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory());
        anvil.getSlot(0).set(new ItemStack(Items.BOW));
        anvil.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1)));
        ItemStack bow = anvil.getSlot(2).getItem().copy();
        helper.assertValueEqual(bow.getEnchantmentLevel(enchantment), 1, "Instinct from the anvil");
        ItemStack ammo = new ItemStack(Items.ARROW, 2);
        beginDraw(helper, player, InteractionHand.MAIN_HAND, bow, ammo);

        tickPlayer(player, 19);
        helper.assertEntityNotPresent(EntityType.ARROW);
        player.tick();
        helper.assertEntitiesPresent(EntityType.ARROW, 1);
        helper.assertTrue(helper.getEntities(EntityType.ARROW).getFirst().isCritArrow(), "The automatic shot must be fully drawn");
        helper.assertFalse(player.isUsingItem(), "The draw must finish after the shot");
        player.releaseUsingItem();
        helper.assertEntitiesPresent(EntityType.ARROW, 1);
        helper.assertTrue(ammo.getCount() == 1 && bow.getDamageValue() == 1, "The shot must use one arrow and the normal durability");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void quickChargeCrossbowLoadsAndFiresOffhandFireworks(GameTestHelper helper) {
        Player player = shooter(helper);
        ItemStack crossbow = withInstinct(helper, new ItemStack(Items.CROSSBOW));
        var registry = helper.getLevel().registryAccess();
        crossbow.enchant(registry.holderOrThrow(Enchantments.QUICK_CHARGE), 3);
        crossbow.enchant(registry.holderOrThrow(Enchantments.MULTISHOT), 1);
        ItemStack ammo = new ItemStack(Items.FIREWORK_ROCKET, 2);
        beginDraw(helper, player, InteractionHand.OFF_HAND, crossbow, ammo);

        tickPlayer(player, CrossbowItem.getChargeDuration(crossbow, player) - 1);
        helper.assertEntityNotPresent(EntityType.FIREWORK_ROCKET);
        player.tick();
        helper.assertEntitiesPresent(EntityType.FIREWORK_ROCKET, 3);
        helper.assertFalse(CrossbowItem.isCharged(crossbow) || player.isUsingItem(), "The crossbow must unload itself by firing");
        helper.assertTrue(ammo.getCount() == 1 && crossbow.getDamageValue() == 9, "The fireworks must use the normal ammo and durability");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void crossbowWaitsWithoutInstinctOrStopsWhenItLosesItsAmmo(GameTestHelper helper) {
        Player player = shooter(helper);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        beginDraw(helper, player, InteractionHand.MAIN_HAND, crossbow, new ItemStack(Items.ARROW));
        int chargeTime = CrossbowItem.getChargeDuration(crossbow, player);
        tickPlayer(player, chargeTime);
        helper.assertTrue(player.isUsingItem(), "A crossbow without Instinct must wait for manual release");
        helper.assertEntityNotPresent(EntityType.ARROW);
        player.stopUsingItem();

        withInstinct(helper, crossbow);
        beginDraw(helper, player, InteractionHand.MAIN_HAND, crossbow, new ItemStack(Items.ARROW));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        tickPlayer(player, chargeTime);
        helper.assertFalse(player.isUsingItem() || CrossbowItem.isCharged(crossbow), "The crossbow must stop cleanly when it cannot load");
        helper.assertEntityNotPresent(EntityType.ARROW);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void instinctHasNoLevelSuffixAndTheDigitalAnvilCannotBoostIt(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var instinct = registry.holderOrThrow(ArchersInstinctEnchantment.KEY);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(instinct, 1));
        ItemStack bow = withInstinct(helper, new ItemStack(Items.BOW));
        int upgrade = DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask();

        helper.assertTrue(Enchantment.getFullname(instinct, 1).getSiblings().isEmpty(), "The displayed name must not have a level suffix");
        helper.assertTrue(DigitalAnvilCalculation.calculate(bow, book, "", upgrade, 0).output().isEmpty(),
                "Combining two Instinct enchantments must not produce level II");
        helper.assertTrue(DigitalAnvilCalculation.calculate(bow, ItemStack.EMPTY, "", upgrade, 5).output().isEmpty(),
                "A boost must not consume resources when Instinct is the only enchantment");

        var power = registry.holderOrThrow(Enchantments.POWER);
        bow.enchant(power, 5);
        ItemStack boosted = DigitalAnvilCalculation.calculate(bow, ItemStack.EMPTY, "", upgrade, 3).output();
        helper.assertValueEqual(boosted.getEnchantmentLevel(instinct), 1, "Instinct after boosting a mixed bow");
        helper.assertValueEqual(boosted.getEnchantmentLevel(power), 8, "Power after boosting the same bow");

        ItemStack digitized = new ItemStack(DEItems.MATTER_CONVERGING_CROSSBOW.get());
        helper.assertFalse(digitized.supportsEnchantment(instinct), "The digitized weapon must reject ordinary enchantment");
        digitized = DigitalAnvilCalculation.calculate(digitized, book, "", 0, 0).output();
        helper.assertValueEqual(digitized.getTagEnchantments().getLevel(instinct), 1, "Instinct stored by the digital anvil");
        helper.assertValueEqual(digitized.getEnchantmentLevel(instinct), 0, "active Instinct on the digitized weapon");
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void modularBowUsesTheInstalledDrawSpeed(GameTestHelper helper) {
        if (!MOD.DRACONIC_EVOLUTION.isLoaded()) {
            helper.succeed();
            return;
        }

        Player player = shooter(helper);
        ItemStack bow = withInstinct(helper, new ItemStack(DEContent.BOW_WYVERN.get()));
        try (var host = DECapabilities.getHost(bow)) {
            var context = new StackModuleContext(bow, player, EquipmentSlot.MAINHAND);
            var energy = DEModules.WYVERN_ENERGY.get().createEntity();
            var speed = DEModules.WYVERN_SPEED.get().createEntity();
            energy.setPos(0, host.getGridHeight() - energy.getHeight());
            host.addModule(energy, context);
            host.addModule(speed, context);
        }
        var registry = helper.getLevel().registryAccess();
        long energy = ModularBow.calculateShotEnergy(bow, registry);
        helper.assertValueEqual(EnergyUtils.insertEnergy(bow, energy, false), energy, "energy for one modular bow shot");
        int chargeTime = ModularBow.getChargeTicks(bow, registry);
        helper.assertTrue(chargeTime < 20, "The installed module must shorten charge time");
        beginDraw(helper, player, InteractionHand.MAIN_HAND, bow, new ItemStack(Items.ARROW, 2));

        tickPlayer(player, chargeTime - 1);
        helper.assertEntityNotPresent(DEContent.ENTITY_DRACONIC_ARROW.get());
        player.tick();
        helper.assertEntitiesPresent(DEContent.ENTITY_DRACONIC_ARROW.get(), 1);
        helper.assertFalse(player.isUsingItem(), "The modular bow must finish drawing");
        helper.succeed();
    }

    private static Player shooter(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2.5D, 1.0D, 2.5D)));
        player.setNoGravity(true);
        return player;
    }

    private static ItemStack withInstinct(GameTestHelper helper, ItemStack weapon) {
        weapon.enchant(helper.getLevel().registryAccess().holderOrThrow(ArchersInstinctEnchantment.KEY), 1);
        return weapon;
    }

    private static void beginDraw(GameTestHelper helper, Player player, InteractionHand hand, ItemStack weapon, ItemStack ammo) {
        player.setItemInHand(hand, weapon);
        player.setItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, ammo);
        helper.assertTrue(weapon.use(helper.getLevel(), player, hand).getResult().consumesAction(), "The weapon must start charging");
    }

    private static void tickPlayer(Player player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.tick();
        }
    }
}
