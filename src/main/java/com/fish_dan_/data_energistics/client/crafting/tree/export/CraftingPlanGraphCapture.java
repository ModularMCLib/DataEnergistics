package com.fish_dan_.data_energistics.client.crafting.tree.export;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.batch.UIBatching;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.FastColor.ABGR32;
import net.neoforged.neoforge.client.GlStateBackup;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.util.List;
import java.util.SequencedMap;
import java.util.function.ObjIntConsumer;

/** Reusable render-thread transparent target, with IO-thread pixel conversion before PNG encoding. */
final class CraftingPlanGraphCapture implements AutoCloseable {

    private final RenderState previous;
    private final RenderTarget target = new CaptureTarget();
    private final ByteBufferBuilder vertexMemory;
    private final SequencedMap<RenderType, ByteBufferBuilder> glintBuffers = new Object2ObjectLinkedOpenHashMap<>(5);

    /** Keep raw GL state changes and readback together, outside any enclosing ModularUI draw batch. */
    static ObjectArrayList<NativeImage> captureBatch(int width, int height, int count, ObjIntConsumer<CraftingPlanGraphCapture> draw) {
        var images = new ObjectArrayList<NativeImage>(count);
        UIBatching.drawImmediately(() -> {
            try (var capture = new CraftingPlanGraphCapture(width, height)) {
                for (int index = 0; index < count; index++) {
                    draw.accept(capture, index);
                    images.add(capture.download());
                }
            } catch (Throwable failure) {
                images.forEach(NativeImage::close);
                throw failure;
            }
        });
        return images;
    }

    private CraftingPlanGraphCapture(int width, int height) {
        this.previous = new RenderState();
        this.vertexMemory = new ByteBufferBuilder(786432);
        try {
            // Item rendering keeps both its glint and model consumers open while emitting vertices.
            for (RenderType layer : List.of(RenderType.armorEntityGlint(), RenderType.glint(), RenderType.glintTranslucent(),
                    RenderType.entityGlint(), RenderType.entityGlintDirect())) {
                this.glintBuffers.put(layer, new ByteBufferBuilder(layer.bufferSize()));
            }
            RenderSystem.disableScissor();
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            this.target.resize(width, height, Minecraft.ON_OSX);
            this.target.setClearColor(0, 0, 0, 0);
        } catch (Throwable failure) {
            try {
                close();
            } catch (Throwable cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    /** Clears the previous capture and starts a fresh GUI pose; callers must flush before downloading. */
    GuiGraphics begin(Minecraft client, double scale, double x, double y) {
        RenderSystem.disableScissor();
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        this.target.clear(Minecraft.ON_OSX);
        this.target.bindWrite(true);
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, this.target.width, this.target.height,
                0, -10000, 10000), VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.getModelViewStack().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GuiGraphics graphics = new GuiGraphics(client, MultiBufferSource.immediateWithBuffers(this.glintBuffers, this.vertexMemory));
        graphics.pose().scale((float) scale, (float) scale, 1);
        graphics.pose().translate(x, y, 0);
        return graphics;
    }

    /** Transfers ownership of one native RGBA image to the caller; no second raw-pixel copy is retained. */
    private NativeImage download() {
        NativeImage image = new NativeImage(this.target.width, this.target.height, false);
        try {
            RenderSystem.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            RenderSystem.bindTexture(this.target.getColorTextureId());
            image.downloadTexture(0, false);
            image.flipY();
            return image;
        } catch (Throwable failure) {
            image.close();
            throw failure;
        }
    }

    /**
     * Converts the downloaded framebuffer's premultiplied RGB to PNG's straight alpha in place.
     * The IO worker must own this RGBA image exclusively and call exactly once before encoding.
     * NativeImage's RGBA pixel API packs Java ints as ABGR, not ARGB.
     */
    static void unpremultiplyAlpha(NativeImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixelRGBA(x, y);
                if (ABGR32.alpha(pixel) != 255) image.setPixelRGBA(x, y, straightAlpha(pixel));
            }
        }
    }

