package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Optional;
import java.util.UUID;

/** A player's named group of skin references, independent of a doll's applied appearance. */
public record DollPresetTab(UUID id, UUID owner, String name, DollAppearance base, ObjectList<Variant> variants) {

    private static final int MAX_NAME = 48;
    public static final int MAX_TABS = 32;
    private static final int MAX_VARIANTS = 64;

    public static final Codec<DollPresetTab> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(DollPresetTab::id),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(DollPresetTab::owner),
            Codec.string(1, MAX_NAME).optionalFieldOf("name", "").forGetter(DollPresetTab::name),
            DollAppearance.CODEC.fieldOf("base").forGetter(DollPresetTab::base),
            Variant.CODEC.listOf(0, MAX_VARIANTS).<ObjectList<Variant>>xmap(ObjectImmutableList::new, variants -> variants)
                    .fieldOf("variants").forGetter(DollPresetTab::variants))
            .apply(instance, DollPresetTab::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DollPresetTab> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, DollPresetTab::id,
            UUIDUtil.STREAM_CODEC, DollPresetTab::owner,
            ByteBufCodecs.stringUtf8(MAX_NAME), DollPresetTab::name,
            DollAppearance.STREAM_CODEC, DollPresetTab::base,
            Variant.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_VARIANTS)).map(ObjectImmutableList::new, variants -> variants), DollPresetTab::variants,
            DollPresetTab::new);

    public boolean hasVariant(UUID skin) {
        return indexOf(skin) >= 0;
    }

    DollPresetTab withBase(DollAppearance appearance) {
        return new DollPresetTab(id, owner, base.skin().equals(appearance.skin()) ? name : "", appearance, variants);
    }

    DollPresetTab withVariant(DollAppearance appearance, Optional<UUID> previous) {
        UUID skin = appearance.skin().orElseThrow();
        int slot = previous.map(this::indexOf).orElse(-1);
        int existing = indexOf(skin);
        if (previous.isPresent() && slot < 0) throw new IllegalArgumentException("Doll preset variant no longer exists");
        if (existing >= 0 && existing != slot) throw new IllegalArgumentException("Doll preset already has this skin");
        if (slot < 0 && variants.size() >= MAX_VARIANTS) throw new IllegalArgumentException("Doll preset variant capacity reached");
        var updated = new ObjectArrayList<>(variants);
        var variant = new Variant(skin, Optional.of(appearance.slim()));
        if (slot < 0) updated.add(variant);
        else updated.set(slot, variant);
        return new DollPresetTab(id, owner, name, base, new ObjectImmutableList<>(updated));
    }

    DollPresetTab withoutVariant(UUID skin) {
        int slot = indexOf(skin);
        if (slot < 0) throw new IllegalArgumentException("Doll preset variant no longer exists");
        var updated = new ObjectArrayList<>(variants);
        updated.remove(slot);
        return new DollPresetTab(id, owner, name, base, new ObjectImmutableList<>(updated));
    }

    private int indexOf(UUID skin) {
        for (int index = 0; index < variants.size(); index++) {
            if (variants.get(index).skin().equals(skin)) return index;
        }
        return -1;
    }

    public record Variant(UUID skin, Optional<Boolean> slim) {

        private static final Codec<Variant> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("skin").forGetter(Variant::skin),
                Codec.BOOL.optionalFieldOf("slim").forGetter(Variant::slim))
                .apply(instance, Variant::new)), UUIDUtil.CODEC, id -> new Variant(id, Optional.empty()));

        private static final StreamCodec<RegistryFriendlyByteBuf, Variant> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Variant::skin,
                ByteBufCodecs.optional(ByteBufCodecs.BOOL), Variant::slim,
                Variant::new);
    }
}
