package com.fish_dan_.data_energistics.client.weapon.platform;

import com.fish_dan_.data_energistics.client.weapon.platform.model.DronePartQuads;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.IModelBuilder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

/** Full-bright OBJ and projectile faces, scoped to the renderer that owns this atlas generation. */
@NullMarked
public final class DronePartRenderer {

    private final ItemRenderer items;
    private final Reference2ObjectOpenHashMap<ModelResourceLocation, ObjectList<BakedQuad>> parts;

    public DronePartRenderer(EntityRendererProvider.Context context, ObjectList<ModelResourceLocation> models) {
        items = context.getItemRenderer();
        parts = new Reference2ObjectOpenHashMap<>(models.size());
        var manager = context.getModelManager();
        var faces = new DronePartQuads();
        for (var id : models) {
            var quads = new ObjectArrayList<BakedQuad>();
            faces.append(manager.getModel(id), IModelBuilder.collecting(quads));
            parts.put(id, quads);
        }
    }

    /** Part IDs are the same instances used for registration and assembly. */
    public void render(ModelResourceLocation part, PoseStack poses, VertexConsumer consumer) {
        items.renderQuadList(poses, consumer, parts.get(part), ItemStack.EMPTY, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
}
