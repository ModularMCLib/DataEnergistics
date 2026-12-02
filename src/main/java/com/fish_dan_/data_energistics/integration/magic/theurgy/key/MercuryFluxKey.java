package com.fish_dan_.data_energistics.integration.magic.theurgy.key;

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

/** One unit of this resource corresponds to one native Mercury Flux unit. */
@NullMarked
public final class MercuryFluxKey extends AEKey {

    public static final ResourceLocation ID = Data_Energistics.id("mercury_flux");
    public static final MercuryFluxKey INSTANCE = new MercuryFluxKey();

    public static final AEKeyType TYPE = new AEKeyType(ID, MercuryFluxKey.class,
            Component.translatable("key.data_energistics.mercury_flux")) {

        @Override
        public MapCodec<MercuryFluxKey> codec() {
            return MercuryFluxKey.CODEC;
        }

        @Override
        public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
            return INSTANCE;
        }

        @Override
        public int getAmountPerByte() {
            return 128;
        }
    };
    private static final MapCodec<MercuryFluxKey> CODEC = MapCodec.unit(INSTANCE);

    private MercuryFluxKey() {}

    @Override
    public AEKeyType getType() {
        return TYPE;
    }

    @Override
    public MercuryFluxKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        return new CompoundTag();
    }

    @Override
    public Object getPrimaryKey() {
        return ID;
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buffer) {}

    @Override
    protected Component computeDisplayName() {
        return Component.translatable("key.data_energistics.mercury_flux");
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
        return other == INSTANCE;
    }

    @Override
    public int hashCode() {
        return ID.hashCode();
    }
}
