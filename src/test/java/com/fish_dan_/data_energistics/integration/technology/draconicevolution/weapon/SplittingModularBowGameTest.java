package com.fish_dan_.data_energistics.integration.technology.draconicevolution.weapon;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.entity.projectile.DraconicArrowEntity;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.init.DEModules;
import com.brandon3055.draconicevolution.items.equipment.ModularBow;

import java.util.List;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SplittingModularBowGameTest {

    private SplittingModularBowGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void splittingOneAppliesToAllModularBowTiersAndCopiesTippedArrows(GameTestHelper helper) {
        if (!ModList.get().isLoaded("draconicevolution")) {
            helper.succeed();
            return;
        }

        Player shooter = shooter(helper);
        for (var item : List.of(DEContent.BOW_WYVERN, DEContent.BOW_DRACONIC, DEContent.BOW_CHAOTIC)) {
            ItemStack bow = applySplittingInAnvil(helper, shooter, new ItemStack(item.get()), 1);
            ItemStack ammo = new ItemStack(Items.TIPPED_ARROW, 2);
            ammo.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.POISON));
            var arrows = shoot(helper, shooter, bow, ammo, 2);
            for (var arrow : arrows) {
                var arrowStack = arrow.getPickupItemStackOrigin();
                var contents = arrowStack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                helper.assertTrue(arrowStack.is(Items.TIPPED_ARROW) && contents.is(Potions.POISON), "The modular bow must retain poison on each arrow");
            }
            arrows.forEach(Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingFivePreservesSpectralFireAndProjectileModules(GameTestHelper helper) {
        if (!ModList.get().isLoaded("draconicevolution")) {
            helper.succeed();
            return;
        }

        Player shooter = shooter(helper);
        ItemStack bow = applySplittingInAnvil(helper, shooter, DEContent.BOW_CHAOTIC.get().getDefaultInstance(), 5);
        bow.enchant(helper.getLevel().registryAccess().holderOrThrow(Enchantments.FLAME), 1);
        try (var host = DECapabilities.getHost(bow)) {
            var context = new StackModuleContext(bow, shooter, EquipmentSlot.MAINHAND);
            var damage = DEModules.DRACONIC_PROJ_DAMAGE.get().createEntity();
            var antiImmune = DEModules.DRACONIC_PROJ_ANTI_IMMUNE.get().createEntity();
            antiImmune.setPos(damage.getWidth(), 0);
            host.addModule(damage, context);
            host.addModule(antiImmune, context);
        }

        var arrows = shoot(helper, shooter, bow, new ItemStack(Items.SPECTRAL_ARROW, 2), 6);
        var original = arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.ALLOWED).findFirst().orElseThrow();
        helper.assertTrue(original.getBaseDamage() > 2.0D, "The installed damage module must affect the original arrow");
        for (var arrow : arrows) {
            helper.assertTrue(arrow.getSpectralTime() > 0 && arrow.getRemainingFireTicks() > 0 && arrow.isCritArrow(),
                    "Each arrow must retain the spectral, flame, and full-charge effects");
            helper.assertTrue(arrow.getProjectileImmuneOverride(), "Each arrow must retain the projectile immunity module");
            helper.assertValueEqual(arrow.getBaseDamage(), original.getBaseDamage(), "damage with the installed module");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void splittingModularBowDealsEachHitWithProjectileImmunityCancellation(GameTestHelper helper) {
        if (!ModList.get().isLoaded("draconicevolution")) {
            helper.succeed();
            return;
        }

        Player shooter = shooter(helper);
        ItemStack bow = applySplittingInAnvil(helper, shooter, DEContent.BOW_DRACONIC.get().getDefaultInstance(), 1);
        var arrows = shoot(helper, shooter, bow, new ItemStack(Items.ARROW, 2), 2);
        var target = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(2.5, 1, 4));
        var previousTargets = DEConfig.projectileAntiImmuneEntities;
        try {
            DEConfig.projectileAntiImmuneEntities = List.of("minecraft:ravager");
            for (var arrow : arrows) {
                arrow.setProjectileImmuneOverride(true);
                arrow.setCritArrow(false);
                int damage = Mth.ceil((float) arrow.getDeltaMovement().length() * arrow.getBaseDamage());
                float healthBefore = target.getHealth();
                arrow.tick();
                helper.assertValueEqual(target.getHealth(), healthBefore - damage, "health after an immunity-cancelling arrow");
                var source = target.getLastDamageSource();
                helper.assertTrue(source != null && source.getDirectEntity() == null, "The module must still hide the projectile from its damage source");
            }
        } finally {
            DEConfig.projectileAntiImmuneEntities = previousTargets;
        }
        helper.succeed();
    }

    private static Player shooter(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2.5D, 1.0D, 2.5D)));
        return player;
    }

    private static ItemStack applySplittingInAnvil(GameTestHelper helper, Player shooter, ItemStack bow, int level) {
        var splitting = helper.getLevel().registryAccess().holderOrThrow(SplittingEnchantment.KEY);
        helper.assertTrue(bow.isPrimaryItemFor(splitting), "The enchanting table must consider this modular bow for Splitting");
        AnvilMenu anvil = new AnvilMenu(1, shooter.getInventory());
        anvil.getSlot(0).set(bow);
        anvil.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(splitting, level)));
        ItemStack output = anvil.getSlot(2).getItem().copy();
        helper.assertValueEqual(output.getEnchantmentLevel(splitting), level, "Splitting level on the modular bow");
        return output;
    }

    private static List<DraconicArrowEntity> shoot(GameTestHelper helper, Player shooter, ItemStack bow, ItemStack ammo, int count) {
        var level = helper.getLevel();
        try (var host = DECapabilities.getHost(bow)) {
            var energy = DEModules.WYVERN_ENERGY.get().createEntity();
            energy.setPos(0, host.getGridHeight() - energy.getHeight());
            host.addModule(energy, new StackModuleContext(bow, shooter, EquipmentSlot.MAINHAND));
        }
        long shotEnergy = ModularBow.calculateShotEnergy(bow, level.registryAccess());
        helper.assertValueEqual(EnergyUtils.insertEnergy(bow, shotEnergy, false), shotEnergy, "energy for one charged shot");
        shooter.setItemInHand(InteractionHand.MAIN_HAND, bow);
        shooter.setItemInHand(InteractionHand.OFF_HAND, ammo);
        helper.assertTrue(bow.use(level, shooter, InteractionHand.MAIN_HAND).getResult().consumesAction(), "The modular bow must start drawing");
        bow.releaseUsing(level, shooter, bow.getUseDuration(shooter) - ModularBow.getChargeTicks(bow, level.registryAccess()));
        shooter.stopUsingItem();

        var arrows = helper.getEntities(DEContent.ENTITY_DRACONIC_ARROW.get());
        helper.assertValueEqual(arrows.size(), count, "arrows from the modular bow");
        helper.assertValueEqual(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.ALLOWED).count(), 1L, "recoverable original arrows");
        helper.assertValueEqual(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED).count(), count - 1L, "uncollectable Splitting copies");
        helper.assertValueEqual(ammo.getCount(), 1, "ammunition remaining after the volley");
        helper.assertValueEqual(EnergyUtils.getEnergyStored(bow), 0L, "energy remaining after the volley");
        return arrows;
    }
}
