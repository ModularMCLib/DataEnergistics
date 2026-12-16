package com.fish_dan_.data_energistics.integration.ae.ae2.crank;

import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

public final class CrankRodInteraction {

    private CrankRodInteraction() {}

    public static boolean holdingRod(Player player, InteractionHand hand) {
        return player.getItemInHand(hand).is(DEItems.CRANK_ROD.get());
    }

    public static boolean removingRod(Player player) {
        return player.isShiftKeyDown() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
    }

    public static Ray ray(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 limit = eye.add(player.getViewVector(1).scale(player.blockInteractionRange()));
        BlockHitResult obstruction = player.level().clip(new ClipContext(eye, limit, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return new Ray(eye, limit, obstruction, eye.distanceToSqr(obstruction.getLocation()));
    }

    public static void interact(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        if (player.isSpectator()) return;
        boolean attach = holdingRod(player, hand);
        if (!attach && !removingRod(player)) return;

        var level = player.serverLevel();
        if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) || !player.mayInteract(level, pos) || !(level.getBlockEntity(pos) instanceof WoodenCrankBlockEntity crank)) return;
        var hit = ray(player).hit(crank, attach);
        if (hit == null || crank.isTurningManually() || crank.isOccupiedByDolls()) return;

        int arm = hit.arm();
        if (attach) {
            if (crank.hasRod(arm)) {
                player.displayClientMessage(Component.translatable("item.data_energistics.crank_rod.occupied"), true);
                return;
            }
            ItemStack held = player.getItemInHand(hand);
            if (!player.mayUseItemAt(pos, player.getDirection(), held)) return;
            crank.setRod(arm, true);
            held.consume(1, player);
        } else {
            crank.setRod(arm, false);
            ItemStack rod = new ItemStack(DEItems.CRANK_ROD.get());
            if (!player.addItem(rod)) player.drop(rod, false);
        }
    }

    public record Ray(Vec3 eye, Vec3 limit, BlockHitResult obstruction, double obstructionDistance) {

        public CrankRodGeometry.@Nullable Hit hit(WoodenCrankBlockEntity crank, boolean attach) {
            if (attach && !CrankRodGeometry.horizontal(crank)) return null;
            if (!attach && crank.getRodMask() == 0) return null;

            var geometry = new CrankRodGeometry(crank, crank.getAngle(0));
            var hit = geometry.hit(eye, limit, crank.getRodMask());
            if (hit == null || (!attach && !hit.rod())) return null;
            if (obstruction.getType() != HitResult.Type.MISS && !obstruction.getBlockPos().equals(crank.getBlockPos()) && obstructionDistance + 1e-6 < hit.distance()) return null;
            return hit;
        }
    }
}
