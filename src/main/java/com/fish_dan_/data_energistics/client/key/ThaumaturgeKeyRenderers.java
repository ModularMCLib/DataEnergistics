package com.fish_dan_.data_energistics.client.key;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.EssentiaKey;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeVisKey;

import appeng.api.client.AEKeyRenderHandler;
import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.taint.item.EssentiaCrystalFactory;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/** Reuses Thaumaturge's existing crystal and Vis resonator item models for the ME terminal. */
@NullMarked
public final class ThaumaturgeKeyRenderers {

    private ThaumaturgeKeyRenderers() {}

    public static void register() {
        AEKeyRendering.register(ThaumaturgeVisKey.TYPE, ThaumaturgeVisKey.class, new AspectItemRenderer<>(ThaumaturgeVisKey::primal));
        if (!MOD.THAUMIC_ENERGISTICS_CE.isLoaded()) {
            AEKeyRendering.register(EssentiaKey.TYPE, EssentiaKey.class,
                    new AspectItemRenderer<>(key -> ResourceKey.create(IAspect.REGISTRY_KEY, key.getId())));
        }
    }

    private record AspectItemRenderer<T extends AEKey>(Function<T, @Nullable ResourceKey<IAspect>> aspect) implements AEKeyRenderHandler<T> {

        @Override
        public void drawInGui(Minecraft minecraft, GuiGraphics graphics, int x, int y, T key) {
            AEKeyRendering.drawInGui(minecraft, graphics, x, y, icon(minecraft.level, key));
        }

        @Override
        public void drawOnBlockFace(PoseStack pose, MultiBufferSource buffers, T key, float scale, int light, Level level) {
            AEKeyRendering.drawOnBlockFace(pose, buffers, icon(level, key), scale, light, level);
        }

        @Override
        public Component getDisplayName(T key) {
            return key.getDisplayName();
        }

        private AEItemKey icon(@Nullable Level level, T key) {
            var id = this.aspect.apply(key);
            if (id == null) return AEItemKey.of(TTItems.VIS_RESONATOR.get());
            var holder = Aspects.resolve(level, id);
            return holder == null ? AEItemKey.of(TTItems.ESSENTIA_CRYSTAL.get()) : AEItemKey.of(EssentiaCrystalFactory.of(holder));
        }
    }
}
