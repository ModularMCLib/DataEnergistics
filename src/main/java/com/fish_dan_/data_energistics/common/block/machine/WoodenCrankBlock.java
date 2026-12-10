package com.fish_dan_.data_energistics.common.block.machine;

import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;

import appeng.api.implementations.blockentities.ICrankable;
import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public final class WoodenCrankBlock extends AEBaseEntityBlock<WoodenCrankBlockEntity> {

    private static final VoxelShape[] SHAPES = new VoxelShape[Direction.values().length];

    static {
        for (Direction facing : Direction.values()) {
            var rotation = modelRotation(BlockOrientation.get(facing));
            SHAPES[facing.ordinal()] = Shapes.or(
                    rotatedBox(rotation, 6, 0, 6, 10, 3, 10),
                    rotatedBox(rotation, 7, 3, 7, 9, 9, 9),
                    rotatedBox(rotation, 2, 9, 2, 14, 11, 14));
        }
    }

    public WoodenCrankBlock(Properties properties) {
        super(properties);
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.facing();
    }

    public static Quaternionf modelRotation(BlockOrientation orientation) {
        return new Quaternionf(orientation.getQuaternion()).rotateX(-Mth.HALF_PI);
    }

    private static VoxelShape rotatedBox(Quaternionf rotation, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        var a = rotation.transform(new Vector3f(minX - 8, minY - 8, minZ - 8));
        var b = rotation.transform(new Vector3f(maxX - 8, maxY - 8, maxZ - 8));
        return Block.box(Math.round(Math.min(a.x, b.x)) + 8, Math.round(Math.min(a.y, b.y)) + 8, Math.round(Math.min(a.z, b.z)) + 8,
                Math.round(Math.max(a.x, b.x)) + 8, Math.round(Math.max(a.y, b.y)) + 8, Math.round(Math.max(a.z, b.z)) + 8);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getOrientationStrategy().getFacing(state).ordinal()];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var crank = getBlockEntity(level, pos);
        if (crank == null) return InteractionResult.PASS;
        if (!level.isClientSide()) crank.startTurn();
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader reader, BlockPos pos) {
        return !(reader instanceof Level level) || crankable(state, level, pos) != null;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos source, boolean moving) {
        if (!level.isClientSide() && attachedTo(state, pos).equals(source) && !canSurvive(state, level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    public @Nullable ICrankable crankable(BlockState state, Level level, BlockPos pos) {
        return ICrankable.get(level, attachedTo(state, pos), getOrientationStrategy().getFacing(state));
    }

    private BlockPos attachedTo(BlockState state, BlockPos pos) {
        return pos.relative(getOrientationStrategy().getFacing(state).getOpposite());
    }
}
