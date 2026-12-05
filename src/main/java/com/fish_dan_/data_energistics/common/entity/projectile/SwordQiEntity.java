package com.fish_dan_.data_energistics.common.entity.projectile;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunRayTrace;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Set;
import java.util.UUID;

public final class SwordQiEntity extends Projectile {

    private static final double RANGE = 8.0;
    private static final double SPEED = 1.0;
    private static final EntityDataAccessor<ItemStack> WEAPON = SynchedEntityData.defineId(SwordQiEntity.class, EntityDataSerializers.ITEM_STACK);

    private final Set<UUID> pierced = new ObjectOpenHashSet<>();
    private double remainingRange = RANGE;
    private float damage;

    public SwordQiEntity(EntityType<? extends SwordQiEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public SwordQiEntity(ServerLevel level, Player owner, ItemStack weapon, float damage) {
        this(DEEntities.SWORD_QI.get(), level);
        setOwner(owner);
        setPos(owner.getEyePosition());
        setDeltaMovement(owner.getLookAngle().scale(SPEED));
        entityData.set(WEAPON, weapon.copyWithCount(1));
        this.damage = damage;
    }

    public ItemStack weapon() {
        return entityData.get(WEAPON);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WEAPON, ItemStack.EMPTY);
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        Vec3 motion = getDeltaMovement();
        if (!(level() instanceof ServerLevel level)) {
            setPos(from.add(motion));
            return;
        }
        if (!(getOwner() instanceof Player owner) || !owner.isAlive() || owner.isSpectator() || owner.level() != level) {
            discard();
            return;
        }

        double speed = motion.length();
        double distance = Math.min(speed, remainingRange);
        Vec3 end = from.add(motion.normalize().scale(distance));
        var block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = block.getType() == HitResult.Type.BLOCK;
        Vec3 to = blocked ? block.getLocation() : end;
        if (from.distanceToSqr(to) > 0.0) {
            var source = damageSources().mobProjectile(this, owner);
            for (GunRayTrace.Hit hit : GunRayTrace.collect(level, this, from, to, 0.0,
                    target -> target != owner && canHitEntity(target) && !pierced.contains(target.getUUID()) && (!(target instanceof Player player) || level.getServer().isPvpAllowed() && owner.canHarmPlayer(player)))) {
                setPos(hit.position());
                pierced.add(hit.target().getUUID());
                hit.target().hurt(source, damage);
            }
        }
        setPos(to);
        remainingRange -= distance;
        if (blocked || remainingRange <= 1.0E-6 || speed == 0.0) discard();
    }
}
