package com.fish_dan_.data_energistics.client.render.item.blade.effect;

import com.fish_dan_.data_energistics.client.render.item.blade.BladeGripPose;
import com.fish_dan_.data_energistics.client.render.item.blade.animation.BladeAttackMotion;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeSwing;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeWeapon;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.Mth;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;

/** A tapered afterimage swept by the outer blade, with a narrow white trace at the actual tip. */
public final class BladeSlashRenderer {

    private static final int SEGMENTS = 32;
    private static final float[] DEPTH = { -0.055F, 0, 0.065F, 0.35F, 1 };
    private static final float[] OPACITY = { 0, 1, 0.94F, 0.52F, 0 };
    private static final Matrix4f[][][] STROKES = new Matrix4f[BladeWeapon.values().length][BladeSwing.values().length][SEGMENTS + 1];
    private static final RenderType SLASH = RenderType.create("data_energistics_blade_slash",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 16384, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    static {
        for (BladeWeapon weapon : BladeWeapon.values()) {
            for (BladeSwing swing : BladeSwing.values()) {
                Matrix4f[] samples = STROKES[weapon.ordinal()][swing.ordinal()];
                for (int i = 0; i <= SEGMENTS; i++) {
                    samples[i] = BladeAttackMotion.cut(weapon, swing, i / (float) SEGMENTS);
                }
            }
        }
    }

    private BladeSlashRenderer() {}

    public static void render(BladeWeapon weapon, BladeSwing swing, int color, float fraction, float opacity,
                              BladeGripPose grip, PoseStack poses, MultiBufferSource buffers) {
        Matrix4f[] samples = STROKES[weapon.ordinal()][swing.ordinal()];
        // ItemRenderer centers the saber OBJ. The Sanctifier loader keeps its grip-relative coordinates.
        boolean sanctifier = weapon == BladeWeapon.SANCTIFIER;
        float tipY = sanctifier ? 2.81806F : 2.0555125F;
        float tipZ = sanctifier ? -0.10385F : -0.07346F;
        float width = (swing == BladeSwing.HEAVY ? 0.36F : 0.24F) * tipY;
        VertexConsumer vertices = buffers.getBuffer(SLASH);
        Matrix4f previous = grip.transform(samples[0], new Matrix4f());
        Matrix4f next = new Matrix4f();
        float lastWidth = 0;
        int count = Mth.ceil(fraction * SEGMENTS);
        for (int i = 1; i <= count; i++) {
            float progress = Math.min(fraction, i / (float) SEGMENTS);
            // Complete the last segment at the current tip, even when the cut spans only one rendered frame.
            Matrix4f motion = i > fraction * SEGMENTS ? BladeAttackMotion.cut(weapon, swing, fraction) : samples[i];
            grip.transform(motion, next);
            float depth = width * Mth.sqrt(4 * progress * (1 - progress));
            for (int band = 0; band < DEPTH.length - 1; band++) {
                int outer = tint(color, opacity, band);
                int inner = tint(color, opacity, band + 1);
                vertex(vertices, poses.last(), previous, tipY - lastWidth * DEPTH[band], tipZ, outer);
                vertex(vertices, poses.last(), previous, tipY - lastWidth * DEPTH[band + 1], tipZ, inner);
                vertex(vertices, poses.last(), next, tipY - depth * DEPTH[band + 1], tipZ, inner);
                vertex(vertices, poses.last(), next, tipY - depth * DEPTH[band], tipZ, outer);
            }
            Matrix4f swap = previous;
            previous = next;
            next = swap;
            lastWidth = depth;
        }
    }

    private static int tint(int color, float opacity, int band) {
        return ARGB32.color(Math.round(255 * opacity * OPACITY[band]), band == 1 ? 0xFAFFFF : color);
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Matrix4f blade, float y, float z, int color) {
        vertices.addVertex(pose, blade.m10() * y + blade.m20() * z + blade.m30(),
                blade.m11() * y + blade.m21() * z + blade.m31(),
                blade.m12() * y + blade.m22() * z + blade.m32()).setColor(color);
    }
}
