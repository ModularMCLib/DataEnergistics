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

import java.util.UUID;

/** A player's named group of skin references, independent of a doll's applied appearance. */
public record DollPresetTab(UUID id, UUID owner, String name, DollAppearance base, ObjectList<UUID> variants) {

    public static final int MAX_NAME = 48;
    public static final int MAX_TABS = 32;
    private static final int MAX_VARIANTS = 64;

    public static final Codec<DollPresetTab> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(DollPresetTab::id),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(DollPresetTab::owner),
            Codec.string(1, MAX_NAME).fieldOf("name").forGetter(DollPresetTab::name),
            DollAppearance.CODEC.fieldOf("base").forGetter(DollPresetTab::base),
            UUIDUtil.CODEC.listOf(0, MAX_VARIANTS).<ObjectList<UUID>>xmap(ObjectImmutableList::new, variants -> variants)
                    .fieldOf("variants").forGetter(DollPresetTab::variants))
            .apply(instance, DollPresetTab::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DollPresetTab> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, DollPresetTab::id,
            UUIDUtil.STREAM_CODEC, DollPresetTab::owner,
            ByteBufCodecs.stringUtf8(MAX_NAME), DollPresetTab::name,
            DollAppearance.STREAM_CODEC, DollPresetTab::base,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_VARIANTS)).map(ObjectImmutableList::new, variants -> variants), DollPresetTab::variants,
            DollPresetTab::new);

    DollPresetTab withVariant(UUID variant) {
        if (base.skin().filter(variant::equals).isPresent() || variants.contains(variant)) return this;
        if (variants.size() >= MAX_VARIANTS) throw new IllegalStateException("Doll preset variant capacity reached");
        var updated = new ObjectArrayList<>(variants);
        updated.add(variant);
        return new DollPresetTab(id, owner, name, base, new ObjectImmutableList<>(updated));
    }
}
