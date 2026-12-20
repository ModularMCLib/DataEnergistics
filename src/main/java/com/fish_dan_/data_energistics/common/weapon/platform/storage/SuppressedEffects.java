package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import it.unimi.dsi.fastutil.objects.ObjectSets;

/** Effect identifiers the platform prevents from remaining active on its wearer. */
public record SuppressedEffects(ObjectSet<ResourceLocation> suppressed) {

    public static final SuppressedEffects DEFAULT = new SuppressedEffects(ObjectSets.emptySet());
    public static final Codec<SuppressedEffects> CODEC = ResourceLocation.CODEC.listOf()
            .xmap(ids -> new SuppressedEffects(new ObjectOpenHashSet<>(ids)), SuppressedEffects::ordered)
            .fieldOf("suppressed").codec();
    public static final StreamCodec<RegistryFriendlyByteBuf, SuppressedEffects> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public SuppressedEffects {
        suppressed = ObjectSets.unmodifiable(new ObjectOpenHashSet<>(suppressed));
    }

    private ObjectList<ResourceLocation> ordered() {
        var ids = new ObjectArrayList<>(suppressed);
        ids.unstableSort(null);
        return ids;
    }

    public boolean suppresses(ResourceLocation effect) {
        return suppressed.contains(effect);
    }

    public SuppressedEffects toggle(ResourceLocation effect) {
        var updated = new ObjectOpenHashSet<>(suppressed);
        if (!updated.add(effect)) updated.remove(effect);
        return new SuppressedEffects(updated);
    }

    public SuppressedEffects withCategory(MobEffectCategory category, boolean enabled) {
        var updated = new ObjectOpenHashSet<>(suppressed);
        for (var entry : BuiltInRegistries.MOB_EFFECT.entrySet()) {
            if (entry.getValue().getCategory() != category) continue;
            ResourceLocation id = entry.getKey().location();
            if (enabled) updated.add(id);
            else updated.remove(id);
        }
        return new SuppressedEffects(updated);
    }
}
