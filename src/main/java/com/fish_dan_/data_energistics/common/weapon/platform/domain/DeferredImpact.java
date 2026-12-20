package com.fish_dan_.data_energistics.common.weapon.platform.domain;

import com.fish_dan_.data_energistics.common.combat.erasure.EntityErasure;
import com.fish_dan_.data_energistics.common.combat.erasure.strike.ErasureStrike;
import com.fish_dan_.data_energistics.common.entity.projectile.cannon.WeaponDamage;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunImpactEffects;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/** Ordered, typed pending work. Replaying re-enters the original public damage and targeting boundaries. */
@NullMarked
public record DeferredImpact(UUID subject, UUID life, ResourceKey<Level> dimension, Payload payload) {

    public static final Codec<DeferredImpact> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("subject").forGetter(DeferredImpact::subject), UUIDUtil.CODEC.fieldOf("life").forGetter(DeferredImpact::life), Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(DeferredImpact::dimension),
            Payload.CODEC.fieldOf("payload").forGetter(DeferredImpact::payload)).apply(instance, DeferredImpact::new));

    public enum Kind implements StringRepresentable {

        DAMAGE,
        WEAPON,
        SUPPORT,
        STELLAR,
        BINARY,
        ERASURE,
        PUSH;

        @Getter
        private final String serializedName = name().toLowerCase(Locale.ROOT);
    }

    /** Saved work is bound on the server thread just before replay, after its subject has thawed. */
    public sealed interface Payload permits Damage, GunEffect, Erasure, Push {

        /** The persisted kind selects the payload codec without constructing game objects. */
        Codec<Payload> CODEC = StringRepresentable.fromValues(Kind::values).dispatch("kind", Payload::kind, kind -> switch (kind) {
            case DAMAGE -> Damage.CODEC;
            case WEAPON -> Weapon.CODEC;
            case SUPPORT -> Support.CODEC;
            case STELLAR -> Stellar.CODEC;
            case BINARY -> Binary.CODEC;
            case ERASURE -> Erasure.CODEC;
            case PUSH -> Push.CODEC;
        });

        /** Stable discriminator used when the server saves this entry. */
        Kind kind();

        /**
         * Resolve dependencies in the target's level without applying damage. A null action keeps the subject's
         * entries queued in order. The server removes a ready entry before invoking its action exactly once.
         */
        @Nullable
        Consumer<Entity> bind(ServerLevel level);
    }

    /** Drone effects require their owner in the same dimension. Resolve that player once per replay attempt. */
    public sealed interface GunEffect extends Payload permits Weapon, Support, Stellar, Binary {

        /** The firing player's saved identity. */
        UUID owner();

        /** Whether this shot was issued with friendly protection enabled. */
        boolean protect();

        /** Re-enter the normal combat or healing path for a live subject on the server thread. */
        void apply(GunTargeting targeting, LivingEntity target);

        @Override
        default @Nullable Consumer<Entity> bind(ServerLevel level) {
            var player = level.getServer().getPlayerList().getPlayer(owner());
            if (player == null || player.level() != level) return null;
            return target -> {
                if (target instanceof LivingEntity living) apply(new GunTargeting(player, protect()), living);
            };
        }
    }

    public record Support(UUID owner, boolean protect) implements GunEffect {

        static final MapCodec<Support> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Support::owner), Codec.BOOL.fieldOf("protect").forGetter(Support::protect)).apply(instance, Support::new));

        @Override
        public Kind kind() {
            return Kind.SUPPORT;
        }

        @Override
        public void apply(GunTargeting targeting, LivingEntity target) {
            if (target instanceof Player ally) GunImpactEffects.heal(targeting, ally);
        }
    }

    public record Stellar(UUID owner, boolean protect, float damage) implements GunEffect {

        static final MapCodec<Stellar> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Stellar::owner), Codec.BOOL.fieldOf("protect").forGetter(Stellar::protect),
                Codec.FLOAT.fieldOf("damage").forGetter(Stellar::damage)).apply(instance, Stellar::new));

        @Override
        public Kind kind() {
            return Kind.STELLAR;
        }

        @Override
        public void apply(GunTargeting targeting, LivingEntity target) {
            GunImpactEffects.stellarHit(targeting, target, damage);
        }
    }

    public record Binary(UUID owner, boolean protect, double damage) implements GunEffect {

        static final MapCodec<Binary> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Binary::owner), Codec.BOOL.fieldOf("protect").forGetter(Binary::protect),
                Codec.DOUBLE.fieldOf("damage").forGetter(Binary::damage)).apply(instance, Binary::new));

        @Override
        public Kind kind() {
            return Kind.BINARY;
        }

        @Override
        public void apply(GunTargeting targeting, LivingEntity target) {
            GunImpactEffects.binaryBlast(targeting, target, damage);
        }
    }

    public record Damage(DeferredSource source, double amount, boolean direct) implements Payload {

        static final MapCodec<Damage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(DeferredSource.CODEC.fieldOf("source").forGetter(Damage::source),
                Codec.DOUBLE.fieldOf("amount").forGetter(Damage::amount), Codec.BOOL.fieldOf("direct").forGetter(Damage::direct)).apply(instance, Damage::new));

        @Override
        public Kind kind() {
            return Kind.DAMAGE;
        }

        @Override
        public @Nullable Consumer<Entity> bind(ServerLevel level) {
            if (source.playerOwner() && source.owner().map(level.getServer().getPlayerList()::getPlayer).isEmpty()) return null;
            return target -> {
                if (!(target instanceof LivingEntity living)) return;
                var damage = source.restore(level);
                if (target instanceof Player player && damage.getEntity() instanceof Player attacker && (!level.getServer().isPvpAllowed() || !attacker.canHarmPlayer(player))) return;
                if (direct) WeaponDamage.hurt(living, damage, amount);
                else living.hurt(damage, (float) amount);
            };
        }
    }

    public record Weapon(UUID owner, boolean protect, GunForm form, GunAmmunition ammunition, float damage) implements GunEffect {

        static final MapCodec<Weapon> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Weapon::owner), Codec.BOOL.fieldOf("protect").forGetter(Weapon::protect),
                GunForm.CODEC.fieldOf("form").forGetter(Weapon::form), GunAmmunition.CODEC.fieldOf("ammunition").forGetter(Weapon::ammunition),
                Codec.FLOAT.fieldOf("damage").forGetter(Weapon::damage)).apply(instance, Weapon::new));

        @Override
        public Kind kind() {
            return Kind.WEAPON;
        }

        @Override
        public void apply(GunTargeting targeting, LivingEntity target) {
            GunImpactEffects.hit(targeting, target, form, ammunition, damage);
        }
    }

    public record Erasure(ErasureStrike.Persistence strike) implements Payload {

        static final MapCodec<Erasure> CODEC = ErasureStrike.PERSISTENCE_CODEC.fieldOf("strike").xmap(Erasure::new, Erasure::strike);

        @Override
        public Kind kind() {
            return Kind.ERASURE;
        }

        @Override
        public Consumer<Entity> bind(ServerLevel level) {
            return target -> {
                var attempts = new Object2ObjectOpenHashMap<>(strike.attempts());
                attempts.remove(target.getUUID());
                var ready = new ErasureStrike.Persistence(strike.strikeId(), strike.initiatorId(), strike.exemptions(), attempts, strike.encounters(), strike.bypassesProtection(), strike.usable());
                EntityErasure.eraseHit(target, ErasureStrike.restore(ready));
            };
        }
    }

    public record Push(Vec3 velocity) implements Payload {

        static final MapCodec<Push> CODEC = Vec3.CODEC.fieldOf("velocity").xmap(Push::new, Push::velocity);

        @Override
        public Kind kind() {
            return Kind.PUSH;
        }

        @Override
        public Consumer<Entity> bind(ServerLevel level) {
            return target -> target.push(velocity.x, velocity.y, velocity.z);
        }
    }
}
