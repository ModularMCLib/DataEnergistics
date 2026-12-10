package com.fish_dan_.data_energistics.common.block.decor;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Work;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;
import com.fish_dan_.data_energistics.common.item.carrier.MobDataCarrierItemData;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;

import appeng.blockentity.misc.CrankBlockEntity;
import appeng.core.definitions.AEBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import com.mojang.authlib.GameProfile;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DollPlacementGameTest {

    private DollPlacementGameTest() {}

    @TestHolder("doll_item_places_block_and_preserves_contents")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void dollItemPlacesBlockAndPreservesContents(GameTestHelper helper) {
        BlockPos position = new BlockPos(1, 2, 1);
        var appearance = new DollAppearance(Optional.of(UUID.randomUUID()), true);
        var inventory = new DollInventory();
        inventory.setItem(0, new ItemStack(Items.IRON_HELMET));
        inventory.setItem(DollInventory.CARRIER, new ItemStack(DEItems.MOB_DATA_CARRIER.get()));
        var contents = inventory.snapshot(appearance, 7, Behavior.WANDER);
        var name = Component.literal("Test doll");
        ItemStack stack = new ItemStack(DEItems.DOLL.get());
        stack.set(DEDataComponents.DOLL_CONTENTS.get(), contents);
        stack.set(DataComponents.CUSTOM_NAME, name);

        placeOnFloor(helper, position, stack);
        helper.assertTrue(stack.isEmpty(), "Placement consumes one doll in survival");
        helper.assertBlockPresent(DEBlocks.DOLL.get(), position);
        helper.assertEntityNotPresent(DEEntities.DOLL.get());

        DollBlockEntity doll = helper.getBlockEntity(position);
        var registries = helper.getLevel().registryAccess();
        var reloaded = new DollBlockEntity(doll.getBlockPos(), doll.getBlockState());
        reloaded.loadWithComponents(doll.saveWithoutMetadata(registries), registries);
        assertContents(helper, reloaded.contents(), contents);
        helper.assertValueEqual(reloaded.getCustomName(), name, "The custom name survives a save and load");

        var visible = new DollBlockEntity(doll.getBlockPos(), doll.getBlockState());
        visible.handleUpdateTag(doll.getUpdateTag(registries), registries);
        helper.assertValueEqual(visible.appearance(), appearance, "The client receives the block's chosen skin");
        helper.assertTrue(visible.dollInventory().getItem(0).is(Items.IRON_HELMET), "The client receives visible equipment");
        helper.assertTrue(visible.dollInventory().getItem(DollInventory.CARRIER).isEmpty(), "The carrier is not part of the display data");

        var drops = Block.getDrops(doll.getBlockState(), helper.getLevel(), doll.getBlockPos(), doll);
        helper.assertValueEqual(drops.size(), 1, "Breaking the block drops one doll with its stored contents");
        var drop = drops.getFirst();
        helper.assertTrue(drop.is(DEItems.DOLL.get()), "The block drops the generic doll item");
        helper.assertValueEqual(drop.get(DataComponents.CUSTOM_NAME), name, "The drop preserves the custom name");
        assertContents(helper, drop.get(DEDataComponents.DOLL_CONTENTS.get()), contents);
        helper.succeed();
    }

    @TestHolder("legacy_doll_items_place_matching_blocks")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void legacyDollItemsPlaceMatchingBlocks(GameTestHelper helper) {
        BlockPos fish = new BlockPos(1, 2, 1);
        ItemStack fishStack = new ItemStack(DEItems.FISH_DAN.get());
        fishStack.set(DataComponents.CUSTOM_NAME, Component.literal("FishDan New Year"));
        placeOnFloor(helper, fish, fishStack);
        helper.assertBlockPresent(DEBlocks.FISH_DAN.get(), fish);
        helper.assertBlockProperty(fish, DollBlock.VARIANT, 1);

        BlockPos qiuye = new BlockPos(2, 2, 1);
        placeOnFloor(helper, qiuye, new ItemStack(DEItems.QIUYEQAQ2024.get()));
        helper.assertBlockPresent(DEBlocks.QIUYEQAQ2024.get(), qiuye);

        BlockPos ted = new BlockPos(3, 2, 1);
        placeOnFloor(helper, ted, new ItemStack(DEItems.TED_XENON.get()));
        helper.assertBlockPresent(DEBlocks.TED_XENON.get(), ted);

        helper.assertEntityNotPresent(DEEntities.DOLL.get());
        helper.succeed();
    }

    @TestHolder("doll_activation_and_deactivation_preserve_contents")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void dollActivationAndDeactivationPreserveContents(GameTestHelper helper) {
        BlockPos position = new BlockPos(1, 2, 1);
        var level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(position);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "doll-test"),
                ClientInformation.createDefault()) {
            @Override
            public OptionalInt openMenu(@Nullable MenuProvider provider) {
                return OptionalInt.empty();
            }
        };
        player.setPos(Vec3.atBottomCenterOf(absolute.west()));
        placeOnFloor(helper, position, new ItemStack(DEItems.DOLL.get()), player);
        DollBlockEntity doll = helper.getBlockEntity(position);

        helper.assertValueEqual(doll.toggleActivation(player), "doll.data_energistics.carrier_required",
                "Activation requires a completed carrier");
        helper.assertBlockPresent(DEBlocks.DOLL.get(), position);
        helper.assertEntityNotPresent(DEEntities.DOLL.get());

        ItemStack carrier = new ItemStack(DEItems.MOB_DATA_CARRIER.get());
        carrier.set(DEDataComponents.MOB_DATA_CARRIER.get(), new MobDataCarrierItemData(ResourceLocation.withDefaultNamespace("pig"), 1, 1));
        doll.dollInventory().setItem(DollInventory.CARRIER, carrier);
        doll.dollInventory().setItem(0, new ItemStack(Items.IRON_HELMET));
        var name = Component.literal("Working doll");
        doll.setPlacement(player, name);
        doll.setBehavior(Behavior.WANDER);
        var contents = doll.contents();

        helper.assertTrue(doll.toggleActivation(player) == null, "Activation succeeds with a completed carrier");
        helper.assertBlockPresent(Blocks.AIR, position);
        var entities = level.getEntitiesOfClass(DollEntity.class, new AABB(absolute));
        helper.assertValueEqual(entities.size(), 1, "Activation replaces the block with one doll entity");
        var entity = entities.getFirst();
        helper.assertTrue(entity.active(), "The replacement doll starts active");
        helper.assertTrue(entity.mayEdit(player), "The owner can still edit the replacement doll");
        assertContents(helper, entity.contents(), contents);
        helper.assertTrue(entity.mayWander() && !entity.canApproachCrank(), "A doll set to wander cannot be recruited");
        entity.setBehavior(Behavior.CRANK);
        helper.assertTrue(entity.canApproachCrank(), "Selecting crank work allows a nearby crank to recruit the doll");

        BlockPos stopPosition = position.east();
        BlockPos stopAbsolute = helper.absolutePos(stopPosition);
        helper.setBlock(stopPosition.below(), Blocks.STONE);
        entity.setPos(Vec3.atBottomCenterOf(stopAbsolute));
        entity.setHealth(12);
        entity.calculateEntityAnimation(false);
        helper.assertTrue(entity.dollView().walkAnimationSpeed() > 0, "A moving doll publishes a walking animation speed");
        entity.joinCrank(stopAbsolute.north(), null);
        var start = entity.position();
        entity.walkAtCrank(start.add(0.25, 0, 0), Vec3.atCenterOf(stopAbsolute.north()));
        entity.showCrankWork(Work.CRANKING, 1);
        helper.assertValueEqual(entity.dollView().work(), Work.CRANKING, "A doll pushing a crank reports the pushing pose");
        helper.assertTrue(entity.dollView().walkAnimationSpeed() > 0, "A crank-driven step advances the preview");
        entity.showCrankWork(Work.BLOCKED, 1);
        helper.assertValueEqual(entity.dollView().walkAnimationSpeed(), 0.0F, "A blocked crank stops the walking animation");
        entity.setBehavior(Behavior.WANDER);
        helper.assertTrue(!entity.isWorkingAtCrank(stopAbsolute.north()) && !entity.pushingCrank(),
                "Selecting wander releases the crank and clears the pushing animation");
        helper.assertTrue(entity.mayWander() && !entity.canApproachCrank(),
                "The doll can wander without being recruited again");
        var stoppedContents = entity.contents();

        helper.setBlock(stopPosition, Blocks.STONE);
        helper.assertValueEqual(entity.toggleActivation(player), "doll.data_energistics.blocked_deactivation",
                "Deactivation cannot replace an occupied position");
        helper.assertBlockPresent(Blocks.STONE, stopPosition);
        helper.assertTrue(entity.active() && entity.isAlive(), "A failed conversion keeps the working doll");
        assertContents(helper, entity.contents(), stoppedContents);

        helper.setBlock(stopPosition, Blocks.AIR);
        helper.assertTrue(entity.toggleActivation(player) == null, "The doll can stop on a free cell");
        helper.assertBlockPresent(DEBlocks.DOLL.get(), stopPosition);
        helper.assertBlockPresent(Blocks.AIR, position);
        helper.assertEntityNotPresent(DEEntities.DOLL.get());
        DollBlockEntity stopped = helper.getBlockEntity(stopPosition);
        assertContents(helper, stopped.contents(), stoppedContents);
        helper.assertValueEqual(stopped.getCustomName(), name, "The stopped doll retains its custom name");
        helper.assertTrue(stopped.mayEdit(player) && stopped.dollView().locked(), "The stopped doll retains its owner and lock");
        helper.assertValueEqual(stopped.dollView().walkAnimationSpeed(), 0.0F, "A doll block has no walking animation");
        helper.succeed();
    }

    @TestHolder("doll_walks_to_nearest_reachable_crank")
    @GameTest(template = "empty_50x32x50", timeoutTicks = 240)
    public static void dollWalksToNearestReachableCrank(GameTestHelper helper) {
        for (int x = 0; x < 17; x++) {
            for (int z = 0; z < 17; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        var start = new BlockPos(8, 2, 8);
        var near = new BlockPos(13, 2, 8);
        var far = new BlockPos(8, 2, 14);
        var withoutRod = new BlockPos(6, 2, 8);
        placeCrank(helper, far, 1);
        placeCrank(helper, withoutRod, 0);
        var nearest = placeCrank(helper, near, 1);
        helper.setBlock(new BlockPos(10, 2, 8), Blocks.STONE);
        helper.setBlock(new BlockPos(10, 3, 8), Blocks.STONE);

        var level = helper.getLevel();
        BlockPos home = helper.absolutePos(start);
        var doll = DEEntities.DOLL.get().create(level);
        helper.assertTrue(doll != null, "The doll entity can be created");
        var carrier = new ItemStack(DEItems.MOB_DATA_CARRIER.get());
        carrier.set(DEDataComponents.MOB_DATA_CARRIER.get(), new MobDataCarrierItemData(ResourceLocation.withDefaultNamespace("pig"), 1, 1));
        var inventory = new DollInventory();
        inventory.setItem(DollInventory.CARRIER, carrier);
        var owner = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "crank-test"),
                ClientInformation.createDefault());
        doll.setPos(Vec3.atBottomCenterOf(home));
        doll.initialize(owner.getUUID(), home, inventory.snapshot(DollAppearance.DEFAULT, DollContents.MAX_HEALTH, Behavior.WANDER));
        helper.assertTrue(level.addFreshEntity(doll), "The doll can spawn on the test floor");
        helper.assertTrue(doll.toggleActivation(owner) == null, "The doll can activate with a complete carrier");
        doll.setBehavior(Behavior.CRANK);

        var target = nearest.getBlockPos();
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(doll.navigatingToCrank(), "The doll starts a navigation route to a crank out of reach");
            helper.assertTrue(doll.isWorkingAtCrank(target), "The nearest eligible crank reserves the doll's work station");
        }).thenWaitUntil(() -> {
            helper.assertValueEqual(doll.dollView().work(), Work.CRANKING, "The doll walks around the obstacle and starts turning the crank");
            helper.assertTrue(doll.isWorkingAtCrank(target), "The doll reaches the nearest eligible crank");
        }).thenSucceed();
    }

    private static CrankBlockEntity placeCrank(GameTestHelper helper, BlockPos pos, int rods) {
        var charger = AEBlocks.CHARGER.block();
        helper.setBlock(pos.below(), charger.getOrientationStrategy().setFacing(charger.defaultBlockState(), Direction.NORTH));
        var block = AEBlocks.CRANK.block();
        helper.setBlock(pos, block.getOrientationStrategy().setFacing(block.defaultBlockState(), Direction.UP));
        CrankBlockEntity crank = helper.getBlockEntity(pos);
        ((CrankRodAccess) crank).setRodCount(rods);
        return crank;
    }

    private static void placeOnFloor(GameTestHelper helper, BlockPos position, ItemStack stack) {
        placeOnFloor(helper, position, stack, helper.makeMockPlayer(GameType.SURVIVAL));
    }

    private static void placeOnFloor(GameTestHelper helper, BlockPos position, ItemStack stack, Player player) {
        helper.setBlock(position.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(position.below());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(floor.above()), Direction.UP, floor, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.assertTrue(stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(), "Doll placement succeeds");
    }

    private static void assertContents(GameTestHelper helper, @Nullable DollContents actual, DollContents expected) {
        helper.assertTrue(actual != null, "The doll retains its contents");
        helper.assertValueEqual(actual.appearance(), expected.appearance(), "The doll retains its appearance");
        helper.assertValueEqual(actual.health(), expected.health(), "The doll retains its health");
        helper.assertValueEqual(actual.behavior(), expected.behavior(), "The doll retains its selected behavior");
        for (int slot = 0; slot < DollInventory.SIZE; slot++) {
            helper.assertTrue(ItemStack.matches(actual.slots().get(slot), expected.slots().get(slot)), "The doll retains slot " + slot);
        }
    }
}
