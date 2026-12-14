package com.fish_dan_.data_energistics.common.entity.projectile;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapPositions;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunRayTrace;

import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;

import java.util.UUID;

public final class SwordQiEntity extends Projectile {

    public static final float WIDTH = 3.0F;
    public static final float HEIGHT = 0.25F;
    public static final float DEPTH = 1.0F;
    private static final double RANGE = 24.0;
    private static final double SPEED = 1.0;
    private static final EntityDataAccessor<ItemStack> WEAPON = SynchedEntityData.defineId(SwordQiEntity.class, EntityDataSerializers.ITEM_STACK);

    private final ObjectSet<UUID> pierced = new ObjectOpenHashSet<>();
    // The leading face starts one depth ahead of the player's eyes.
    private double remainingRange = RANGE - DEPTH;
    private float damage;
    private boolean phaseSwapPending;

    public SwordQiEntity(EntityType<? extends SwordQiEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public SwordQiEntity(ServerLevel level, Player owner, ItemStack weapon, float damage) {
        this(DEEntities.SWORD_QI.get(), level);
        setOwner(owner);
        setYRot(owner.getYRot());
        setXRot(owner.getXRot());
        Vec3 direction = owner.getLookAngle().normalize();
        setDeltaMovement(direction.scale(SPEED));
        setPos(owner.getEyePosition().add(direction.scale(DEPTH)));
        entityData.set(WEAPON, weapon.copyWithCount(1));
        this.damage = damage;
        this.phaseSwapPending = PhaseSwapEnchantment.isPresent(level, weapon);
    }

    public ItemStack weapon() {
        return entityData.get(WEAPON);
    }

    public Orientation orientation() {
        Vec3 motion = getDeltaMovement();
        double speed = motion.length();
        return orientation(speed == 0 ? getLookAngle().normalize() : motion.scale(1 / speed));
    }

    private Orientation orientation(Vec3 forward) {
        // A vertical shot still needs the yaw at launch to establish the view's horizontal axis.
        Vec3 heading = forward.horizontalDistanceSqr() < 1.0E-14 ? calculateViewVector(0, getYRot()) : forward;
        double horizontalLength = heading.horizontalDistance();
        Vec3 lateral = new Vec3(heading.z / horizontalLength, 0, -heading.x / horizontalLength);
        Vec3 up = forward.cross(lateral).normalize();
        return new Orientation(up.cross(forward), up, forward);
    }

    @Override
    protected AABB makeBoundingBox() {
        return SwordQiSweep.boundsAt(position(), orientation());
    }

    @Override
    public void setDeltaMovement(Vec3 movement) {
        super.setDeltaMovement(movement);
        setBoundingBox(makeBoundingBox());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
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
        if (speed == 0.0) {
            discard();
            return;
        }
        double distance = Math.min(speed, remainingRange);
        SwordQiSweep sweep = new SwordQiSweep(from, motion.scale(distance / speed), orientation(motion.scale(1 / speed)));
        double blockContact = firstBlockContact(level, sweep);
        if (blockContact > 0) {
            var source = damageSources().mobProjectile(this, owner);
            for (GunRayTrace.Hit hit : GunRayTrace.collect(level, this, from, sweep.bounds(),
                    target -> target != owner && canHitEntity(target) && !pierced.contains(target.getUUID()) && (!(target instanceof Player player) || level.getServer().isPvpAllowed() && owner.canHarmPlayer(player)),
                    box -> {
                        double contact = sweep.firstContact(box);
                        return contact < blockContact ? sweep.positionAt(contact) : null;
                    })) {
                setPos(hit.position());
                LivingEntity target = hit.target();
                pierced.add(target.getUUID());
                if (target.hurt(source, damage) && phaseSwapPending) {
                    phaseSwapPending = false;
                    PhaseSwapPositions.trySwap(owner, target);
                }
            }
        }
        setPos(sweep.positionAt(Math.min(1, blockContact)));
        remainingRange -= distance;
        if (blockContact <= 1 || remainingRange <= 1.0E-6) discard();
    }

    private double firstBlockContact(ServerLevel level, SwordQiSweep sweep) {
        double first = Double.POSITIVE_INFINITY;
        for (var shape : level.getBlockCollisions(this, sweep.bounds())) {
            for (AABB box : shape.toAabbs()) {
                first = Math.min(first, sweep.firstContact(box));
            }
            if (first == 0) break;
        }
        return first;
    }

    public record Orientation(Vec3 lateral, Vec3 up, Vec3 forward) {}
}
