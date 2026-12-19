package com.fish_dan_.data_energistics.client.weapon.platform.model;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.data.ModelData;

import org.jspecify.annotations.NullMarked;

/** Collect the same faces and random variants as ItemRenderer once per resource bake. */
@NullMarked
public final class DronePartQuads {

    private static final Direction[] SIDES = Direction.values();
    private final RandomSource random = RandomSource.create();

    public void append(BakedModel part, IModelBuilder<?> builder) {
        for (var side : SIDES) {
            random.setSeed(42);
            for (var face : part.getQuads(null, side, random, ModelData.EMPTY, null)) builder.addCulledFace(side, face);
        }
        random.setSeed(42);
        for (var face : part.getQuads(null, null, random, ModelData.EMPTY, null)) builder.addUnculledFace(face);
    }
}
