package com.fish_dan_.data_energistics.common.enchantment.trident;

import com.fish_dan_.data_energistics.common.combat.damage.IndependentProjectileDamageSource;

import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public final class SkewerFlight {

    private static final String SAVE_KEY = "data_energistics:skewer_flight";
    private static final int HALF_PASS_TICKS = 3;
    private static final int PASS_TICKS = HALF_PASS_TICKS * 2;
    private static final Codec<SkewerFlight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("target").forGetter(flight -> flight.target),
            Vec3.CODEC.fieldOf("launch_motion").forGetter(flight -> flight.launchMotion),
            Codec.floatRange(Float.MIN_VALUE, Float.MAX_VALUE).fieldOf("damage").forGetter(flight -> flight.damage),
            Codec.intRange(0, Enchantment.MAX_LEVEL * PASS_TICKS - 1).fieldOf("ticks_left").forGetter(flight -> flight.ticksLeft))
            .apply(instance, SkewerFlight::new));

    private final UUID target;
    private final Vec3 launchMotion;
    private final Vec3 lateral;
    private final float damage;
    private int ticksLeft;

    public static SkewerFlight start(LivingEntity target, Vec3 motion, float damage, int levels) {
        return new SkewerFlight(target.getUUID(), motion, damage, levels * PASS_TICKS - 1);
    }

    private SkewerFlight(UUID target, Vec3 launchMotion, float damage, int ticksLeft) {
        this.target = target;
        this.launchMotion = launchMotion;
        this.damage = damage;
        this.ticksLeft = ticksLeft;
        Vec3 horizontal = new Vec3(launchMotion.z, 0, -launchMotion.x).normalize();
        lateral = horizontal.lengthSqr() > 0 ? horizontal : new Vec3(1, 0, 0);
    }

    public static @Nullable SkewerFlight load(CompoundTag tag) {
        var saved = tag.get(SAVE_KEY);
        if (saved == null) return null;
        return CODEC.parse(NbtOps.INSTANCE, saved).result().filter(flight -> Double.isFinite(flight.launchMotion.lengthSqr()) && Float.isFinite(flight.damage)).orElse(null);
    }

    public void save(CompoundTag tag) {
        CODEC.encodeStart(NbtOps.INSTANCE, this).result().ifPresent(saved -> tag.put(SAVE_KEY, saved));
    }

    /** Advances one flight tick. Returns false when vanilla should resume on the next tick. */
    public boolean tick(ThrownTrident trident, ServerLevel level) {
        var owner = trident.getOwner();
        if (!(level.getEntity(target) instanceof LivingEntity victim) || !victim.isAlive() || victim.isSpectator() || owner == victim || victim instanceof Player player && owner instanceof Player attacker && (!level.getServer().isPvpAllowed() || !attacker.canHarmPlayer(player))) {
            resume(trident);
            return false;
        }

        int ticksToWaypoint = ticksLeft % HALF_PASS_TICKS + 1;
        boolean approaching = ticksLeft % PASS_TICKS >= HALF_PASS_TICKS;
        Vec3 center = victim.getBoundingBox().getCenter();
        double width = victim.getBbWidth() * 0.5 + 1.15;
        double side = (ticksLeft / PASS_TICKS & 1) == 0 ? 1 : -1;
        Vec3 waypoint = approaching ? center : center.add(lateral.scale(side * width));
        Vec3 from = trident.position();
        Vec3 to = from.lerp(waypoint, 1.0 / ticksToWaypoint);
        if (from.distanceToSqr(center) > 144 || !level.getChunkSource().hasChunk(SectionPos.posToSectionCoord(to.x), SectionPos.posToSectionCoord(to.z)) || level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, trident)).getType() != HitResult.Type.MISS) {
            resume(trident);
            return false;
        }

        Vec3 step = to.subtract(from);
        trident.setDeltaMovement(step);
        if (step.lengthSqr() > 1.0E-7) {
            trident.setYRot((float) (Mth.atan2(step.x, step.z) * Mth.RAD_TO_DEG));
            trident.setXRot((float) (Mth.atan2(step.y, step.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        if (approaching && ticksToWaypoint == 1) {
            var source = trident.damageSources().trident(trident, owner == null ? trident : owner);
            victim.hurt(new IndependentProjectileDamageSource(source), damage);
            trident.playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
        }
        trident.setPos(to);
        trident.hasImpulse = true;
        if (--ticksLeft < 0) {
            resume(trident);
            return false;
        }
        return true;
    }

    private void resume(ThrownTrident trident) {
        trident.setDeltaMovement(launchMotion);
        trident.hasImpulse = true;
    }
}
