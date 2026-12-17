package com.fish_dan_.data_energistics.common.entity.doll;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Collections;

/** Contents carried by an item or written by either kind of doll host. */
public record DollContents(DollAppearance appearance, float health, ObjectList<ItemStack> slots, Behavior behavior) {

    public static final float MAX_HEALTH = 20.0F;
    private static final int SIZE = DollInventory.SIZE;
    private static final Codec<ObjectList<ItemStack>> SLOTS = ItemStack.OPTIONAL_CODEC.listOf()
            .validate(stacks -> stacks.size() == SIZE ? DataResult.success(stacks) : DataResult.error(() -> "Invalid doll slot count"))
            .xmap(ObjectImmutableList::new, stacks -> stacks);
    private static final StreamCodec<RegistryFriendlyByteBuf, ObjectList<ItemStack>> SLOT_STREAM = ItemStack.OPTIONAL_STREAM_CODEC
            .apply(ByteBufCodecs.list(SIZE)).map(stacks -> {
                if (stacks.size() != SIZE) throw new DecoderException("Invalid doll slot count");
                return new ObjectImmutableList<>(stacks);
            }, stacks -> stacks);

    public static final Codec<DollContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DollAppearance.CODEC.fieldOf("appearance").forGetter(DollContents::appearance),
            Codec.floatRange(0, MAX_HEALTH).fieldOf("health").forGetter(DollContents::health),
            SLOTS.fieldOf("slots").forGetter(DollContents::slots),
            Behavior.CODEC.optionalFieldOf("behavior", Behavior.CRANK).forGetter(DollContents::behavior))
            .apply(instance, DollContents::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, DollContents> STREAM_CODEC = StreamCodec.composite(
            DollAppearance.STREAM_CODEC, DollContents::appearance,
            ByteBufCodecs.FLOAT, DollContents::health,
            SLOT_STREAM, DollContents::slots,
            Behavior.STREAM_CODEC, DollContents::behavior,
            DollContents::new);

    public static DollContents empty(DollAppearance appearance, Behavior behavior) {
        return new DollContents(appearance, MAX_HEALTH, new ObjectImmutableList<>(Collections.nCopies(SIZE, ItemStack.EMPTY)), behavior);
    }

    public ItemStack asItem(@Nullable Component customName) {
        ItemStack item = new ItemStack(DEItems.DOLL.get());
        item.set(DEDataComponents.DOLL_CONTENTS.get(), this);
        item.set(DataComponents.CUSTOM_NAME, customName);
        return item;
    }
}
