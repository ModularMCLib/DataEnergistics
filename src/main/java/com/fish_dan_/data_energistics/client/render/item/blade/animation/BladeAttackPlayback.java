package com.fish_dan_.data_energistics.client.render.item.blade.animation;

import com.fish_dan_.data_energistics.client.render.item.blade.BladeGripPose;
import com.fish_dan_.data_energistics.client.render.item.blade.effect.BladeSlashRenderer;
import com.fish_dan_.data_energistics.common.item.powered.LightSaberColorData;
import com.fish_dan_.data_energistics.common.item.powered.PoweredSwordItem;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeSwing;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeWeapon;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Both camera perspectives sample the same server-accepted swings. */
public final class BladeAttackPlayback {

    private static final Int2ObjectOpenHashMap<BladeAttackPlayback> SWINGS = new Int2ObjectOpenHashMap<>();
    private static @Nullable ClientLevel world;

    private final Player player;
    private final BladeWeapon weapon;
    private final BladeSwing swing;
    private final int started;
    private final @Nullable Matrix4f precedingPose;
    private boolean impacted;
    private float hitTick = Float.POSITIVE_INFINITY;
    private @Nullable Vec3 pendingContact;

    private BladeAttackPlayback(Player player, BladeWeapon weapon, BladeSwing swing, @Nullable Matrix4f precedingPose) {
        this.player = player;
        this.weapon = weapon;
        this.swing = swing;
        this.started = player.tickCount;
        this.precedingPose = precedingPose;
    }

