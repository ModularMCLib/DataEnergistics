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
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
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

    @GameTest(template = "empty_5x5")
    public static void swordQiUsesTheDamageMultiplierOfTheActualLevel(GameTestHelper helper) {
        var swordQi = helper.getLevel().registryAccess().holderOrThrow(SwordQiEnchantment.KEY);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(swordQi, 3));
        ItemStack overlevel = DigitalAnvilCalculation.calculate(sword(helper, 3), book, "", DigitalAnvilUpgrade.UNRESTRICTED_LEVELS.mask(), 0).output();
        helper.assertValueEqual(overlevel.getEnchantmentLevel(swordQi), 4, "combining two Sword Qi III enchantments in the upgraded digital anvil");

        ItemStack[] swords = { sword(helper, 1), sword(helper, 2), sword(helper, 3), overlevel };
        double[] damages = { 4.0, 16.0 / 3.0, 6.0, 6.4 };
        for (int index = 0; index < swords.length; index++) {
            Player attacker = attacker(helper, swords[index], 2.5);
            Cow target = target(helper, 2.5, 2.25);
            SwordQiEnchantment.onSwingInAir(attacker);
            attacker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            SwordQiEntity wave = wave(helper, attacker);
            wave.tick();
            helper.assertTrue(Math.abs(target.getHealth() - (10.0 - damages[index])) < 0.001,
                    "Sword Qi level " + (index + 1) + " should deal " + damages[index] + " damage");
            wave.discard();
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_50x32x50", batch = "sword_qi_flight")
    public static void swordQiSweepsThreeBlocksAcrossAndExpiresAtTwentyFourBlocks(GameTestHelper helper) {
        Player blockedAttacker = attacker(helper, sword(helper, 1), 12.5);
        Vec3 origin = new Vec3(23.5, 1, 4.5);
        Player rangedAttacker = attacker(helper, sword(helper, 1), origin.x);
        rangedAttacker.setPos(helper.absoluteVec(origin));
        rangedAttacker.setYRot(-30);
        Vec3 direction = rangedAttacker.getLookAngle();
        Vec3 lateral = new Vec3(direction.z, 0, -direction.x).normalize();
        Cow near = target(helper, origin.add(direction.scale(3)).add(lateral.scale(-1.4)).add(0, 0.75, 0));
        Cow far = target(helper, origin.add(direction.scale(23)).add(lateral.scale(1.4)).add(0, 0.75, 0));
        Cow tooWide = target(helper, origin.add(direction.scale(8)).add(lateral.scale(2.2)).add(0, 0.75, 0));
        Cow beyond = target(helper, origin.add(direction.scale(24.8)).add(0, 0.75, 0));
        Cow behindLaunch = target(helper, origin.subtract(direction).add(0, 0.75, 0));
        double eyeHeight = rangedAttacker.getEyeHeight();
        Cow grazed = target(helper, origin.add(direction.scale(11)).add(0, eyeHeight + 0.10, 0));
        Cow above = target(helper, origin.add(direction.scale(15)).add(0, eyeHeight + 0.15, 0));
        Cow behindWall = target(helper, 12.5, 9.5);
        helper.setBlock(13, 2, 7, Blocks.GLASS);
        SwordQiEnchantment.onSwingInAir(blockedAttacker);
        SwordQiEnchantment.onSwingInAir(rangedAttacker);
        SwordQiEntity blocked = wave(helper, blockedAttacker);
        SwordQiEntity ranged = wave(helper, rangedAttacker);
        Vec3 start = rangedAttacker.getEyePosition();
        double wall = helper.absoluteVec(new Vec3(13.5, 2, 7)).z;

        helper.runAfterDelay(27, () -> {
            helper.assertValueEqual(near.getHealth(), 6.0F, "target on the left side of the wave");
            helper.assertValueEqual(far.getHealth(), 6.0F, "target on the right side at twenty-three blocks");
            helper.assertValueEqual(tooWide.getHealth(), 10.0F, "target outside the lateral edge");
            helper.assertValueEqual(grazed.getHealth(), 6.0F, "target inside the upper edge");
            helper.assertValueEqual(above.getHealth(), 10.0F, "target above the upper edge");
            helper.assertValueEqual(beyond.getHealth(), 10.0F, "target beyond twenty-four blocks");
            helper.assertValueEqual(behindLaunch.getHealth(), 10.0F, "target behind the launch point");
            helper.assertValueEqual(behindWall.getHealth(), 10.0F, "target behind the first block contact");
            helper.assertTrue(blocked.isRemoved() && Math.abs(blocked.getZ() - wall) < 0.001, "Side contact with glass must stop the entire wave");
            helper.assertTrue(ranged.isRemoved() && Math.abs(start.distanceTo(ranged.position()) - 24.0) < 0.001, "The clear wave must expire at twenty-four blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_5x5")
    public static void swordQiEntityBoundsEncloseTheWaveThroughSpawnAndMotionUpdates(GameTestHelper helper) {
        Player attacker = attacker(helper, sword(helper, 1), 2.5);
        SwordQiEnchantment.onSwingInAir(attacker);
        SwordQiEntity wave = wave(helper, attacker);
        Vec3 straightOffset = new Vec3(0, 0, -0.5);
        assertWaveBounds(helper, wave, 3, 1, straightOffset);

        double diagonal = Math.sqrt(0.5);
        wave.setDeltaMovement(diagonal, 0, diagonal);
        Vec3 diagonalOffset = new Vec3(-diagonal / 2, 0, -diagonal / 2);
        assertWaveBounds(helper, wave, 4 * diagonal, 4 * diagonal, diagonalOffset);

        var replica = new SwordQiEntity(DEEntities.SWORD_QI.get(), helper.getLevel());
        replica.recreateFromPacket(new ClientboundAddEntityPacket(wave, attacker.getId(), wave.blockPosition()));
        assertWaveBounds(helper, replica, 4 * diagonal, 4 * diagonal, diagonalOffset);
        replica.lerpMotion(0, 0, 1);
        assertWaveBounds(helper, replica, 3, 1, straightOffset);
        replica.lerpTo(replica.getX() + 2, replica.getY() + 1, replica.getZ() + 2, 0, 0, 3);
        assertWaveBounds(helper, replica, 3, 1, straightOffset);

        wave.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_9x9")
    public static void swordQiStaysLevelInTheLaunchViewWhenAimedUpOrDown(GameTestHelper helper) {
        double diagonal = Math.sqrt(0.5);
        Vec3 lateral = new Vec3(diagonal, 0, -diagonal);
        Vec3 halfWidth = lateral.scale(1.5);
        for (float pitch : new float[] { -45, 45, -90, 90 }) {
            Player attacker = attacker(helper, sword(helper, 1), 4.5);
            attacker.moveTo(helper.absoluteVec(new Vec3(4.5, 3.5, 4.5)), -45, pitch);
            Vec3 forward = attacker.getLookAngle().normalize();
            Vec3 up = forward.cross(lateral).normalize();
            Vec3 eyes = attacker.getEyePosition();
            SwordQiEnchantment.onSwingInAir(attacker);
            SwordQiEntity wave = wave(helper, attacker);
            attacker.setYRot(0);
            attacker.setXRot(0);

            var orientation = wave.orientation();
            helper.assertTrue(orientation.lateral().distanceTo(lateral) < 1.0E-6, "The wave should keep the horizontal axis of the launch view at pitch " + pitch);
            helper.assertTrue(orientation.up().distanceTo(up) < 1.0E-6, "The wave should keep the vertical axis of the launch view at pitch " + pitch);
            helper.assertTrue(orientation.forward().distanceTo(forward) < 1.0E-6, "The wave should keep flying along the launch view at pitch " + pitch);
            helper.assertTrue(wave.position().distanceTo(eyes.add(forward)) < 1.0E-6, "The leading face should start one block along the sight line");

            Vec3 bottomFront = wave.position().subtract(up.scale(0.125));
            Vec3 bottomBack = bottomFront.subtract(forward);
            var bounds = wave.getBoundingBox().inflate(1.0E-6);
            boolean enclosesFront = bounds.contains(bottomFront.add(halfWidth)) && bounds.contains(bottomFront.subtract(halfWidth));
            boolean enclosesBack = bounds.contains(bottomBack.add(halfWidth)) && bounds.contains(bottomBack.subtract(halfWidth));
            helper.assertTrue(enclosesFront && enclosesBack, "The entity bounds should enclose the tilted sprite");

            var replica = new SwordQiEntity(DEEntities.SWORD_QI.get(), helper.getLevel());
            replica.recreateFromPacket(new ClientboundAddEntityPacket(wave, attacker.getId(), wave.blockPosition()));
            helper.assertTrue(replica.orientation().up().distanceTo(up) < 0.001, "The spawn packet should retain the wave's pitch");
            wave.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_9x9")
    public static void swordQiStopsWhenItsRaisedEdgeAlreadyTouchesAGlassBlock(GameTestHelper helper) {
        Player attacker = attacker(helper, sword(helper, 1), 4.5);
        attacker.moveTo(helper.absoluteVec(new Vec3(4.5, 3.4 - attacker.getEyeHeight(), 2.5)), 0, -45);
        helper.setBlock(5, 4, 3, Blocks.GLASS);
        SwordQiEnchantment.onSwingInAir(attacker);
        SwordQiEntity wave = wave(helper, attacker);
        Vec3 front = wave.position();

        wave.tick();
        helper.assertTrue(wave.isRemoved() && wave.position().distanceTo(front) < 1.0E-6, "The tilted box should stop on the glass at its raised front corner");
        helper.succeed();
    }

    private static void assertWaveBounds(GameTestHelper helper, SwordQiEntity wave, double worldWidth, double worldDepth, Vec3 centerOffset) {
        var bounds = wave.getBoundingBox();
        Vec3 size = new Vec3(bounds.getXsize(), bounds.getYsize(), bounds.getZsize());
        helper.assertTrue(size.distanceTo(new Vec3(worldWidth, 0.25, worldDepth)) < 1.0E-6,
                "The entity bounds should cover the width, height, and depth of the wave: " + bounds);
        helper.assertTrue(bounds.getCenter().distanceTo(wave.position().add(centerOffset)) < 1.0E-6,
                "The entity bounds should extend back from the leading edge of the wave: " + bounds);
    }

    @GameTest(template = "empty_5x5")
    public static void swordQiDoesNotHitATargetInConsecutiveFlightSegmentsTwice(GameTestHelper helper) {
        Player attacker = attacker(helper, sword(helper, 1), 2.5);
        Cow target = target(helper, 2.5, 1.5);
        Cow rear = target(helper, 3.75, 0.45);
        SwordQiEnchantment.onSwingInAir(attacker);
        SwordQiEntity wave = wave(helper, attacker);
        wave.tick();
        helper.assertValueEqual(target.getHealth(), 6.0F, "health on entry into the target");
        helper.assertValueEqual(rear.getHealth(), 6.0F, "target inside the rear of the one-block-deep wave");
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
    public static void meleeAndSwordQiBothHurtTheSamePointBlankTarget(GameTestHelper helper) {
        Player attacker = attacker(helper, sword(helper, 1), 2.5);
        attacker.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(40);
        Cow target = target(helper, 2.5, 0.95);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        target.setHealth(40);

        attacker.attack(target);
        helper.assertValueEqual(target.getHealth(), 32.0F, "health after the melee hit");
        helper.assertTrue(target.invulnerableTime > 10, "The melee hit should start the vanilla hurt cooldown");

        SwordQiEntity wave = wave(helper, attacker);
        wave.tick();
        helper.assertValueEqual(target.getHealth(), 28.0F, "health after adding the Sword Qi hit");
        helper.assertFalse(target.hurt(helper.getLevel().damageSources().playerAttack(attacker), 1.0F),
                "Ordinary melee attacks should still use the vanilla cooldown");
        wave.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void leftClickingABlockStartsOneSwordQiWaveAndCostsOneDurability(GameTestHelper helper) {
        var level = helper.getLevel();
        var attacker = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword-qi-test"));
        attacker.moveTo(helper.absoluteVec(new Vec3(2.5, 1, 0.5)), 0, 0);
        ItemStack sword = sword(helper, 1);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var block = new BlockPos(2, 2, 3);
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
        return target(helper, new Vec3(x, 1.75, z));
    }

    private static Cow target(GameTestHelper helper, Vec3 position) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, position);
        cow.setNoGravity(true);
        return cow;
    }

    private static SwordQiEntity wave(GameTestHelper helper, Player owner) {
        return helper.getEntities(DEEntities.SWORD_QI.get()).stream().filter(wave -> wave.getOwner() == owner).findFirst().orElseThrow();
    }
}
