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
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
            }
        }
    }

    public static void renderTrail(LivingEntity player, float partialTick, BladeGripPose grip, PoseStack poses, MultiBufferSource buffers) {
        BladeAttackPlayback playback = active(player);
        if (playback == null || player.isUsingItem() || player.isInvisible()) return;
        float tick = player.tickCount - playback.started + partialTick;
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
        return BladeAttackMotion.sample(weapon, swing, elapsed, precedingPose);
    }

    public static void clear() {
        SWINGS.clear();
        world = null;
    }
}