    public static void begin(Player player, BladeWeapon weapon, BladeSwing swing) {
        ClientLevel level = (ClientLevel) player.level();
        if (world != level) {
            clear();
            world = level;
        }
        BladeAttackPlayback previous = active(player);
        Matrix4f precedingPose = previous == null ? null : previous.sample(player.tickCount - previous.started);
        SWINGS.put(player.getId(), new BladeAttackPlayback(player, weapon, swing, precedingPose));
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (world != minecraft.level) {
            clear();
            world = minecraft.level;
        }
        if (SWINGS.isEmpty()) return;
        var entries = Int2ObjectMaps.fastIterator(SWINGS);
        while (entries.hasNext()) {
            BladeAttackPlayback playback = entries.next().getValue();
            Player player = playback.player;
            int elapsed = player.tickCount - playback.started;
            if (!player.isAlive() || player.isUsingItem() || !playback.weapon.matches(player.getMainHandItem()) || elapsed >= playback.swing.duration()) {
                entries.remove();
            } else if (!playback.impacted && elapsed >= playback.swing.impactTick()) {
                playback.impacted = true;
                if (player == minecraft.player) player.resetAttackStrengthTicker();
                boolean heavy = playback.swing == BladeSwing.HEAVY;
                if (!player.isSilent()) player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                        SoundEvents.TRIDENT_THROW.value(), player.getSoundSource(), heavy ? 0.55F : 0.32F, heavy ? 0.72F : 1.18F, false);
                if (playback.pendingContact != null) {
                    playback.playImpact(playback.pendingContact);
                    playback.pendingContact = null;
                }
            }
        }
    }

    public static void hit(Player player, Vec3 contact) {
        BladeAttackPlayback playback = active(player);
        if (playback == null || player.isUsingItem() || Float.isFinite(playback.hitTick)) return;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        playback.hitTick = Math.max(playback.swing.impactTick(), player.tickCount - playback.started + partial);
        if (playback.impacted) playback.playImpact(contact);
        else playback.pendingContact = contact;
    }

    private void playImpact(Vec3 contact) {
        boolean heavy = swing == BladeSwing.HEAVY;
        if (!player.isSilent()) player.level().playLocalSound(contact.x, contact.y, contact.z,
                heavy ? SoundEvents.MACE_SMASH_AIR : SoundEvents.TRIDENT_HIT, player.getSoundSource(),
                heavy ? 0.82F : 0.48F, heavy ? 0.75F : 1.15F, false);
        var random = player.getRandom();
        for (int i = 0; i < (heavy ? 12 : 6); i++) {
            player.level().addParticle(ParticleTypes.ELECTRIC_SPARK, contact.x, contact.y, contact.z,
                    random.triangle(0, 0.35), random.triangle(0.06, 0.32), random.triangle(0, 0.35));
        }
    }

    /** Short, damped camera roll on a confirmed hit. It does not change the player's aim. */
    public static float impactRoll(Player player, float partialTick) {
        BladeAttackPlayback playback = active(player);
        if (playback == null || player.isUsingItem()) return 0;
        float age = player.tickCount - playback.started + partialTick - playback.hitTick;
        if (age <= 0 || age >= 2.5F) return 0;
        float direction = playback.weapon == BladeWeapon.LIGHT_SABER && player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        float peak = switch (playback.swing) {
            case FOREHAND -> 0.9F;
            case BACKHAND -> -0.9F;
            case DIAGONAL -> 1.05F;
            case HEAVY -> 1.65F;
        };
        float damping = 1 - age / 2.5F;
        return direction * peak * Mth.sin(age * Mth.TWO_PI / 2.5F) * damping * damping;
    }

    public static void renderTrail(LivingEntity player, float partialTick, BladeGripPose grip, PoseStack poses, MultiBufferSource buffers) {
        BladeAttackPlayback playback = active(player);
        if (playback == null || player.isUsingItem() || player.isInvisible()) return;
        float tick = playback.motionTick(player.tickCount - playback.started + partialTick);
        renderTrail(player.getMainHandItem(), playback.weapon, playback.swing, tick, grip, poses, buffers);
    }

    public static void renderExecutionTrail(ItemStack stack, float tick, BladeGripPose grip, PoseStack poses, MultiBufferSource buffers) {
        renderTrail(stack, BladeWeapon.SANCTIFIER, BladeSwing.HEAVY, tick, grip, poses, buffers);
    }

    private static void renderTrail(ItemStack stack, BladeWeapon weapon, BladeSwing swing, float tick, BladeGripPose grip,
                                    PoseStack poses, MultiBufferSource buffers) {
        float age = tick - swing.impactTick();
        float fade = swing == BladeSwing.HEAVY ? 3.5F : 2.4F;
        if (tick <= BladeAttackMotion.cutStart(swing) || age >= fade) return;
        if (weapon == BladeWeapon.LIGHT_SABER && ((PoweredSwordItem) stack.getItem()).getAECurrentPower(stack) <= 0) return;
        int color = ARGB32.lerp(0.28F, LightSaberColorData.getBladeColor(stack), 0xFFFFFF);
        float opacity = 1 - Math.max(0, age / fade);
        BladeSlashRenderer.render(weapon, swing, color, BladeAttackMotion.fraction(swing, tick), opacity * opacity, grip, poses, buffers);
    }

    public static boolean isSwinging(Player player) {
        return active(player) != null;
    }

    public static @Nullable Matrix4f motion(LivingEntity player, float partialTick) {
        if (player.isUsingItem()) return null;
        BladeAttackPlayback playback = active(player);
        if (playback != null) return playback.sample(player.tickCount - playback.started + partialTick);
        // Vanilla still owns block mining and supplies its main-hand swing.
        if (player.swinging && player.swingingArm == InteractionHand.MAIN_HAND) {
            BladeWeapon weapon = BladeWeapon.of(player.getMainHandItem());
            if (weapon != null) {
                return BladeAttackMotion.sample(weapon, BladeSwing.FOREHAND, player.getAttackAnim(partialTick) * BladeSwing.FOREHAND.duration());
            }
        }
        return null;
    }

    private static @Nullable BladeAttackPlayback active(LivingEntity player) {
        BladeAttackPlayback playback = SWINGS.get(player.getId());
        return playback != null && playback.player == player && playback.weapon.matches(player.getMainHandItem()) ? playback : null;
    }

    private @Nullable Matrix4f sample(float elapsed) {
        if (elapsed >= swing.duration()) return null;
        return BladeAttackMotion.sample(weapon, swing, motionTick(elapsed), precedingPose);
    }

    /** Spend the hit stop out of the finish hold. Never rewind a delayed confirmation or delay the next input. */
    private float motionTick(float elapsed) {
        if (elapsed <= hitTick || elapsed >= swing.repeatTick() - 0.5F) return elapsed;
        return Math.max(hitTick, elapsed - (swing == BladeSwing.HEAVY ? 1.15F : 0.65F));
    }

    public static void clear() {
        SWINGS.clear();
        world = null;
    }
}
