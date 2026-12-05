package com.fish_dan_.data_energistics.common.enchantment.swordqi;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.mojang.authlib.GameProfile;

import java.util.UUID;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwordQiGameTest {

    private SwordQiGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void enchantingTableOffersSwordQiThreeOnBooksAndSwords(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var swordQi = registry.getHolderOrThrow(SwordQiEnchantment.KEY);
        var candidates = registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
        for (var item : new ItemStack[] { new ItemStack(Items.BOOK), new ItemStack(Items.DIAMOND_SWORD) }) {
            helper.assertTrue(EnchantmentHelper.getAvailableEnchantmentResults(30, item, candidates.stream()).stream()
                    .anyMatch(result -> result.enchantment.equals(swordQi) && result.level == 3), "Enchanting power 30 should offer Sword Qi III on " + item);
        }
        helper.assertValueEqual(swordQi.value().getMaxLevel(), 3, "the ordinary Sword Qi cap");
        helper.assertFalse(Enchantment.areCompatible(swordQi, registry.getHolderOrThrow(Enchantments.SWEEPING_EDGE)),
                "Sword Qi and Sweeping Edge must be incompatible");
        helper.assertFalse(new ItemStack(Items.DIAMOND_AXE).supportsEnchantment(swordQi), "Sword Qi must be restricted to swords");
        helper.succeed();
    }

    @GameTest(template = "empty_9x9")
    public static void swordQiUsesTheDamageMultiplierOfTheActualLevel(GameTestHelper helper) {
        var swordQi = helper.getLevel().registryAccess().holderOrThrow(SwordQiEnchantment.KEY);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(swordQi, 3));
        ItemStack overlevel = DigitalAnvilCalculation.calculate(sword(helper, 3), book, "", DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask(), 0).output();
        helper.assertValueEqual(overlevel.getEnchantmentLevel(swordQi), 4, "combining two Sword Qi III enchantments in the upgraded digital anvil");

        ItemStack[] swords = { sword(helper, 1), sword(helper, 2), sword(helper, 3), overlevel };
        Cow[] targets = new Cow[swords.length];
        for (int index = 0; index < swords.length; index++) {
            double x = 1.5 + index * 2;
            Player attacker = attacker(helper, swords[index], x);
            targets[index] = target(helper, x, 3.5);
            SwordQiEnchantment.onSwingInAir(attacker);
            attacker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }

        helper.runAfterDelay(10, () -> {
            double[] damages = { 4.0, 16.0 / 3.0, 6.0, 6.4 };
            for (int index = 0; index < damages.length; index++) {
                helper.assertTrue(Math.abs(targets[index].getHealth() - (10.0 - damages[index])) < 0.001,
                        "Sword Qi level " + (index + 1) + " should deal " + damages[index] + " damage");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty_9x9")
    public static void swordQiPiercesTargetsUntilItHitsAWallOrReachesEightBlocks(GameTestHelper helper) {
        Player blockedAttacker = attacker(helper, sword(helper, 1), 2.5);
        Vec3 origin = new Vec3(3.5, 1, 0.75);
        Player rangedAttacker = attacker(helper, sword(helper, 1), origin.x);
        rangedAttacker.setPos(helper.absoluteVec(origin));
        rangedAttacker.setYRot(-30);
        Vec3 direction = rangedAttacker.getLookAngle();
        Cow near = targetAlong(helper, origin, direction, 2.0);
        Cow far = targetAlong(helper, origin, direction, 7.0);
        Cow beyond = targetAlong(helper, origin, direction, 8.85);
        Cow behindWall = target(helper, 2.5, 5.5);
        helper.setBlock(2, 2, 4, Blocks.GLASS);
        SwordQiEnchantment.onSwingInAir(blockedAttacker);
        SwordQiEnchantment.onSwingInAir(rangedAttacker);
        SwordQiEntity blocked = wave(helper, blockedAttacker);
        SwordQiEntity ranged = wave(helper, rangedAttacker);
        Vec3 start = ranged.position();
        double wall = helper.absoluteVec(new Vec3(2.5, 2, 4)).z;

        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(near.getHealth(), 6.0F, "health of the first target on the ray");
            helper.assertValueEqual(far.getHealth(), 6.0F, "health of the second target on the ray");
            helper.assertValueEqual(beyond.getHealth(), 10.0F, "health beyond eight blocks");
            helper.assertValueEqual(behindWall.getHealth(), 10.0F, "health behind solid glass");
            helper.assertTrue(blocked.isRemoved() && Math.abs(blocked.getZ() - wall) < 0.001, "The blocked wave must stop at the glass");
            helper.assertTrue(ranged.isRemoved() && Math.abs(start.distanceTo(ranged.position()) - 8.0) < 0.001, "The clear wave must expire at eight blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5")
    public static void swordQiDoesNotHitATargetInConsecutiveFlightSegmentsTwice(GameTestHelper helper) {
        Player attacker = attacker(helper, sword(helper, 1), 2.5);
        Cow target = target(helper, 2.5, 1.5);
        SwordQiEnchantment.onSwingInAir(attacker);
        SwordQiEntity wave = wave(helper, attacker);
        wave.tick();
        helper.assertValueEqual(target.getHealth(), 6.0F, "health on entry into the target");
        target.invulnerableTime = 0;
        wave.tick();
        helper.assertValueEqual(target.getHealth(), 6.0F, "health on leaving the same target");
        wave.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_9x9")
    public static void swordQiAddsOneDurabilityCostToSwingsAndMelee(GameTestHelper helper) {
        ItemStack swung = sword(helper, 1);
        Player swinging = attacker(helper, swung, 1.5);
        SwordQiEnchantment.onSwingInAir(swinging);
        SwordQiEnchantment.onSwingInAir(swinging);
        helper.assertValueEqual(swung.getDamageValue(), 1, "extra durability loss on a single air swing");
        helper.assertValueEqual(helper.getEntities(DEEntities.SWORD_QI.get()).size(), 1, "waves launched by duplicate signals in one tick");

        ItemStack melee = sword(helper, 1);
        Player fighting = attacker(helper, melee, 3.5);
        fighting.attack(target(helper, 3.5, 1.5));
        helper.assertValueEqual(melee.getDamageValue(), 2, "normal melee wear plus Sword Qi wear");

        ItemStack lastUse = sword(helper, 1);
        lastUse.setDamageValue(lastUse.getMaxDamage() - 1);
        Player usingLast = attacker(helper, lastUse, 5.5);
        Cow struck = target(helper, 5.5, 1.5);
        usingLast.attack(struck);
        helper.assertTrue(lastUse.isEmpty() && struck.getHealth() < 10.0F, "The final durability point must still allow the normal melee hit");
        helper.assertTrue(wave(helper, usingLast).weapon().is(Items.DIAMOND_SWORD), "The wave must retain the broken sword's appearance");

        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        creative.setPos(helper.absoluteVec(new Vec3(7.5, 1, 0.5)));
        ItemStack creativeSword = sword(helper, 1);
        creative.setItemInHand(InteractionHand.MAIN_HAND, creativeSword);
        SwordQiEnchantment.onSwingInAir(creative);
        helper.assertValueEqual(creativeSword.getDamageValue(), 0, "creative sword durability");
        helper.getEntities(DEEntities.SWORD_QI.get()).forEach(SwordQiEntity::discard);
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void leftClickingABlockStartsOneSwordQiWaveAndCostsOneDurability(GameTestHelper helper) {
        var level = helper.getLevel();
        var attacker = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword-qi-test"));
        attacker.moveTo(helper.absoluteVec(new Vec3(2.5, 1, 0.5)), 0, 0);
        ItemStack sword = sword(helper, 1);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var block = new BlockPos(2, 2, 2);
        helper.setBlock(block, Blocks.GLASS);
        BlockPos absolute = helper.absolutePos(block);

        attacker.gameMode.handleBlockBreakAction(absolute, Action.START_DESTROY_BLOCK, Direction.NORTH, level.getMaxBuildHeight(), 1);
        helper.assertValueEqual(sword.getDamageValue(), 1, "durability charged at the start of a block attack");
        SwordQiEntity wave = wave(helper, attacker);

        helper.runAfterDelay(1, () -> {
            attacker.gameMode.handleBlockBreakAction(absolute, Action.ABORT_DESTROY_BLOCK, Direction.NORTH, level.getMaxBuildHeight(), 2);
            helper.assertValueEqual(sword.getDamageValue(), 1, "durability after ending the block attack");
            helper.assertValueEqual(helper.getEntities(DEEntities.SWORD_QI.get()).size(), 1, "waves from the start and abort of one block attack");
            wave.discard();
            helper.succeed();
        });
    }

    private static ItemStack sword(GameTestHelper helper, int enchantmentLevel) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(helper.getLevel().registryAccess().holderOrThrow(SwordQiEnchantment.KEY), enchantmentLevel);
        return sword;
    }

    private static Player attacker(GameTestHelper helper, ItemStack sword, double x) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(x, 1, 0.5)));
        player.setXRot(0);
        player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8.0);
        return player;
    }

    private static Cow target(GameTestHelper helper, double x, double z) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(x, 1.75, z));
        cow.setNoGravity(true);
        return cow;
    }

    private static Cow targetAlong(GameTestHelper helper, Vec3 origin, Vec3 direction, double distance) {
        Vec3 position = origin.add(direction.scale(distance));
        return target(helper, position.x, position.z);
    }

    private static SwordQiEntity wave(GameTestHelper helper, Player owner) {
        return helper.getEntities(DEEntities.SWORD_QI.get()).stream().filter(wave -> wave.getOwner() == owner).findFirst().orElseThrow();
    }
}
