package com.fish_dan_.data_energistics.client.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;

import com.google.gson.JsonParseException;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** Bake the flight assembly at rest. Vanilla item predicates select the form and retain pack overrides. */
@NullMarked
public record DroneItemModel(DroneAssembly assembly) implements IUnbakedGeometry<DroneItemModel> {

    private static final Codec<GunForm> FORM = StringRepresentable.fromValues(GunForm::values).fieldOf("form").codec();
    public static final IGeometryLoader<DroneItemModel> LOADER = (json, context) -> new DroneItemModel(
            DroneAssembly.forForm(FORM.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new)));

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                           ModelState state, ItemOverrides overrides) {
        var builder = IModelBuilder.of(context.useAmbientOcclusion(), context.useBlockLight(), context.isGui3d(),
                context.getTransforms(), overrides, sprites.apply(assembly.airframe().getParticle()), RenderTypeGroup.EMPTY);
        var poses = new PoseStack();
        var quads = new DronePartQuads();
        var root = UnbakedGeometryHelper.composeRootTransformIntoModelState(state, context.getRootTransform());
        assembly.pose(poses, DronePose.PARKED, part -> {
            // The OBJ loader centers its input transform. Our pivots already use the exported coordinates.
            var local = UnbakedGeometryHelper.composeRootTransformIntoModelState(root, new Transformation(poses.last().pose()));
            var model = baker.bake(part.id(), local, sprites);
            if (model != null) quads.append(model, builder);
            else Data_Energistics.LOGGER.warn("Model baker returned no geometry for drone part {}", part);
        });
        return builder.build();
    }
}
