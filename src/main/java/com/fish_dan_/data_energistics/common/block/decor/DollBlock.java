package com.fish_dan_.data_energistics.common.block.decor;

import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;

public class DollBlock extends Block implements EntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 5);
    private static final VoxelShape SHAPE = Block.box(3.3428D, 0.0D, 4.40219D, 12.6572D, 13.5D, 14.7D);
    private static final EnumMap<Direction, VoxelShape> SHAPES = createHorizontalFacingShapes(SHAPE);
    private final boolean hasVariants;

    public DollBlock(BlockBehaviour.Properties properties) {
        this(properties, false);
    }

    public DollBlock(BlockBehaviour.Properties properties, boolean hasVariants) {
        super(properties);
        this.hasVariants = hasVariants;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        builder.add(VARIANT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return hasVariants ? state.setValue(VARIANT, DollVariant.fromStack(context.getItemInHand())) : state;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DollBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof DollBlockEntity blockEntity) {
            blockEntity.setPlacement(placer, stack.get(DataComponents.CUSTOM_NAME));
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.is(DEBlocks.DOLL.get()) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof DollBlockEntity doll && doll.mayEdit(player)) {
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
                if (CommonHooks.fireBlockBreak(level, serverPlayer.gameMode.getGameModeForPlayer(), serverPlayer, pos, state).isCanceled() || !doll.mayEdit(player)) return InteractionResult.FAIL;
                var packed = doll.getContents().asItem(doll.getCustomName());
                if (!level.removeBlock(pos, false)) return InteractionResult.FAIL;
                player.getInventory().placeItemBackInInventory(packed);
                return InteractionResult.CONSUME;
            }
            DollMenu.open(serverPlayer, doll);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof DollBlockEntity doll) {
            for (int index = 0; index < drops.size(); index++) {
                ItemStack drop = drops.get(index);
                if (!drop.is(asItem())) continue;
                var result = new ObjectArrayList<>(drops);
                ItemStack item = drop.transmuteCopy(DEItems.DOLL.get());
                item.set(DEDataComponents.DOLL_CONTENTS.get(), doll.getContents());
                if (doll.hasCustomName()) item.set(DataComponents.CUSTOM_NAME, doll.getCustomName());
                result.set(index, item);
                return result;
            }
        }
        return drops;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return this.rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShapeForFacing(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShapeForFacing(state.getValue(FACING));
    }

    private static VoxelShape getShapeForFacing(Direction direction) {
        return SHAPES.get(direction);
    }

    private static EnumMap<Direction, VoxelShape> createHorizontalFacingShapes(VoxelShape shape) {
        EnumMap<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            shapes.put(direction, rotateFromNorth(shape, direction));
        }
        return shapes;
    }

    private static VoxelShape rotateFromNorth(VoxelShape shape, Direction direction) {
        if (direction == Direction.NORTH) {
            return shape;
        }

        VoxelShape[] rotatedShape = { Shapes.empty() };
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> rotatedShape[0] = Shapes.or(rotatedShape[0], switch (direction) {
            case EAST -> Shapes.box(1.0D - maxZ, minY, minX, 1.0D - minZ, maxY, maxX);
            case SOUTH -> Shapes.box(1.0D - maxX, minY, 1.0D - maxZ, 1.0D - minX, maxY, 1.0D - minZ);
            case WEST -> Shapes.box(minZ, minY, 1.0D - maxX, maxZ, maxY, 1.0D - minX);
            default -> throw new IllegalArgumentException(direction.toString());
        }));
        return rotatedShape[0];
    }
}
