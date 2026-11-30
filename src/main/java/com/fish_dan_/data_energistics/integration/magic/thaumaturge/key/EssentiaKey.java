package com.fish_dan_.data_energistics.integration.magic.thaumaturge.key;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Source material keyed by Thaumaturge's aspect registry ID in installations without CE. */
@NullMarked
public final class EssentiaKey extends AEKey {

    private static final ConcurrentHashMap<ResourceLocation, EssentiaKey> KEYS = new ConcurrentHashMap<>();
    private static final MapCodec<EssentiaKey> CODEC = ResourceLocation.CODEC.fieldOf("id").xmap(EssentiaKey::of, EssentiaKey::getId);
    public static final AEKeyType TYPE = new AEKeyType(Data_Energistics.id("thaumaturge_essentia"), EssentiaKey.class,
            Component.translatable("key_type.data_energistics.thaumaturge_essentia")) {

        @Override
        public MapCodec<EssentiaKey> codec() {
            return EssentiaKey.CODEC;
        }

        @Override
        public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
            return of(buffer.readResourceLocation());
        }

        @Override
        public int getAmountPerByte() {
            return 8;
        }
    };

    private final ResourceLocation id;

    private EssentiaKey(ResourceLocation id) {
        this.id = id;
    }

    static EssentiaKey of(ResourceLocation id) {
        return KEYS.computeIfAbsent(id, EssentiaKey::new);
    }

    @Override
    public AEKeyType getType() {
        return TYPE;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id.toString());
        return tag;
    }

    @Override
    public Object getPrimaryKey() {
        return this.id;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.id);
    }

    @Override
    protected Component computeDisplayName() {
        return Component.translatableWithFallback("aspect." + this.id.getNamespace() + "." + this.id.getPath(), this.id.getPath());
    }

    @Override
    public boolean hasComponents() {
        return false;
    }

    @Override
    public ItemStack wrapForDisplayOrFilter() {
        return GenericStack.wrapInItemStack(this, 1);
    }

    @Override
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
        drops.add(GenericStack.wrapInItemStack(this, amount));
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof EssentiaKey key && this.id.equals(key.id);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode();
    }
}
