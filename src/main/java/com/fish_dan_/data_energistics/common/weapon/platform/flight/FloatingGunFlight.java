package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunFormation;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTarget;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.EquippedWeaponPlatform;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * A deployed gun's server-owned position. Its item and heat stay in the equipped platform; unloading or removing
 * this visual entity never creates an item. A fresh runtime redeploys it from that authoritative inventory.
 */
public final class FloatingGunFlight extends Entity {

    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(FloatingGunFlight.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(FloatingGunFlight.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Float> AIM_YAW = SynchedEntityData.defineId(FloatingGunFlight.class, EntityDataSerializers.FLOAT);
    private @Nullable ServerPlayer owner;
    private ItemStack platform = ItemStack.EMPTY;
    private int slot;
    private Vec3 destination = Vec3.ZERO;
    private Vec3 facing = Vec3.ZERO;
    private Vec3 previousOwnerPosition = Vec3.ZERO;
    private final FlightRoute route = new FlightRoute((from, to) -> FlightClearance.clear(this, from, to));
    private boolean returning;
    private @Nullable GunRallyPoint rallyCommand;
    private boolean rallyComplete;
    private long commandedAt;
    private int interpolationTicks;
    private Vec3 interpolationTarget = Vec3.ZERO;
    private float interpolationYaw;
    private float interpolationPitch;
    private float aimYaw;
    private float previousAimYaw;
    private Vec3 visualVelocity = Vec3.ZERO;
    private Vec3 previousVisualVelocity = Vec3.ZERO;
    private Vec3 visualAcceleration = Vec3.ZERO;
    private Vec3 previousVisualAcceleration = Vec3.ZERO;
    private Vec3 receivedVelocity = Vec3.ZERO;
    private float visualTurn;
    private float previousVisualTurn;
    private final GunFlightEngagement engagement = new GunFlightEngagement();
    private final GunFlightSpacing spacing = new GunFlightSpacing();

    public FloatingGunFlight(EntityType<? extends FloatingGunFlight> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public FloatingGunFlight(ServerPlayer owner, ItemStack platform, int slot, GunForm form) {
        this(DEEntities.FLOATING_GUN_FLIGHT.get(), owner.level());
        this.owner = owner;
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        this.platform = platform;
        this.slot = slot;
        previousOwnerPosition = owner.position();
        entityData.set(FORM, form.ordinal());
        destination = spacing.following(this, owner.position().add(GunFormation.offset(owner, slot)), owner.getEyePosition());
        setPos(destination.subtract(0, getBbHeight() / 2, 0));
        facing = destination.add(owner.getViewVector(1).scale(10));
        commandedAt = level().getGameTime();
    }

    public GunForm form() {
        return GunForm.values()[entityData.get(FORM)];
    }

    public @Nullable UUID ownerId() {
        return entityData.get(OWNER).orElse(null);
    }

    /** Client interpolation of the target bearing, independent of the hull's turning rate. */
    public float aimingYaw(float partialTick) {
        return Mth.rotLerp(partialTick, previousAimYaw, aimYaw);
    }

    /** Smooths the tracked server velocity independently of position-packet interpolation. */
    public Vec3 flightVelocity(float partialTick) {
        return previousVisualVelocity.lerp(visualVelocity, partialTick);
    }

    public Vec3 flightAcceleration(float partialTick) {
        return previousVisualAcceleration.lerp(visualAcceleration, partialTick);
    }

    public float flightTurnRate(float partialTick) {
        return Mth.lerp(partialTick, previousVisualTurn, visualTurn);
    }

    /** Failed pursuits cool down locally without removing the player's manual lock. */
    public boolean canPursue(LivingEntity target) {
        return engagement.available(target.getUUID(), level().getGameTime());
    }

    /** Whether this server-owned flight still has an unfinished rally command. */
    public boolean rallying() {
        return rallyCommand != null && !rallyComplete;
    }

    /**
     * Called once per platform tick, after target selection and before firing from this entity's current center.
     * The rally command belongs to this gun; null cancels it independently of the other guns.
     */
    public void command(GunForm form, @Nullable LivingEntity target, @Nullable GunRallyPoint rally) {
        GunTarget selected = target != null && canPursue(target) ? GunTarget.trace(this, getBoundingBox().getCenter(), form, target) : null;
        direct(form, selected, rally);
    }

    /** Accepts a selection made at the current center. Relocation or failed pursuit invalidates it before payment. */
    public @Nullable GunTarget direct(GunForm form, @Nullable GunTarget target, @Nullable GunRallyPoint rally) {
        ServerPlayer player = owner;
        if (player == null) throw new IllegalStateException("Only a server-owned floating gun can receive a flight command");
        entityData.set(FORM, form.ordinal());
        Vec3 following = spacing.following(this, player.position().add(GunFormation.offset(player, slot)), player.getEyePosition());
        if (rallyCommand != rally) {
            rallyCommand = rally;
            rallyComplete = false;
            if (rally != null) returning = false;
            route.cancel();
        }
        if (rally != null) {
            BlockPos anchor = BlockPos.containing(rally.position());
            rallyComplete = rallyComplete || !rally.dimension().equals(level().dimension()) || player.position().distanceToSqr(rally.position()) > 320 * 320 ||
                    !level().getChunkSource().hasChunk(anchor.getX() >> 4, anchor.getZ() >> 4);
        }
        // Commands also run while the gun's old chunk is no longer ticking.
        if (distanceToSqr(player) > 320 * 320 || previousOwnerPosition.distanceToSqr(player.position()) > 96 * 96) {
            rallyComplete = true;
            returning = false;
            setPos(following.subtract(0, getBbHeight() / 2, 0));
            setDeltaMovement(Vec3.ZERO);
            route.cancel();
            target = null;
        }
        previousOwnerPosition = player.position();
        commandedAt = level().getGameTime();
        Vec3 center = getBoundingBox().getCenter();
        if (returning && center.distanceToSqr(following) < 4) returning = false;
        destination = following;
        if (rally != null && !rallyComplete && !returning) {
            Vec3 station = rally.formation(slot);
            BlockPos block = BlockPos.containing(station);
            if (center.distanceToSqr(station) <= 1 || !level().getChunkSource().hasChunk(block.getX() >> 4, block.getZ() >> 4)) rallyComplete = true;
            else destination = station;
        }
        if (target == null || returning || rallying() || target.entity() == player) {
            engagement.stop();
        } else {
            Vec3 firingPosition = engagement.destination(this, target, slot, commandedAt);
            if (firingPosition == null) target = null;
            else destination = firingPosition;
        }
        facing = target == null ? destination.add(player.getViewVector(1).scale(10)) : target.solution().impact();
        return target;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FORM, GunForm.NORMAL.ordinal());
        builder.define(OWNER, Optional.empty());
        builder.define(AIM_YAW, 0.0f);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            previousVisualVelocity = visualVelocity;
            previousVisualAcceleration = visualAcceleration;
            Vec3 velocity = getDeltaMovement();
            visualVelocity = visualVelocity.lerp(velocity, .35);
            visualAcceleration = visualAcceleration.lerp(velocity.subtract(receivedVelocity), .35);
            receivedVelocity = velocity;
            previousAimYaw = aimYaw;
            aimYaw = tickCount == 1 ? entityData.get(AIM_YAW) : Mth.rotLerp(1.0f / 3, aimYaw, entityData.get(AIM_YAW));
            if (tickCount == 1) previousAimYaw = aimYaw;
            float previousYaw = getYRot();
            if (interpolationTicks > 0) {
                double amount = 1.0 / interpolationTicks--;
                setPos(position().lerp(interpolationTarget, amount));
                setYRot((float) (getYRot() + Mth.wrapDegrees(interpolationYaw - getYRot()) * amount));
                setXRot((float) Mth.lerp(amount, getXRot(), interpolationPitch));
            }
            previousVisualTurn = visualTurn;
            visualTurn = Mth.lerp(.35f, visualTurn, Mth.wrapDegrees(getYRot() - previousYaw));
            return;
        }
        ServerPlayer player = owner;
        if (player == null || !player.isAlive() || player.isSpectator() || player.level() != level() || EquippedWeaponPlatform.find(player) != platform) {
            discard();
            return;
        }
        if (level().getGameTime() - commandedAt > 10) command(form(), null, rallyCommand);
        Vec3 center = getBoundingBox().getCenter();
        long now = level().getGameTime();
        Vec3 next = route.next(center, destination, now);
        if (next == null) {
            if (engagement.pathFailed(now)) {
                route.cancel();
            } else {
                rallyComplete = true;
                returning = true;
            }
            next = center;
        }
        Vec3 delta = next.subtract(center);
        double speed = Math.min(0.55, delta.length() * 0.16);
        Vec3 direction = delta.normalize();
        Vec3 motion = GunFlightSpacing.steer(this, getDeltaMovement().scale(0.6).add(direction.scale(speed * 0.4)));
        setDeltaMovement(motion);
        Vec3 beforeMove = position();
        move(MoverType.SELF, motion);
        setDeltaMovement(position().subtract(beforeMove));
        Vec3 directionToTarget = facing.subtract(getBoundingBox().getCenter());
        GunAim aim = GunAim.fromDirection(directionToTarget.x, directionToTarget.y, directionToTarget.z, getYRot());
        entityData.set(AIM_YAW, aim.yaw());
        setYRot(Mth.approachDegrees(getYRot(), aim.yaw(), 12));
        setXRot(aim.pitch());
    }

    @Override
    public void onRemovedFromLevel() {
        route.cancel();
        super.onRemovedFromLevel();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        interpolationTarget = new Vec3(x, y, z);
        interpolationYaw = yaw;
        interpolationPitch = pitch;
        interpolationTicks = Math.max(1, steps);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        // The registered noSave visual has no persisted authority; the equipped component redeploys it.
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        // noSave entities are derived from the equipped inventory; commands cannot restore a second owner.
        discard();
    }
}
