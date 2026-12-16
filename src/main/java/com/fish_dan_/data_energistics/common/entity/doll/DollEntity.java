package com.fish_dan_.data_energistics.common.entity.doll;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.entity.doll.ai.DollWanderGoal;
import com.fish_dan_.data_energistics.common.item.decor.DollPlacement;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.NearbyCrankSearch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public final class DollEntity extends PathfinderMob implements DollHost {

    public static final int ACTIVITY_RADIUS = 8;
    public static final double WALK_SPEED = 0.24;
    public static final float MODEL_SCALE = 0.48F;

    private static final int CRANK_RETRY_TICKS = 40;
    private static final String SAVE_KEY = "Doll";
    private static final EntityDataAccessor<Optional<UUID>> SKIN = SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> SLIM = SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ACTIVE = SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> CRANK_POS = SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Byte> CRANK_ARM = SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.BYTE);
    private static final ObjectList<EntityDataAccessor<ItemStack>> DISPLAY = ObjectImmutableList.of(
            equipmentData(), equipmentData(), equipmentData(), equipmentData(), equipmentData(), equipmentData());

    private final DollInventory dollInventory = new DollInventory();
    private Optional<UUID> owner = Optional.empty();
    private BlockPos home = BlockPos.ZERO;
    private boolean locked;
    private Behavior behavior = Behavior.CRANK;
    private @Nullable BlockPos crankPosition;
    private boolean navigatingToCrank;
    private Work crankWork = Work.ROAMING;
    private int crankWorkers;
    private int nextCrankSearch;
    private long lastCrankStep;
    private float crankStepSpeed;

    public DollEntity(EntityType<? extends DollEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        dollInventory.addListener(inventory -> syncEquipment());
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, DollContents.MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, WALK_SPEED).add(Attributes.FOLLOW_RANGE, 12);
    }

    private static EntityDataAccessor<ItemStack> equipmentData() {
        return SynchedEntityData.defineId(DollEntity.class, EntityDataSerializers.ITEM_STACK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN, Optional.empty());
        builder.define(SLIM, false);
        builder.define(ACTIVE, false);
        builder.define(CRANK_POS, BlockPos.ZERO);
        builder.define(CRANK_ARM, (byte) -1);
        for (EntityDataAccessor<ItemStack> slot : DISPLAY) builder.define(slot, ItemStack.EMPTY);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new DollWanderGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 4.0F) {

            @Override
            public boolean canUse() {
                return mayWander() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return mayWander() && super.canContinueToUse();
            }
        });
    }

    public void initialize(UUID owner, BlockPos home, DollContents contents) {
        this.owner = Optional.of(owner);
        this.home = home.immutable();
        restrictTo(this.home, ACTIVITY_RADIUS);
        applyAppearance(contents.appearance());
        behavior = contents.behavior();
        setHealth(contents.health());
        dollInventory.restore(contents.slots());
    }

    public BlockPos home() {
        return home;
    }

    public boolean active() {
        return entityData.get(ACTIVE);
    }

    public boolean mayWander() {
        return active() && isAlive() && crankPosition == null;
    }

    public boolean canApproachCrank() {
        return availableForCrank() && tickCount >= nextCrankSearch && isWithinRestriction(blockPosition());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (canApproachCrank() && level() instanceof ServerLevel server) {
            if (!NearbyCrankSearch.assignNearest(server, this)) deferCrankSearch();
        }
    }

    /** Allows a crank to reconnect a saved worker without applying the new-recruit cooldown. */
    public boolean availableForCrank() {
        return behavior == Behavior.CRANK && mayWander();
    }

    @Override
    public void setBehavior(Behavior behavior) {
        if (this.behavior == behavior) return;
        this.behavior = behavior;
        if (behavior == Behavior.WANDER) clearCrank();
        else nextCrankSearch = tickCount;
    }

    public void deferCrankSearch() {
        nextCrankSearch = tickCount + CRANK_RETRY_TICKS;
    }

    public boolean joinCrank(BlockPos position, @Nullable Path approach) {
        getNavigation().stop();
        if (approach != null && !getNavigation().moveTo(approach, 1.0)) return false;
        crankPosition = position.immutable();
        navigatingToCrank = approach != null;
        setDeltaMovement(Vec3.ZERO);
        return true;
    }

    public boolean navigatingToCrank() {
        return navigatingToCrank;
    }

    public void finishCrankApproach() {
        getNavigation().stop();
        navigatingToCrank = false;
        setDeltaMovement(Vec3.ZERO);
    }

    public boolean isWorkingAtCrank(BlockPos position) {
        return active() && isAlive() && position.equals(crankPosition);
    }

    public void leaveCrank(BlockPos position) {
        if (position.equals(crankPosition)) clearCrank();
    }

    public double crankWalkingSpeed() {
        return Math.min(WALK_SPEED, getAttributeValue(Attributes.MOVEMENT_SPEED));
    }

    public void walkAtCrank(Vec3 feet, Vec3 grip) {
        Vec3 start = position();
        move(MoverType.SELF, feet.subtract(start));
        crankStepSpeed = animationSpeed(position().subtract(start).horizontalDistance());
        lastCrankStep = level().getGameTime();
        Vec3 facing = grip.subtract(position());
        float yaw = (float) (Mth.atan2(facing.z, facing.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(0);
    }

    public void gripCrank(BlockPos pos, int arm) {
        entityData.set(CRANK_POS, pos);
        entityData.set(CRANK_ARM, (byte) arm);
    }

    public void showCrankWork(Work behavior, int workers) {
        crankWork = behavior;
        crankWorkers = workers;
    }

    public BlockPos crankAnchor() {
        return entityData.get(CRANK_POS);
    }

    public int crankArm() {
        return entityData.get(CRANK_ARM);
    }

    @Override
    public void travel(Vec3 travel) {
        if (crankPosition == null || navigatingToCrank) {
            super.travel(travel);
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    private void clearCrank() {
        if (navigatingToCrank) finishCrankApproach();
        crankPosition = null;
        crankStepSpeed = 0;
        entityData.set(CRANK_ARM, (byte) -1);
        showCrankWork(Work.ROAMING, 0);
    }

    public DollAppearance appearance() {
        return new DollAppearance(entityData.get(SKIN), entityData.get(SLIM));
    }

    @Override
    public void applyAppearance(DollAppearance appearance) {
        entityData.set(SKIN, appearance.skin());
        entityData.set(SLIM, appearance.slim());
        if (!level().isClientSide) appearance.skin().ifPresent(id -> DollSkinServer.appearanceChanged(this, id));
    }

    @Override
    public Component getName() {
        var skin = entityData.get(SKIN);
        if (hasCustomName() || skin.isEmpty()) return super.getName();
        UUID id = skin.orElseThrow();
        if (level() instanceof ServerLevel serverLevel) {
            var name = DollSkinServer.name(serverLevel, id);
            if (name != null) return Component.literal(name);
        } else {
            var name = ClientDollSkins.name(id);
            if (name != null) return Component.literal(name);
        }
        return super.getName();
    }

    @Override
    public DollInventory dollInventory() {
        return dollInventory;
    }

    @Override
    public View dollView() {
        float speed = walkAnimation.speed();
        if (crankPosition != null && !navigatingToCrank) {
            speed = crankWork != Work.BLOCKED && level().getGameTime() - lastCrankStep <= 1 ? crankStepSpeed : 0;
        }
        int walkSpeed = active() ? Math.round(speed * View.WALK_SPEED_STEPS) : 0;
        Work work = crankPosition != null ? crankWork : walkSpeed > 0 ? Work.ROAMING : Work.IDLE;
        return new View(appearance(), getHealth(), active(), locked, work, crankWorkers, walkSpeed, behavior);
    }

    private static float animationSpeed(double stepDistance) {
        return (float) Math.min(stepDistance * 4.0, 1.0);
    }

    public void preview(View view, DollAppearance appearance, DollInventory inventory) {
        applyAppearance(appearance);
        entityData.set(ACTIVE, view.active());
        entityData.set(CRANK_ARM, (byte) (view.work() == Work.CRANKING || view.work() == Work.BLOCKED ? 0 : -1));
        for (int slot = 0; slot < DISPLAY.size(); slot++) setDisplayItem(slot, inventory.getItem(slot));
    }

    private void syncEquipment() {
        if (level().isClientSide()) return;
        for (int slot = 0; slot < DISPLAY.size(); slot++) setDisplayItem(slot, dollInventory.getItem(slot));
    }

    private void setDisplayItem(int slot, ItemStack stack) {
        EntityDataAccessor<ItemStack> accessor = DISPLAY.get(slot);
        if (!ItemStack.matches(entityData.get(accessor), stack)) entityData.set(accessor, stack.copy());
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot equipment) {
        int slot = DollInventory.displaySlot(equipment);
        if (level().isClientSide() && slot >= 0) return entityData.get(DISPLAY.get(slot));
        return super.getItemBySlot(equipment);
    }

    @Override
    public boolean mayEdit(Player player) {
        return isAlive() && player.level() == level() && player.distanceToSqr(this) <= 64 && owner.filter(player.getUUID()::equals).isPresent() && player.mayInteract(level(), blockPosition());
    }

    @Override
    public @Nullable String toggleActivation(ServerPlayer player) {
        if (active()) {
            var block = DollPlacement.deactivate(player, this);
            if (block == null) return "doll.data_energistics.blocked_deactivation";
            clearCrank();
            DollMenu.open(player, block);
        } else {
            if (!DollInventory.canActivate(dollInventory.getItem(DollInventory.CARRIER))) return "doll.data_energistics.carrier_required";
            locked = true;
            entityData.set(ACTIVE, true);
        }
        return null;
    }

    @Override
    public @Nullable String toggleLock() {
        if (active()) return "doll.data_energistics.stop_first";
        locked = !locked;
        return null;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer) || !mayEdit(player)) return InteractionResult.PASS;

        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            ItemStack packed = contents().asItem(getCustomName());
            discard();
            player.getInventory().placeItemBackInInventory(packed);
        } else {
            DollMenu.open(serverPlayer, this);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        // The carried inventory follows equipment drop rules, including with mob loot disabled.
        clearCrank();
        for (int slot = 0; slot < DollInventory.SIZE; slot++) {
            ItemStack item = dollInventory.removeItemNoUpdate(slot);
            if (!item.isEmpty()) spawnAtLocation(item);
        }
        spawnAtLocation(DollContents.empty(appearance(), behavior).asItem(getCustomName()));
    }

    /** Snapshots the entity's portable state on the server thread. */
    public DollContents contents() {
        return dollInventory.snapshot(appearance(), getHealth(), behavior);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        SavedDoll state = new SavedDoll(owner, home, contents(), active(), locked);
        tag.put(SAVE_KEY, SavedDoll.CODEC.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), state).getOrThrow());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
            home = blockPosition();
            restrictTo(home, ACTIVITY_RADIUS);
            return;
        }

        SavedDoll.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.getCompound(SAVE_KEY))
                .resultOrPartial(error -> Data_Energistics.LOGGER.error("Invalid doll data for {}: {}", getUUID(), error))
                .ifPresent(state -> {
                    owner = state.owner();
                    home = state.home();
                    restrictTo(home, ACTIVITY_RADIUS);
                    applyAppearance(state.contents().appearance());
                    behavior = state.contents().behavior();
                    setHealth(state.contents().health());
                    dollInventory.restore(state.contents().slots());
                    entityData.set(ACTIVE, state.active() && DollInventory.canActivate(dollInventory.getItem(DollInventory.CARRIER)));
                    locked = state.locked() || active();
                });
    }

    private record SavedDoll(Optional<UUID> owner, BlockPos home, DollContents contents, boolean active, boolean locked) {

        private static final Codec<SavedDoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(SavedDoll::owner),
                BlockPos.CODEC.fieldOf("home").forGetter(SavedDoll::home),
                DollContents.CODEC.fieldOf("contents").forGetter(SavedDoll::contents),
                Codec.BOOL.optionalFieldOf("active", false).forGetter(SavedDoll::active),
                Codec.BOOL.optionalFieldOf("locked", false).forGetter(SavedDoll::locked))
                .apply(instance, SavedDoll::new));
    }
}