    /** Filter premultiplied samples before converting to straight RGBA so transparent edges retain their color. */
    static void resolve2xRow(NativeImage image, int x, int y, int width, byte[] destination) {
        int top = y * 2;
        for (int pixelIndex = 0, offset = 0; pixelIndex < width; pixelIndex++, offset += 4) {
            int left = (x + pixelIndex) * 2;
            int a = image.getPixelRGBA(left, top);
            int b = image.getPixelRGBA(left + 1, top);
            int c = image.getPixelRGBA(left, top + 1);
            int d = image.getPixelRGBA(left + 1, top + 1);
            int alpha = ABGR32.alpha(a) + ABGR32.alpha(b) + ABGR32.alpha(c) + ABGR32.alpha(d);
            int opacity = (alpha + 2) / 4;
            destination[offset] = opacity == 0 ? 0 : (byte) unpremultiplyChannel(ABGR32.red(a) + ABGR32.red(b) + ABGR32.red(c) + ABGR32.red(d), alpha);
            destination[offset + 1] = opacity == 0 ? 0 : (byte) unpremultiplyChannel(ABGR32.green(a) + ABGR32.green(b) + ABGR32.green(c) + ABGR32.green(d), alpha);
            destination[offset + 2] = opacity == 0 ? 0 : (byte) unpremultiplyChannel(ABGR32.blue(a) + ABGR32.blue(b) + ABGR32.blue(c) + ABGR32.blue(d), alpha);
            destination[offset + 3] = (byte) opacity;
        }
    }

    private static int straightAlpha(int pixel) {
        int alpha = ABGR32.alpha(pixel);
        if (alpha == 255) return pixel;
        if (alpha == 0) return 0;
        return ABGR32.color(alpha, unpremultiplyChannel(ABGR32.blue(pixel), alpha),
                unpremultiplyChannel(ABGR32.green(pixel), alpha), unpremultiplyChannel(ABGR32.red(pixel), alpha));
    }

    private static int unpremultiplyChannel(int channel, int alpha) {
        // Round to the nearest byte; framebuffer quantization can otherwise exceed the 8-bit channel boundary.
        return Math.min(255, (channel * 255 + alpha / 2) / alpha);
    }

    @Override
    public void close() {
        try {
            this.vertexMemory.close();
            this.glintBuffers.values().forEach(ByteBufferBuilder::close);
        } finally {
            try {
                this.target.destroyBuffers();
            } finally {
                this.previous.restore();
            }
        }
    }

    /** Allocation is deferred so even partially initialized targets can be destroyed. */
    private static final class CaptureTarget extends RenderTarget {

        private CaptureTarget() {
            super(true);
        }
    }

    private static final class RenderState {

        private final GlStateBackup flags = new GlStateBackup();
        private final Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        private final VertexSorting sorting = RenderSystem.getVertexSorting();
        private final Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewStack());
        private final Matrix4f textureMatrix = new Matrix4f(RenderSystem.getTextureMatrix());
        private final @Nullable ShaderInstance shader = RenderSystem.getShader();
        private final int shaderProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        private final float[] shaderColor = RenderSystem.getShaderColor().clone();
        private final float[] clearColor = new float[4];
        private final double clearDepth = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
        private final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        private final int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        private final int[] viewport = new int[4];
        private final int[] scissor = new int[4];
        private final int activeTexture = GlStateManager._getActiveTexture();
        private final int packAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        private final int packRowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        private final int packSkipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        private final int packSkipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        private final int pixelPackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        private final int pixelUnpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        private final boolean stencilEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        // Minecraft 1.21.1 owns twelve consecutive shader texture slots.
        private final int[] shaderTextures = new int[12];
        private final int[] textureBindings = new int[shaderTextures.length];

        private RenderState() {
            RenderSystem.backupGlState(flags);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
            GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
            try {
                for (int slot = 0; slot < shaderTextures.length; slot++) {
                    shaderTextures[slot] = RenderSystem.getShaderTexture(slot);
                    RenderSystem.activeTexture(GL13.GL_TEXTURE0 + slot);
                    textureBindings[slot] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                }
            } finally {
                RenderSystem.activeTexture(activeTexture);
            }
        }

        private void restore() {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.getModelViewStack().set(modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setTextureMatrix(textureMatrix);
            RenderSystem.setShader(() -> shader);
            GlStateManager._glUseProgram(shaderProgram);
            RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
            for (int slot = 0; slot < shaderTextures.length; slot++) {
                RenderSystem.setShaderTexture(slot, shaderTextures[slot]);
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + slot);
                RenderSystem.bindTexture(textureBindings[slot]);
            }
            RenderSystem.activeTexture(activeTexture);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, packAlignment);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, packRowLength);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, packSkipRows);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, packSkipPixels);
            RenderSystem.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pixelPackBuffer);
            RenderSystem.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, pixelUnpackBuffer);
            RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
            RenderSystem.clearDepth(clearDepth);
            GlStateManager._scissorBox(scissor[0], scissor[1], scissor[2], scissor[3]);
            RenderSystem.restoreGlState(flags);
            if (stencilEnabled) {
                GL11.glEnable(GL11.GL_STENCIL_TEST);
            } else {
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        }
    }
}
