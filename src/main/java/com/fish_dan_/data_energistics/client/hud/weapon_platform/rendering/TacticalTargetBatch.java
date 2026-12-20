package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FormattedCharSequence;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

/** One rectangle mesh followed by one mesh per font atlas, independent of target overlap. */
final class TacticalTargetBatch implements MultiBufferSource, AutoCloseable {

    private final ObjectArrayList<ByteBufferBuilder> buffers = new ObjectArrayList<>();
    private final Object2ObjectLinkedOpenHashMap<RenderType, BufferBuilder> builders = new Object2ObjectLinkedOpenHashMap<>();

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        var buffer = builders.get(type);
        if (buffer == null) {
            int slot = builders.size();
            if (slot == buffers.size()) buffers.add(new ByteBufferBuilder(4096));
            buffer = new BufferBuilder(buffers.get(slot), type.mode(), type.format());
            builders.put(type, buffer);
        }
        return buffer;
    }

    void fill(GUIContext context, int left, int top, int right, int bottom, int color) {
        var pose = context.graphics.pose().last().pose();
        var vertices = getBuffer(RenderType.gui());
        vertices.addVertex(pose, right, bottom, 0).setColor(color);
        vertices.addVertex(pose, right, top, 0).setColor(color);
        vertices.addVertex(pose, left, top, 0).setColor(color);
        vertices.addVertex(pose, left, bottom, 0).setColor(color);
    }

    void annotate(GUIContext context, FormattedCharSequence first, @Nullable FormattedCharSequence second, int color) {
        // Emit glyphs while the label's transform is live. Their buffers are submitted after the backgrounds.
        Font font = context.mc.font;
        var pose = context.graphics.pose().last().pose();
        font.drawInBatch(first, 0, 0, color, false, pose, this, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        if (second != null) font.drawInBatch(second, 0, 10, color, false, pose, this, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    void draw(GUIContext context) {
        if (builders.isEmpty()) return;
        context.graphics.flush();
        RenderSystem.disableDepthTest();
        try {
            int slot = 0;
            for (var entry : builders.object2ObjectEntrySet()) {
                ByteBufferBuilder memory = buffers.get(slot++);
                var mesh = entry.getValue().build();
                if (mesh == null) continue;
                RenderType type = entry.getKey();
                if (type.sortOnUpload()) mesh.sortQuads(memory, RenderSystem.getVertexSorting());
                type.draw(mesh);
            }
        } finally {
            builders.clear();
            RenderSystem.enableDepthTest();
        }
    }

    @Override
    public void close() {
        for (var memory : buffers) memory.close();
        buffers.clear();
    }
}
