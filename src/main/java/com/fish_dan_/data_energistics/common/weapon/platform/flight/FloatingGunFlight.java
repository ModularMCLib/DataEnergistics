package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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

    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(FloatingGunFlight.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(FloatingGunFlight.class,
            EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Float> AIM_YAW = SynchedEntityData.defineId(FloatingGunFlight.class,
            EntityDataSerializers.FLOAT);
    private @Nullable GunNavigation navigation;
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

    public FloatingGunFlight(EntityType<? extends FloatingGunFlight> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    FloatingGunFlight(ServerPlayer owner, GunForm form, GunNavigation navigation) {
        this(DEEntities.FLOATING_GUN_FLIGHT.get(), owner.level());
        this.navigation = navigation;
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        setForm(form);
    }

    void setForm(GunForm form) {
        entityData.set(FORM, form.ordinal());
    }

    public GunForm form() {
        return GunForm.ALL.get(entityData.get(FORM));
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

    void face(Vec3 direction) {
        GunAim aim = GunAim.fromDirection(direction.x, direction.y, direction.z, getYRot());
        entityData.set(AIM_YAW, aim.yaw());
        setYRot(Mth.approachDegrees(getYRot(), aim.yaw(), 12));
        setXRot(aim.pitch());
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
        if (navigation != null) navigation.tick();
        else if (level().isClientSide) interpolate();
        else discard();
    }

    private void interpolate() {
        previousVisualVelocity = visualVelocity;
        previousVisualAcceleration = visualAcceleration;
        Vec3 velocity = getDeltaMovement();
        visualVelocity = visualVelocity.lerp(velocity, .35);
        visualAcceleration = visualAcceleration.lerp(velocity.subtract(receivedVelocity), .35);
        receivedVelocity = velocity;
        float bearing = entityData.get(AIM_YAW);
        if (tickCount == 1) previousAimYaw = aimYaw = bearing;
        else {
            previousAimYaw = aimYaw;
            aimYaw = Mth.rotLerp(1.0f / 3, aimYaw, bearing);
        }
        float previousYaw = getYRot();
        if (interpolationTicks > 0) {
            double amount = 1.0 / interpolationTicks--;
            setPos(position().lerp(interpolationTarget, amount));
            setYRot((float) (getYRot() + Mth.wrapDegrees(interpolationYaw - getYRot()) * amount));
            setXRot((float) Mth.lerp(amount, getXRot(), interpolationPitch));
        }
        previousVisualTurn = visualTurn;
        visualTurn = Mth.lerp(.35f, visualTurn, Mth.wrapDegrees(getYRot() - previousYaw));
    }

    @Override
    public void onRemovedFromLevel() {
        if (navigation != null) navigation.removed();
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
