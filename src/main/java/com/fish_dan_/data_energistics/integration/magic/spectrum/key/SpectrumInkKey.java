package com.fish_dan_.data_energistics.integration.magic.spectrum.key;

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
import de.dafuqs.spectrum.api.ink.color.InkColor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Retains Spectrum's registry identity so different colors cannot settle against each other. */
@NullMarked
public final class SpectrumInkKey extends AEKey {

    private static final ConcurrentHashMap<ResourceLocation, SpectrumInkKey> KEYS = new ConcurrentHashMap<>();
    private static final MapCodec<SpectrumInkKey> CODEC = ResourceLocation.CODEC.fieldOf("color")
            .xmap(SpectrumInkKey::of, SpectrumInkKey::getId);

    public static final AEKeyType TYPE = new AEKeyType(Data_Energistics.id("spectrum_ink"), SpectrumInkKey.class,
            Component.translatable("key_type.data_energistics.spectrum_ink")) {

        @Override
        public MapCodec<SpectrumInkKey> codec() {
            return SpectrumInkKey.CODEC;
        }

        @Override
        public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
            return of(buffer.readResourceLocation());
        }

        @Override
        public int getAmountPerByte() {
            return 128;
        }
    };

    private final ResourceLocation colorId;

    private SpectrumInkKey(ResourceLocation colorId) {
        this.colorId = colorId;
    }

    public static SpectrumInkKey of(InkColor color) {
        return of(color.getID());
    }

    private static SpectrumInkKey of(ResourceLocation id) {
        return KEYS.computeIfAbsent(id, SpectrumInkKey::new);
    }

    @Override
    public AEKeyType getType() {
        return TYPE;
    }

    @Override
    public SpectrumInkKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putString("color", this.colorId.toString());
        return tag;
    }

    @Override
    public Object getPrimaryKey() {
        return this.colorId;
    }

    @Override
    public ResourceLocation getId() {
        return this.colorId;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.colorId);
    }

    @Override
    protected Component computeDisplayName() {
        return InkColor.ofId(this.colorId).<Component>map(InkColor::getColoredInkName)
                .orElseGet(() -> Component.translatable("ink.spectrum.suffix", this.colorId.toString()));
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
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos position) {
        drops.add(GenericStack.wrapInItemStack(this, amount));
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof SpectrumInkKey key && this.colorId.equals(key.colorId);
    }

    @Override
    public int hashCode() {
        return this.colorId.hashCode();
    }
}
