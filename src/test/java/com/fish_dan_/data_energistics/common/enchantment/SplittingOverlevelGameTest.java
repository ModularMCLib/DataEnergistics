package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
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

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SplittingOverlevelGameTest {

    private SplittingOverlevelGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void combiningSplittingFiveInTheDigitalAnvilLetsMultishotFireTwentyOneArrows(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var splitting = registry.holderOrThrow(SplittingEnchantment.KEY);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.enchant(splitting, 5);
        crossbow.enchant(registry.holderOrThrow(Enchantments.MULTISHOT), 1);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(splitting, 5));
        var limited = DigitalAnvilCalculation.calculate(crossbow, book, "", 0, 0);
        helper.assertValueEqual(limited.output().getEnchantmentLevel(splitting), 5, "Splitting without the level upgrade");

        int upgrade = DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask();
        crossbow = DigitalAnvilCalculation.calculate(crossbow, book, "", upgrade, 0).output();
        helper.assertValueEqual(crossbow.getEnchantmentLevel(splitting), 6, "Splitting after combining the two level V enchantments");
        ItemStack ammunition = new ItemStack(Items.ARROW, 2);
        Player shooter = shooter(helper, crossbow, ammunition);
        crossbow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(helper.getLevel(), shooter, crossbow.getUseDuration(shooter) - CrossbowItem.getChargeDuration(crossbow, shooter));
        shooter.stopUsingItem();
        crossbow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);

        var arrows = helper.getEntities(EntityType.ARROW);
        helper.assertValueEqual(arrows.size(), 21, "arrows from three Multishot arrows with six copies each");
        helper.assertValueEqual(arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED).count(), 18L, "uncollectable Splitting copies");
        helper.assertValueEqual(ammunition.getCount(), 1, "remaining ammunition after the volley");
        arrows.forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void maximumBoostUsesTheFullSplittingLevelAndKeepsArrowsForward(GameTestHelper helper) {
        var splitting = helper.getLevel().registryAccess().holderOrThrow(SplittingEnchantment.KEY);
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(splitting, 5);
        int upgrade = DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask();
        bow = DigitalAnvilCalculation.calculate(bow, ItemStack.EMPTY, "", upgrade, Enchantment.MAX_LEVEL - 5).output();
        helper.assertValueEqual(bow.getEnchantmentLevel(splitting), Enchantment.MAX_LEVEL, "Splitting after the maximum boost");
        Player shooter = shooter(helper, bow, new ItemStack(Items.ARROW));
        bow.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        bow.releaseUsing(helper.getLevel(), shooter, bow.getUseDuration(shooter) - 20);

        var arrows = helper.getEntities(EntityType.ARROW);
        helper.assertValueEqual(arrows.size(), Enchantment.MAX_LEVEL + 1, "base arrow and a copy for each enchantment level");
        Vec3 forward = arrows.stream().filter(arrow -> arrow.pickup == AbstractArrow.Pickup.ALLOWED).findFirst().orElseThrow().getDeltaMovement().normalize();
        helper.assertTrue(arrows.stream().allMatch(arrow -> arrow.getDeltaMovement().normalize().dot(forward) > 0.95D),
                "At the maximum level every copy must stay near the original direction");
        arrows.forEach(Entity::discard);
        helper.succeed();
    }

    private static Player shooter(GameTestHelper helper, ItemStack weapon, ItemStack ammunition) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2.5D, 1.0D, 2.5D)));
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, ammunition);
        return player;
    }
}
